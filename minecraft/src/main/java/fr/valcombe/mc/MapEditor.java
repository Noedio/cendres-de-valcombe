package fr.valcombe.mc;

import fr.valcombe.rules.GameException;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * L'éditeur de carte du mode construction : la pose des structures du catalogue avec aperçu (fantôme), leur reprise
 * avec la main (déplacer, tourner, retirer), et un historique pour annuler et rétablir tout cela.
 * Tout est réservé aux opérateurs en mode construction, hors partie ; les blocs sont posés par
 * petits lots (BuildQueue), et chaque opération garde en mémoire la zone telle qu'elle était.
 * <p>
 * Sélectionner, remplir, vider, remplacer, murer, copier, couper, coller, tourner, déplacer, empiler : c'est WorldEdit,
 * dans les ateliers (voir {@link WorldEditGate}). L'« annuler » commun ({@link SharedUndo}, {@code /vc annuler}) défait
 * dans l'ordre les gestes de WorldEdit et ceux de cet éditeur.
 */
public final class MapEditor {
	/** Nombre de blocs qu'une opération peut toucher (et donc garder en mémoire pour l'annuler). */
	public static final int MAX_VOLUME = 400_000;
	/** Niveaux d'annulation, et nombre total de blocs gardés pour eux. */
	static final int HISTORY_DEPTH = 40;
	static final long HISTORY_CELLS = 4_000_000;
	/** Plus grand côté d'une zone : au-delà, la lire ferait charger des centaines de chunks d'un coup. */
	static final int MAX_SPAN = 512;
	private static final DustParticleOptions PREVIEW = new DustParticleOptions(0x55FFFF, 1.2f);
	private static final DustParticleOptions ANCHOR = new DustParticleOptions(0xFF5555, 1.6f);

	/** Un pavé de blocs, coins compris. */
	record Box(int x0, int y0, int z0, int x1, int y1, int z1) {
		static Box of(BlockPos a, BlockPos b) {
			return new Box(Math.min(a.getX(), b.getX()), Math.min(a.getY(), b.getY()), Math.min(a.getZ(), b.getZ()),
				Math.max(a.getX(), b.getX()), Math.max(a.getY(), b.getY()), Math.max(a.getZ(), b.getZ()));
		}

		static Box at(BlockPos min, int width, int height, int length) {
			return new Box(min.getX(), min.getY(), min.getZ(), min.getX() + width - 1, min.getY() + height - 1, min.getZ() + length - 1);
		}

		int width() {
			return x1 - x0 + 1;
		}

		int height() {
			return y1 - y0 + 1;
		}

		int length() {
			return z1 - z0 + 1;
		}

		long volume() {
			return (long) width() * height() * length();
		}

		BlockPos min() {
			return new BlockPos(x0, y0, z0);
		}

		Box union(Box o) {
			return new Box(Math.min(x0, o.x0), Math.min(y0, o.y0), Math.min(z0, o.z0), Math.max(x1, o.x1), Math.max(y1, o.y1),
				Math.max(z1, o.z1));
		}

		boolean contains(BlockPos p) {
			return p.getX() >= x0 && p.getX() <= x1 && p.getY() >= y0 && p.getY() <= y1 && p.getZ() >= z0 && p.getZ() <= z1;
		}
	}

	/** Ce qu'un constructeur a en cours : la structure qu'il pose. */
	private static final class Desk {
		String structure;
		Turn turn = Turn.NONE;
		long lastFlip;
		/** Le fantôme de la structure en main est affiché chez ce joueur (pour l'effacer quand il change d'outil). */
		boolean ghost;
	}

	/**
	 * Une structure posée depuis le catalogue, que l'on peut reprendre : où elle est (coin, zone, pieds de l'ancre),
	 * dans quelle orientation, et le terrain d'avant sa pose (pour la retirer sans laisser de trace).
	 */
	record Placed(String id, BlockPos feet, Turn turn, BlockPos corner, Box zone, Clip before, Marker marker) {
	}

	/** Les structures posées depuis l'ouverture de la carte, la plus récente en dernier. */
	private final java.util.List<Placed> placed = new java.util.ArrayList<>();

	/**
	 * Le repère qu'une opération a changé : posé (pos, présent), retiré (pos, absent) ou déplacé (de previous à pos). Il
	 * revient avec les blocs quand on annule ou rétablit ; une maison retrouve son rang (index, -1 : à la fin).
	 */
	private record Marker(Village.Mark type, BlockPos pos, BlockPos previous, boolean present, int index) {
		Marker(Village.Mark type, BlockPos pos, BlockPos previous, boolean present) {
			this(type, pos, previous, present, -1);
		}
	}

	/** Un pavé du monde tel qu'il était avant une opération. */
	private record Piece(BlockPos corner, Clip before) {
		Box zone() {
			return Box.at(corner, before.width, before.height, before.length);
		}
	}

	/** Le bâtiment qu'une opération a ajouté à la carte, et celui qu'elle en a retiré (null : aucun). */
	private record Swap(Village.Batiment added, Village.Batiment removed) {
	}

	/** De quoi défaire (ou refaire) une opération : les zones telles qu'elles étaient, le repère et le bâtiment concernés. */
	private record Change(String label, java.util.List<Piece> pieces, Marker marker, java.util.List<Swap> swaps) {
		long volume() {
			return pieces.stream().mapToLong(p -> p.before().volume()).sum();
		}
	}

	/** Le terrain sous chaque bâtiment posé ou déplacé depuis le démarrage : c'est lui qui revient quand on l'enlève. */
	private final Map<Village.Batiment, Clip> terrains = new java.util.WeakHashMap<>();

	/**
	 * L'hôte de la partie qui se joue dans un monde, ou, pour un monde sans partie (atelier, hub), celui de la partie
	 * principale : ses chantiers posent alors les blocs de l'éditeur, et ses repères ne sont pas touchés.
	 */
	private final java.util.function.Function<net.minecraft.world.level.Level, McHost> hosts;
	private final StructureStore store;
	private MinecraftServer server;
	private final Map<String, Desk> desks = new HashMap<>();
	private final History<Change> history = new History<>(HISTORY_DEPTH, HISTORY_CELLS);
	private long ticks;

	public MapEditor(java.util.function.Function<net.minecraft.world.level.Level, McHost> hosts, StructureStore store) {
		this.hosts = hosts;
		this.store = store;
	}

	/** L'hôte du monde où travaille l'éditeur (voir {@link #hosts}). */
	private McHost host() {
		return hosts.apply(work);
	}

	public void setServer(MinecraftServer server) {
		this.server = server;
		desks.clear();
		retouches.clear();
		history.clear();
		work = null;
	}

	/**
	 * Le monde où travaille l'éditeur : celui de l'opérateur qui s'en est servi en dernier (voir require). Son
	 * historique ne vaut que pour ce monde : il repart de zéro quand l'éditeur change de monde.
	 */
	private ServerLevel work;

	/**
	 * L'éditeur travaille-t-il dans ce monde ? Son historique (les poses de structures) ne vaut que là : l'« annuler »
	 * commun (SharedUndo) ne le défait que depuis ce monde.
	 */
	boolean worksIn(net.minecraft.world.level.Level level) {
		return work != null && work == level;
	}

	private ServerLevel level() {
		if (work == null || server == null || server.getLevel(work.dimension()) != work) {
			throw new GameException("L'éditeur n'a pas de monde où travailler : servez-vous d'abord d'un outil, là où vous êtes.");
		}
		return work;
	}

	/**
	 * Les repères du monde où travaille l'éditeur : la carte en service dans le monde de la partie, celle d'un atelier carte
	 * dans le sien (voir MapWorkshop) ; null ailleurs. Une structure « maison » ou « salle » pose son repère avec elle.
	 */
	private Village village() {
		if (work == null) {
			return null;
		}
		McHost h = host();
		if (h != null && h.isGameLevel(work)) {
			return h.village();
		}
		MapWorkshop w = ValcombeMod.mapWorkshop();
		return w == null ? null : w.village(work);
	}

	/** L'éditeur travaille-t-il dans un atelier carte ? */
	private boolean inMapWorkshop() {
		MapWorkshop w = ValcombeMod.mapWorkshop();
		return work != null && w != null && w.isAtelier(work);
	}

	/** Un repère vient de passer de from à to (null : posé, ou retiré) avec une structure : la carte le note. */
	private void markersChanged(Village.Mark type, BlockPos from, BlockPos to) {
		if (inMapWorkshop()) {
			ValcombeMod.mapWorkshop().editorMarkersChanged(work, type, from, to);
		} else if (host() != null) {
			host().editorMarkersChanged();
		}
	}

	/** Des blocs viennent de changer : la carte de la partie est retouchée, celle d'un atelier a changé depuis son enregistrement. */
	private void edited() {
		if (inMapWorkshop()) {
			ValcombeMod.mapWorkshop().noteEdit(work);
		} else if (village() != null) {
			host().markEdited();
		}
	}

	// ------------------------------------------------------------------
	// Droits et limites
	// ------------------------------------------------------------------
	/**
	 * L'éditeur ne sert qu'à un opérateur en mode construction ; il travaille dans le monde où se tient cet opérateur
	 * (jamais dans la partie en cours, si c'est son monde).
	 */
	private Desk require(ServerPlayer p) {
		// Dans un atelier carte, ses invités s'en servent aussi, sans passer par le mode construction (ils y bâtissent déjà).
		MapWorkshop atelier = ValcombeMod.mapWorkshop();
		boolean inAtelier = server != null && atelier != null && atelier.buildsHere(p);
		if (server == null || !Atelier.isOperator(p) && !inAtelier) {
			throw new GameException("L'éditeur de carte est réservé aux opérateurs.");
		}
		McHost here = hosts.apply(p.level());
		if (here != null && here.gameRunning() && here.inGameWorld(p)) {
			throw new GameException("On ne touche pas à la carte pendant une partie.");
		}
		if (!inAtelier && !McHost.isBuilder(p.getScoreboardName())) {
			throw new GameException("L'éditeur s'utilise en mode construction : /vc carte construction.");
		}
		if (work != p.level()) {
			// Un autre monde : ce qu'on pouvait annuler l'a été ailleurs.
			forgetHistory();
			work = p.level();
		}
		return desks.computeIfAbsent(p.getScoreboardName(), k -> new Desk());
	}

	static void checkSpan(int width, int length) {
		if (width > MAX_SPAN || length > MAX_SPAN) {
			throw new GameException("Zone trop longue (" + Math.max(width, length) + " blocs) : " + MAX_SPAN + " au plus de côté. "
				+ "Procédez en plusieurs fois.");
		}
	}

	static void checkVolume(long volume) {
		if (volume > MAX_VOLUME) {
			throw new GameException("Zone trop grande (" + volume + " blocs) : " + MAX_VOLUME + " au plus par opération. "
				+ "Procédez en plusieurs fois.");
		}
	}

	/** La zone telle qu'elle est, pour pouvoir y revenir ; refusée si elle est trop grande ou sort du monde. */
	private Clip snap(Box zone) {
		checkVolume(zone.volume());
		checkSpan(zone.width(), zone.length());
		if (zone.y0() < level().getMinY() || zone.y1() > level().getMaxY()) {
			throw new GameException("Cette zone sort du monde (trop haut ou trop bas).");
		}
		return Clip.capture(level(), zone.min(), zone.width(), zone.height(), zone.length());
	}

	/** Lance une opération : elle entre dans l'historique, puis ses blocs sont posés par petits lots. */
	private void commit(String label, Box zone, Clip before, BuildQueue.Plan plan, Marker marker, Swap swap) {
		commit(label, java.util.List.of(new Piece(zone.min(), before)), plan, marker, swap == null ? java.util.List.of() : java.util.List.of(swap));
	}

	private void commit(String label, java.util.List<Piece> pieces, BuildQueue.Plan plan, Marker marker, java.util.List<Swap> swaps) {
		Change c = new Change(label, pieces, marker, swaps);
		history.record(c, c.volume());
		swaps.forEach(this::apply);
		SharedUndo.recorded(SharedUndo.Stack.STRUCTURES); // le geste est au joueur dont l'action est en cours
		// Dans le monde de la partie : sa carte est retouchée, elle sera sauvegardée avant d'être remplacée. Dans un atelier
		// carte : elle a changé depuis son dernier enregistrement.
		edited();
		host().startEdit(label, level(), plan, null);
	}

	/** « Pose de « Maison gothique » » → « pose de « Maison gothique » », pour la glisser dans une phrase. */
	private static String lower(String label) {
		return label.isEmpty() ? label : label.substring(0, 1).toLowerCase(Locale.ROOT) + label.substring(1);
	}

	private static final String UNDO = " Revenir en arrière : /vc annuler.";

	// ------------------------------------------------------------------
	// Annuler, rétablir
	// ------------------------------------------------------------------
	/** Combien d'opérations de l'éditeur on peut annuler (pour l'« annuler » commun, voir SharedUndo). */
	int undoable() {
		return history.undoable();
	}

	public String undo(ServerPlayer p, int times) {
		return swap(p, true, times);
	}

	public String redo(ServerPlayer p, int times) {
		return swap(p, false, times);
	}

	private String swap(ServerPlayer p, boolean undo, int times) {
		require(p);
		host().requireFree();
		int n = Math.min(Math.max(1, times), undo ? history.undoable() : history.redoable());
		if (n == 0) {
			throw new GameException(undo ? "Rien à annuler." : "Rien à rétablir.");
		}
		String label = step(undo, n);
		return n == 1 ? (undo ? "Annulé : " : "Rétabli : ") + lower(label) + "."
			: n + " opérations " + (undo ? "annulées." : "rétablies.");
	}

	/** Défait (ou refait) une opération ; les suivantes s'enchaînent une fois ses blocs posés. */
	private String step(boolean undo, int left) {
		Change c = undo ? history.takeUndo() : history.takeRedo();
		if (c == null) {
			return "";
		}
		// L'état actuel des zones devient ce qu'il faudra remettre pour revenir sur ce pas.
		java.util.List<Piece> now = new java.util.ArrayList<>();
		BuildQueue.Plan plan = new BuildQueue.Plan();
		for (Piece piece : c.pieces()) {
			placed.removeIf(pl -> overlaps(pl.zone(), piece.zone()));
			now.add(new Piece(piece.corner(), Clip.capture(level(), piece.corner(), piece.before().width, piece.before().height,
				piece.before().length)));
			plan.then(piece.before().plan(level(), piece.corner(), false, false));
		}
		java.util.List<Swap> back = c.swaps().stream().map(w -> new Swap(w.removed(), w.added())).toList();
		back.forEach(this::apply);
		Change inverse = new Change(c.label(), now, c.marker() == null ? null : toggle(c.marker()), back);
		if (undo) {
			history.putRedo(inverse, inverse.volume());
		} else {
			history.putUndo(inverse, inverse.volume());
		}
		edited();
		host().startEdit((undo ? "Annulation : " : "Rétablissement : ") + lower(c.label()), level(), plan,
			left > 1 ? () -> step(undo, left - 1) : null);
		return c.label();
	}

	/** Tient la liste des bâtiments de l'atelier carte d'accord avec ce qui vient d'être posé, retiré ou déplacé. */
	private void apply(Swap swap) {
		Village v = swap == null || !inMapWorkshop() ? null : village();
		if (v == null) {
			return;
		}
		java.util.List<Village.Batiment> list = new java.util.ArrayList<>(v.batiments());
		// Par sa place, pas par sa fiche : une retouche sur place a pu l'agrandir entre-temps.
		int at = -1;
		for (int i = 0; swap.removed() != null && at < 0 && i < list.size(); i++) {
			at = feet(list.get(i)).equals(feet(swap.removed())) ? i : -1;
		}
		if (at >= 0) {
			list.remove(at);
		}
		if (swap.added() != null) {
			list.add(at >= 0 ? at : list.size(), swap.added());
		}
		v.setBatiments(list);
	}

	/** Défait ce qu'une opération a fait d'un repère ; renvoie de quoi le refaire. */
	private Marker toggle(Marker m) {
		Village v = village();
		boolean house = m.type() == Village.Mark.HOUSE;
		if (house && m.previous() != null) {
			// Une maison déplacée : elle revient d'où elle vient.
			Village.Hit h = v == null ? null : v.markerAt(m.pos(), Village.Mark.HOUSE, 0);
			if (h != null) {
				v.moveMarker(h, m.previous());
				markersChanged(m.type(), m.pos(), m.previous());
			}
			return new Marker(m.type(), m.previous(), m.pos(), true);
		}
		int index = m.index();
		if (v != null) {
			if (house) {
				Village.Hit h = v.markerAt(m.pos(), Village.Mark.HOUSE, 0);
				if (m.present() && h != null && v.markerPos(h).equals(m.pos())) {
					index = h.index();
					v.removeMarker(h);
					markersChanged(m.type(), m.pos(), null);
				} else if (!m.present() && h == null && v.houseCount() < McHost.MAX_MARKERS) {
					v.addHouse(m.index(), m.pos());
					markersChanged(m.type(), null, m.pos());
				}
			} else if (m.present() && m.pos().equals(v.convocation())) {
				v.setConvocation(m.previous());
				markersChanged(m.type(), m.pos(), m.previous());
			} else if (!m.present()) {
				BlockPos previous = v.convocation();
				v.setConvocation(m.pos());
				markersChanged(m.type(), previous, m.pos());
				return new Marker(m.type(), m.pos(), previous, true);
			}
		}
		return new Marker(m.type(), m.pos(), m.previous(), !m.present(), index);
	}

	/** La carte a changé (autre carte, partie lancée) : ce qu'on pouvait annuler n'a plus de sens. */
	void forgetHistory() {
		history.clear();
		placed.clear();
	}

	private static boolean overlaps(Box a, Box b) {
		return a.x0() <= b.x1() && b.x0() <= a.x1() && a.y0() <= b.y1() && b.y0() <= a.y1() && a.z0() <= b.z1() && b.z0() <= a.z1();
	}

	/** Numéro de la structure posée qui contient ce bloc (la plus récente d'abord), ou -1. */
	public int placedAt(BlockPos p) {
		for (int i = placed.size() - 1; i >= 0; i--) {
			if (placed.get(i).zone().contains(p)) {
				return i;
			}
		}
		return -1;
	}

	/** Le nom d'une structure posée, pour le menu de l'outil « Carte : main ». */
	public String placedName(int index) {
		Placed pl = placedEntry(index);
		try {
			return store.def(pl.id()).nom;
		} catch (GameException gone) {
			return pl.id();
		}
	}

	private Placed placedEntry(int index) {
		if (index < 0 || index >= placed.size()) {
			throw new GameException("Cette structure n'est plus là (la carte ou l'historique a changé).");
		}
		return placed.get(index);
	}

	/**
	 * Agit sur une structure posée : « retirer » remet le terrain d'avant, « tourner » et « retourner » la reposent
	 * autrement au même endroit, « deplacer » la retire et la remet en main pour la poser ailleurs.
	 */
	public String actOnPlaced(ServerPlayer p, int index, String action) {
		Desk d = require(p);
		host().requireFree();
		Placed pl = placedEntry(index);
		String nom = placedName(index);
		switch (action) {
			case "retirer", "deplacer" -> {
				Clip now = snap(pl.zone());
				Marker gone = pl.marker() == null || !pl.marker().present() ? null : toggle(pl.marker());
				commit("Retrait de « " + nom + " »", pl.zone(), now, pl.before().plan(level(), pl.corner(), false, false), gone,
					new Swap(null, batimentAt(pl.feet())));
				placed.remove(index);
				if (action.equals("retirer")) {
					return "« " + nom + " » retirée : le terrain d'avant est revenu." + UNDO;
				}
				d.structure = pl.id();
				d.turn = pl.turn();
				ValcombeUi.holdMapTool(p, ValcombeUi.MapTool.STRUCTURE);
				sendGhost(p, d);
				return "« " + nom + " » reprise en main : visez où la reposer, puis clic droit.";
			}
			case "tourner", "retourner" -> {
				StructureStore.Def def = store.def(pl.id());
				Turn turn = action.equals("tourner") ? pl.turn().rotated() : pl.turn().mirrored();
				Clip clip = store.clip(def.id).turned(turn);
				BlockPos corner = corner(def, turn, pl.feet());
				Box zone = Box.at(corner, clip.width, clip.height, clip.length);
				Box all = zone.union(pl.zone());
				Clip before = snap(all);
				// Le terrain qu'aura la nouvelle zone une fois l'ancienne pose effacée.
				Clip terrain = snap(zone).withPatch(corner, pl.before(), pl.corner());
				BuildQueue.Plan plan = pl.before().plan(level(), pl.corner(), false, false)
					.then(clip.plan(level(), corner, false, def.fournie));
				commit((action.equals("tourner") ? "Rotation de « " : "Retournement de « ") + nom + " »", all, before, plan, null, new Swap(batiment(nom, def.repere, pl.feet(), zone, terrain, turn.quarters()), batimentAt(pl.feet())));
				placed.set(index, new Placed(pl.id(), pl.feet(), turn, corner, zone, terrain, pl.marker()));
				return "« " + nom + " » " + (turn.label().isEmpty() ? "dans son orientation d'origine" : turn.label()) + "." + UNDO;
			}
			default -> throw new GameException("Action inconnue : " + action + " (retirer, deplacer, tourner, retourner).");
		}
	}

	// ------------------------------------------------------------------
	// Les bâtiments d'un atelier carte, que sa main prend d'un bloc
	// ------------------------------------------------------------------
	/** Un bâtiment qui vient d'être posé là, et le terrain qu'il recouvre. */
	private Village.Batiment batiment(String nom, String repere, BlockPos feet, Box zone, Clip terrain, int tour) {
		Village.Batiment b = new Village.Batiment(nom, repere, new int[] {feet.getX(), feet.getY(), feet.getZ()},
			new int[] {zone.x0(), zone.y0(), zone.z0(), zone.x1(), zone.y1(), zone.z1()}, tour);
		terrains.put(b, terrain);
		return b;
	}

	/** Le bâtiment de cet atelier carte dont l'ancre est là, ou null. */
	private Village.Batiment batimentAt(BlockPos feet) {
		Village v = inMapWorkshop() ? village() : null;
		if (v == null) {
			return null;
		}
		for (Village.Batiment b : v.batiments()) {
			if (feet.equals(feet(b))) {
				return b;
			}
		}
		return null;
	}

	/** Un village généré déduit la liste de ses bâtiments de ses repères : au premier geste, elle est tenue pour de bon. */
	private static void keepList(Village v) {
		if (v != null) {
			v.setBatiments(v.batiments());
		}
	}

	private static BlockPos feet(Village.Batiment b) {
		return new BlockPos(b.pieds()[0], b.pieds()[1], b.pieds()[2]);
	}

	/** Un bâtiment décollé du sol : ses blocs (les cases du terrain restent vides), et le terrain à remettre dessous. */
	private record Lifted(Village.Batiment b, Box zone, Clip now, Clip clip, Clip terrain) {
	}

	private Lifted lift(BlockPos feet) {
		Village.Batiment b = batimentAt(feet);
		if (b == null) {
			throw new GameException("Ce bâtiment n'est plus là : visez-le de nouveau.");
		}
		int[] c = b.boite();
		Box zone = new Box(c[0], c[1], c[2], c[3], c[4], c[5]);
		Clip now = snap(zone);
		Clip terrain = terrains.get(b);
		if (terrain == null) {
			terrain = guessTerrain(zone);
		}
		Clip clip = now.minus(terrain);
		if (clip.count() == 0) {
			village().setBatiments(village().batiments().stream().filter(o -> !feet.equals(feet(o))).toList());
			throw new GameException("Il ne reste rien de ce bâtiment.");
		}
		return new Lifted(b, zone, now, clip, terrain);
	}

	/**
	 * Le terrain sous un bâtiment dont on n'a pas vu la pose (village généré, carte rouverte) : à chaque hauteur, le bloc
	 * le plus courant tout autour de lui.
	 */
	private Clip guessTerrain(Box z) {
		java.util.List<BlockState> palette = new java.util.ArrayList<>();
		int[] cells = new int[(int) z.volume()];
		int layer = z.width() * z.length();
		BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
		for (int y = 0; y < z.height(); y++) {
			Map<BlockState, Integer> seen = new HashMap<>();
			for (int x = z.x0() - 1; x <= z.x1() + 1; x++) {
				seen.merge(level().getBlockState(m.set(x, z.y0() + y, z.z0() - 1)), 1, Integer::sum);
				seen.merge(level().getBlockState(m.set(x, z.y0() + y, z.z1() + 1)), 1, Integer::sum);
			}
			for (int l = z.z0(); l <= z.z1(); l++) {
				seen.merge(level().getBlockState(m.set(z.x0() - 1, z.y0() + y, l)), 1, Integer::sum);
				seen.merge(level().getBlockState(m.set(z.x1() + 1, z.y0() + y, l)), 1, Integer::sum);
			}
			palette.add(java.util.Collections.max(seen.entrySet(), Map.Entry.comparingByValue()).getKey());
			java.util.Arrays.fill(cells, y * layer, (y + 1) * layer, y);
		}
		return new Clip(z.width(), z.height(), z.length(), palette, cells, new HashMap<>());
	}

	/** Le repère que porte un bâtiment, s'il est encore à sa place ; null sinon. */
	private static Village.Mark markOf(Village v, Village.Batiment b) {
		BlockPos at = feet(b);
		if (b.repere().equals("maison") && v.markerAt(at, Village.Mark.HOUSE, 0) != null) {
			return Village.Mark.HOUSE;
		}
		return b.repere().equals("salle") && at.equals(v.convocation()) ? Village.Mark.ROOM : null;
	}

	/**
	 * Déplace le bâtiment dont l'ancre est en from jusqu'en to, tourné de quarters quarts de tour, tel qu'il est maintenant
	 * (retouches à la main comprises) ; le terrain revient à sa place et sa maison garde son numéro. Un seul geste à annuler.
	 */
	String moveBuilding(ServerPlayer p, BlockPos from, BlockPos to, int quarters) {
		require(p);
		host().requireFree();
		Village v = village();
		keepList(v);
		Lifted l = lift(from);
		McHost.requireNear(v, to);
		Turn turn = new Turn(quarters, false);
		Clip clip = l.clip().turned(turn);
		int ax = from.getX() - l.zone().x0();
		int az = from.getZ() - l.zone().z0();
		int w = l.zone().width();
		int d = l.zone().length();
		BlockPos corner = to.offset(-turn.x(ax, az, w, d), l.zone().y0() - from.getY(), -turn.z(ax, az, w, d));
		Box zone = Box.at(corner, clip.width, clip.height, clip.length);
		Clip there = snap(zone);
		Clip terrain = there.withPatch(corner, l.terrain(), l.zone().min());
		Village.Mark mark = markOf(v, l.b());
		Marker marker = null;
		if (mark != null && !from.equals(to)) {
			v.moveMarker(new Village.Hit(mark, mark == Village.Mark.HOUSE ? v.markerAt(from, mark, 0).index() : 0), to);
			markersChanged(mark, from, to);
			marker = new Marker(mark, to, from, true);
		}
		placed.removeIf(pl -> pl.feet().equals(from));
		commit((from.equals(to) ? "Rotation de « " : "Déplacement de « ") + l.b().nom() + " »",
			java.util.List.of(new Piece(l.zone().min(), l.now()), new Piece(corner, there)),
			l.terrain().plan(level(), l.zone().min(), false, false).then(clip.plan(level(), corner, false, false)), marker,
			java.util.List.of(new Swap(batiment(l.b().nom(), l.b().repere(), to, zone, terrain, (l.b().tour() + quarters) & 3), l.b())));
		return (from.equals(to) ? "Tourné : " : "Déplacé : ") + l.b().nom();
	}

	/** Retire le bâtiment dont l'ancre est là, son repère avec lui : le terrain revient. */
	String removeBuilding(ServerPlayer p, BlockPos feet) {
		require(p);
		host().requireFree();
		Village v = village();
		keepList(v);
		Lifted l = lift(feet);
		Village.Mark mark = markOf(v, l.b());
		Marker marker = mark == null ? null : toggle(new Marker(mark, feet, null, true));
		placed.removeIf(pl -> pl.feet().equals(feet));
		commit("Retrait de « " + l.b().nom() + " »", l.zone(), l.now(), l.terrain().plan(level(), l.zone().min(), false, false), marker,
			new Swap(null, l.b()));
		return "Retiré : " + l.b().nom();
	}

	/** Un modèle à mettre à la place d'un bâtiment : ses blocs, la case de ses pieds, et ses quarts de tour depuis le catalogue. */
	private record Model(String nom, Clip clip, int ax, int ay, int az, int tour) {
	}

	/** Les bâtiments de la même sorte que celui-ci : toutes les maisons, ou toutes les fontaines. */
	private static java.util.List<Village.Batiment> same(Village v, Village.Batiment one) {
		return v.batiments().stream().filter(b -> one.repere().isEmpty() ? b.repere().isEmpty() && b.nom().equals(one.nom())
			: b.repere().equals(one.repere())).toList();
	}

	/** Met ce modèle à la place de ces bâtiments, chacun gardant sa place, son côté et son repère. Un seul geste à annuler. */
	private int replace(String label, java.util.List<Village.Batiment> targets, Model m) {
		java.util.List<Piece> pieces = new java.util.ArrayList<>();
		java.util.List<Swap> swaps = new java.util.ArrayList<>();
		BuildQueue.Plan plan = new BuildQueue.Plan();
		for (Village.Batiment b : targets) {
			BlockPos feet = feet(b);
			Lifted l = lift(feet);
			Turn turn = new Turn(b.tour() - m.tour(), false);
			Clip clip = m.clip().turned(turn);
			BlockPos corner = feet.offset(-turn.x(m.ax(), m.az(), m.clip().width, m.clip().length), -m.ay(),
				-turn.z(m.ax(), m.az(), m.clip().width, m.clip().length));
			Box zone = Box.at(corner, clip.width, clip.height, clip.length);
			Clip there = snap(zone);
			pieces.add(new Piece(l.zone().min(), l.now()));
			pieces.add(new Piece(corner, there));
			plan.then(l.terrain().plan(level(), l.zone().min(), false, false)).then(clip.plan(level(), corner, false, false));
			swaps.add(new Swap(batiment(m.nom(), b.repere(), feet, zone, there.withPatch(corner, l.terrain(), l.zone().min()), b.tour()), b));
			placed.removeIf(pl -> pl.feet().equals(feet));
		}
		commit(label, pieces, plan, null, swaps);
		return targets.size();
	}

	/** Donne un autre modèle du catalogue au bâtiment dont l'ancre est là, ou à tous ceux de sa sorte. */
	String changeBuilding(ServerPlayer p, BlockPos feet, String id, boolean all) {
		require(p);
		host().requireFree();
		Village v = village();
		keepList(v);
		Village.Batiment one = batimentAt(feet);
		if (one == null) {
			throw new GameException("Ce bâtiment n'est plus là.");
		}
		StructureStore.Def def = store.def(id);
		if (!def.repere.equals(one.repere())) {
			throw new GameException("Ce modèle n'est pas de la même sorte.");
		}
		int n = replace("Changement de modèle", all ? same(v, one) : java.util.List.of(one),
			new Model(def.nom, store.clip(id), def.ancre[0], def.ancre[1], def.ancre[2], 0));
		return n > 1 ? "Changés : " + n + " bâtiments" : "Changé : " + def.nom;
	}

	/** Un bâtiment qu'un joueur retouche bloc par bloc : ce qui se trouvait là, et tout autour, quand il a commencé. */
	private record Retouche(ServerLevel level, Village.Batiment b, Box around, Clip before) {
	}

	private final Map<String, Retouche> retouches = new HashMap<>();
	/** On peut agrandir un bâtiment en le retouchant : de combien autour, et de combien au-dessus. */
	static final int GROW = 9;
	static final int GROW_UP = 20;
	private final Etabli etabli = new Etabli(this);

	Etabli etabli() {
		return etabli;
	}

	/** Conduit ce joueur devant le bâtiment dont l'ancre est là, pour le retoucher à la main. */
	String enterBuilding(ServerPlayer p, BlockPos feet) {
		Village.Batiment b = begin(p, feet).b();
		int[] c = b.boite();
		int q = b.tour() & 3;
		int dx = q == 1 ? 1 : q == 3 ? -1 : 0;
		int dz = q == 0 ? -1 : q == 2 ? 1 : 0;
		double x = dx == 0 ? feet.getX() + 0.5 : dx > 0 ? c[3] + 7 : c[0] - 6;
		double z = dz == 0 ? feet.getZ() + 0.5 : dz > 0 ? c[5] + 7 : c[2] - 6;
		p.getAbilities().flying = p.getAbilities().mayfly;
		p.onUpdateAbilities();
		p.teleportTo(level(), x, feet.getY() + 3, z, java.util.Set.of(), q * 90f, 12f, false);
		return "";
	}

	/** La retouche de ce bâtiment par ce joueur : celle qu'il a commencée, sinon une nouvelle. */
	private Retouche begin(ServerPlayer p, BlockPos feet) {
		require(p);
		host().requireFree();
		Village.Batiment b = batimentAt(feet);
		if (b == null) {
			throw new GameException("Ce bâtiment n'est plus là.");
		}
		Retouche now = retouches.get(p.getScoreboardName());
		if (now != null && now.level() == level() && feet(now.b()).equals(feet)) {
			return now;
		}
		if (now != null && now.level() == level() && differs(now)) {
			finishBuilding(p, "une"); // un autre était resté en chantier : ce qu'il est devenu compte
			b = batimentAt(feet);
		}
		int[] c = b.boite();
		Box around = new Box(c[0] - GROW, c[1], c[2] - GROW, c[3] + GROW, Math.min(level().getMaxY(), c[4] + GROW_UP), c[5] + GROW);
		Retouche r = new Retouche(level(), b, around, snap(around));
		retouches.put(p.getScoreboardName(), r);
		etabli.forget(p.getScoreboardName());
		return r;
	}

	/** Ce bâtiment sur l'Établi : tout ce qui l'entoure, et le terrain sans lui. */
	Etabli.Zone retouche(ServerPlayer p, BlockPos feet) {
		Retouche r = begin(p, feet);
		int[] c = r.b().boite();
		Box was = new Box(c[0], c[1], c[2], c[3], c[4], c[5]);
		Clip ground = terrains.get(r.b());
		Clip sol = r.before().withPatch(r.around().min(), ground == null ? guessTerrain(was) : ground, was.min());
		return new Etabli.Zone(r.level(), r.around().min(), sol, feet, r.b().nom(), r.b().repere(), null);
	}

	void requireRetouche(ServerPlayer p) {
		require(p);
		host().requireFree();
		if (!retouches.containsKey(p.getScoreboardName())) {
			throw new GameException("Aucun bâtiment en cours de retouche.");
		}
	}

	/** Le bâtiment que ce joueur retouche a-t-il changé depuis qu'il a commencé ? */
	boolean retouched(ServerPlayer p) {
		Retouche r = retouches.get(p.getScoreboardName());
		return r != null && r.level() == level() && differs(r);
	}

	private boolean differs(Retouche r) {
		Box a = r.around();
		BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
		for (int i = 0; i < r.before().cells.length; i++) {
			m.set(a.x0() + i % a.width(), a.y0() + i / (a.width() * a.length()), a.z0() + i / a.width() % a.length());
			if (level().getBlockState(m) != r.before().palette.get(r.before().cells[i])) {
				return true;
			}
		}
		return false;
	}

	/** De combien de quarts ce bâtiment est tourné depuis le catalogue. */
	int quarters(ServerLevel level, BlockPos feet) {
		Village.Batiment b = work == level ? batimentAt(feet) : null;
		return b == null ? 0 : b.tour();
	}

	/**
	 * Fin d'une retouche : le bâtiment devient ce qu'il est maintenant (« une »), tous ceux de sa sorte aussi (« toutes »),
	 * ou il entre en plus au catalogue (« modele »).
	 */
	String finishBuilding(ServerPlayer p, String choice) {
		require(p);
		Retouche r = retouches.get(p.getScoreboardName());
		if (r == null || r.level() != level()) {
			throw new GameException("Aucun bâtiment en cours de retouche.");
		}
		host().requireFree();
		if (!differs(r)) {
			retouches.remove(p.getScoreboardName());
			etabli.forget(p.getScoreboardName());
			return "";
		}
		BlockPos feet = feet(r.b());
		Village v = village();
		keepList(v);
		Village.Batiment old = batimentAt(feet);
		if (old == null) {
			retouches.remove(p.getScoreboardName());
			throw new GameException("Ce bâtiment n'est plus là.");
		}
		int[] c = old.boite();
		Box was = new Box(c[0], c[1], c[2], c[3], c[4], c[5]);
		Box zone = was;
		BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
		Box a = r.around();
		for (int i = 0; i < r.before().cells.length; i++) {
			int x = a.x0() + i % a.width();
			int y = a.y0() + i / (a.width() * a.length());
			int z = a.z0() + i / a.width() % a.length();
			if (level().getBlockState(m.set(x, y, z)) != r.before().palette.get(r.before().cells[i])) {
				zone = zone.union(new Box(x, y, z, x, y, z));
			}
		}
		Clip ground = terrains.get(old);
		Clip terrain = snap(zone).withPatch(zone.min(), r.before(), a.min()).withPatch(zone.min(), ground == null ? guessTerrain(was) : ground,
			was.min());
		Village.Batiment now = batiment(old.nom(), old.repere(), feet, zone, terrain, old.tour());
		apply(new Swap(now, old));
		// D'un seul geste à annuler, une fois la retouche finie.
		Change c1 = new Change("Retouche de « " + old.nom() + " »", java.util.List.of(new Piece(a.min(), r.before())), null,
			java.util.List.of(new Swap(now, old)));
		history.record(c1, c1.volume());
		SharedUndo.recorded(SharedUndo.Stack.STRUCTURES);
		edited();
		retouches.remove(p.getScoreboardName());
		etabli.forget(p.getScoreboardName());
		if (choice.equals("une")) {
			return "Gardé : " + now.nom();
		}
		Lifted l = lift(feet);
		int ax = feet.getX() - zone.x0();
		int ay = feet.getY() - zone.y0();
		int az = feet.getZ() - zone.z0();
		if (choice.equals("toutes")) {
			java.util.List<Village.Batiment> others = same(v, now).stream().filter(b -> !feet.equals(feet(b))).toList();
			if (others.isEmpty()) {
				return "Gardé : " + now.nom();
			}
			return "Changés : " + (1 + replace("Changement de modèle", others, new Model(now.nom(), l.clip(), ax, ay, az, now.tour())))
				+ " bâtiments";
		}
		if (!Atelier.isOperator(p)) {
			throw new GameException("Le catalogue est réservé aux opérateurs.");
		}
		// Au catalogue, la porte est au nord : le modèle se posera ensuite comme les autres.
		Turn home = new Turn(-now.tour(), false);
		String base = now.repere().equals("maison") ? "Ma maison" : now.repere().equals("salle") ? "Ma salle" : "Mon modèle";
		String nom = base;
		for (int n = 2; hasName(nom); n++) {
			nom = base + " " + n;
		}
		store.save(store.freeId(nom, x -> false), nom, StructureStore.safe(l.clip()).turned(home), new BlockPos(home.x(ax, az, zone.width(),
			zone.length()), ay, home.z(ax, az, zone.width(), zone.length())), now.repere());
		return "Ajouté aux modèles : " + nom;
	}

	private boolean hasName(String nom) {
		return store.list().stream().anyMatch(d -> d.nom.equals(nom));
	}

	/** Pose une structure du catalogue, ses pieds en feet, sans passer par l'outil « Carte : structure ». */
	String placeAt(ServerPlayer p, String id, BlockPos feet, int quarters) {
		require(p);
		StructureStore.Def def = store.def(id);
		put(def, new Turn(quarters, false), feet);
		return "Posé : " + def.nom;
	}

	/**
	 * La maquette de ce que la main tient, pour l'aperçu du mod : un bâtiment de la carte tel qu'il est, ou une structure du
	 * catalogue. Avec la case de son ancre (ax, ay, az), que le client garde sous le regard.
	 */
	void sendHeld(ServerPlayer p, String id, BlockPos feet) {
		require(p);
		com.google.gson.JsonObject o;
		int[] anchor;
		if (feet != null) {
			Lifted l = lift(feet);
			o = model(l.b().nom(), l.b().nom(), l.clip(), "main");
			anchor = new int[] {feet.getX() - l.zone().x0(), feet.getY() - l.zone().y0(), feet.getZ() - l.zone().z0()};
		} else {
			StructureStore.Def def = store.def(id);
			o = model(def.id, def.nom, store.clip(id), "main");
			anchor = def.ancre;
		}
		o.addProperty("ax", anchor[0]);
		o.addProperty("ay", anchor[1]);
		o.addProperty("az", anchor[2]);
		sendPreview(p, o.toString());
	}

	/** Un constructeur quitte le mode construction : la structure qu'il avait en main est rendue. */
	void forget(String name) {
		desks.remove(name);
	}

	// ------------------------------------------------------------------
	// Structures du catalogue : choisir, orienter, poser, enregistrer
	// ------------------------------------------------------------------
	/** Prend une structure du catalogue en main ; l'outil « Carte : structure » la posera. */
	public String choose(ServerPlayer p, String id) {
		Desk d = require(p);
		StructureStore.Def def = store.def(id);
		store.clip(id); // lue tout de suite : un fichier abîmé se signale ici, pas au moment de poser
		d.structure = def.id;
		d.turn = Turn.NONE;
		ValcombeUi.holdMapTool(p, ValcombeUi.MapTool.STRUCTURE);
		sendGhost(p, d);
		return "« " + def.nom + " » en main (" + def.taille[0] + " × " + def.taille[1] + " × " + def.taille[2] + "). Visez un bloc : son fantôme "
			+ "montre où elle sera posée. Clic droit avec l'outil « Carte : structure » : la poser. Accroupi + clic droit : "
			+ "la tourner. Clic gauche : la retourner.";
	}

	private StructureStore.Def chosen(Desk d) {
		if (d.structure == null) {
			throw new GameException("Aucune structure en main : /vc structure poser <id> (catalogue : /vc structure liste).");
		}
		return store.def(d.structure);
	}

	public String rotate(ServerPlayer p) {
		Desk d = require(p);
		StructureStore.Def def = chosen(d);
		d.turn = d.turn.rotated();
		sendGhost(p, d);
		return "« " + def.nom + " » " + (d.turn.label().isEmpty() ? "dans son orientation d'origine" : d.turn.label()) + ".";
	}

	public String mirror(ServerPlayer p) {
		Desk d = require(p);
		StructureStore.Def def = chosen(d);
		// Un clic gauche maintenu redemande le miroir plusieurs fois par seconde : on n'en garde qu'un.
		if (ticks - d.lastFlip < 8) {
			return "";
		}
		d.lastFlip = ticks;
		d.turn = d.turn.mirrored();
		sendGhost(p, d);
		return "« " + def.nom + " » " + (d.turn.label().isEmpty() ? "dans son orientation d'origine" : d.turn.label()) + ".";
	}

	public String stopPlacing(ServerPlayer p) {
		Desk d = require(p);
		d.structure = null;
		ghostOff(p, d);
		return "Plus de structure en main.";
	}

	/** Où tombe le coin le plus bas de la structure quand les pieds sont en feet. */
	private static BlockPos corner(StructureStore.Def def, Turn turn, BlockPos feet) {
		int w = def.taille[0];
		int l = def.taille[2];
		return feet.offset(-turn.x(def.ancre[0], def.ancre[2], w, l), -def.ancre[1], -turn.z(def.ancre[0], def.ancre[2], w, l));
	}

	/** Pose la structure en main sur le bloc cliqué, dans l'orientation choisie, avec son repère s'il y a une carte. */
	public String place(ServerPlayer p, BlockPos clicked) {
		Desk d = require(p);
		host().requireFree();
		StructureStore.Def def = chosen(d);
		String with = put(def, d.turn, clicked.above());
		return "« " + def.nom + " » posée" + (d.turn.label().isEmpty() ? "" : " (" + d.turn.label() + ")") + with + "."
			+ " L'outil « Carte : main » la reprend, la tourne ou la retire." + UNDO;
	}

	/** Pose cette structure, ses pieds en feet, avec son repère s'il y a une carte ; renvoie ce qu'on dira de ce repère. */
	private String put(StructureStore.Def def, Turn turn, BlockPos feet) {
		host().requireFree();
		Clip clip = store.clip(def.id).turned(turn);
		BlockPos corner = corner(def, turn, feet);
		Box zone = Box.at(corner, clip.width, clip.height, clip.length);
		Village v = village();
		boolean house = v != null && def.repere.equals("maison");
		boolean room = v != null && def.repere.equals("salle");
		if (house) {
			host().requireRoom(v, false);
		}
		if (house || room || v != null && inMapWorkshop()) {
			McHost.requireNear(v, feet);
		}
		Clip before = snap(zone);
		Marker marker = null;
		String with = "";
		if (house) {
			v.addHouse(feet);
			marker = new Marker(Village.Mark.HOUSE, feet, null, true);
			with = ", avec le repère de la maison " + v.houseCount();
		} else if (room) {
			marker = new Marker(Village.Mark.ROOM, feet, v.convocation(), true);
			v.setConvocation(feet);
			with = ", avec le repère de la salle de convocation";
		}
		if (marker != null) {
			markersChanged(marker.type(), marker.previous(), feet);
		}
		commit("Pose de « " + def.nom + " »", zone, before, clip.plan(level(), corner, false, def.fournie), marker,
			v == null || !inMapWorkshop() ? null : new Swap(batiment(def.nom, def.repere, feet, zone, before, turn.quarters()), null));
		placed.add(new Placed(def.id, feet, turn, corner, zone, before, marker));
		return with;
	}

	/** Pose la structure en main à ses pieds (sans viser), pour les commandes. */
	public String placeHere(ServerPlayer p) {
		return place(p, p.blockPosition().below());
	}

	// ------------------------------------------------------------------
	// Maquettes et fantôme (mod client) : la structure en 3D avant de la choisir, puis là où on la posera
	// ------------------------------------------------------------------
	/** Au-delà, pas de maquette (le paquet resterait raisonnable, mais l'écran n'en montrerait qu'une bouillie). */
	static final int MODEL_MAX_CELLS = 96 * 96 * 48;

	/**
	 * La structure telle que le client la dessine : taille, palette (noms des blocs, sans l'air) et cases en
	 * base64 (un octet par case, 0 : vide, n : n-ième bloc de la palette ; deux octets si la palette dépasse 255).
	 */
	String modelJson(String id, Turn turn, String kind) {
		StructureStore.Def def = store.def(id);
		return model(def.id, def.nom, store.clip(id).turned(turn), kind).toString();
	}

	private static com.google.gson.JsonObject model(String id, String nom, Clip clip, String kind) {
		com.google.gson.JsonObject o = new com.google.gson.JsonObject();
		o.addProperty("kind", kind);
		o.addProperty("id", id);
		o.addProperty("nom", nom);
		o.addProperty("w", clip.width);
		o.addProperty("h", clip.height);
		o.addProperty("l", clip.length);
		if (clip.cells.length > MODEL_MAX_CELLS) {
			o.addProperty("tropGrande", true);
			return o;
		}
		java.util.List<String> names = new java.util.ArrayList<>();
		int[] rank = new int[clip.palette.size()];
		for (int i = 0; i < clip.palette.size(); i++) {
			BlockState s = clip.palette.get(i);
			if (s.isAir() || s.is(Blocks.STRUCTURE_VOID)) {
				rank[i] = 0;
			} else {
				names.add(BuiltInRegistries.BLOCK.getKey(s.getBlock()).toString());
				rank[i] = names.size();
			}
		}
		boolean wide = names.size() > 255;
		byte[] raw = new byte[clip.cells.length * (wide ? 2 : 1)];
		for (int i = 0; i < clip.cells.length; i++) {
			int v = clip.cells[i] == Clip.EMPTY ? 0 : rank[clip.cells[i]];
			if (wide) {
				raw[2 * i] = (byte) (v >> 8);
				raw[2 * i + 1] = (byte) v;
			} else {
				raw[i] = (byte) v;
			}
		}
		com.google.gson.JsonArray pal = new com.google.gson.JsonArray();
		names.forEach(pal::add);
		o.add("palette", pal);
		o.addProperty("large", wide);
		o.addProperty("cases", java.util.Base64.getEncoder().encodeToString(raw));
		return o;
	}

	static void sendPreview(ServerPlayer p, String json) {
		if (ViewSync.hasClientMod(p)) {
			net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(p, new fr.valcombe.net.ValcombeNet.PreviewPayload(json));
		}
	}

	/** La maquette d'une structure du catalogue, pour l'écran de ce joueur. */
	public String sendModel(ServerPlayer p, String id) {
		if (!ViewSync.hasClientMod(p)) {
			throw new GameException("La maquette s'affiche dans l'écran de l'Atelier, qui demande le mod de Valcombe sur votre jeu.");
		}
		sendPreview(p, modelJson(id, Turn.NONE, "maquette"));
		return "";
	}

	/** La structure en main, dans son orientation : le client en dessine le fantôme là où l'on vise. */
	private void sendGhost(ServerPlayer p, Desk d) {
		if (d.structure == null) {
			ghostOff(p, d);
			return;
		}
		try {
			sendPreview(p, modelJson(d.structure, d.turn, "fantome"));
			d.ghost = true;
		} catch (GameException gone) {
			ghostOff(p, d);
		}
	}

	private void ghostOff(ServerPlayer p, Desk d) {
		if (d.ghost) {
			sendPreview(p, "{\"kind\":\"fantome\",\"off\":true}");
			d.ghost = false;
		}
	}

	// ------------------------------------------------------------------
	// Ce que voit le constructeur : contours en particules, ligne d'état
	// ------------------------------------------------------------------
	private static BlockPos aimed(ServerPlayer p) {
		HitResult h = p.pick(64, 1f, false);
		return h instanceof BlockHitResult b && h.getType() == HitResult.Type.BLOCK ? b.getBlockPos() : null;
	}

	/** Appelé à chaque tick : deux fois par seconde, redessine l'aperçu de la structure en main. */
	void tick() {
		ticks++;
		if (server == null || desks.isEmpty() || ticks % 10 != 0) {
			return;
		}
		for (Map.Entry<String, Desk> e : desks.entrySet()) {
			ServerPlayer p = server.getPlayerList().getPlayerByName(e.getKey());
			Desk d = e.getValue();
			MapWorkshop atelier = ValcombeMod.mapWorkshop();
			if (p == null || !McHost.isBuilder(e.getKey()) && (atelier == null || !atelier.buildsHere(p)) || p.level() != work) {
				continue;
			}
			boolean holding = d.structure != null && ValcombeUi.mapTool(p.getMainHandItem()) == ValcombeUi.MapTool.STRUCTURE;
			if (!holding && d.ghost) {
				sendPreview(p, "{\"kind\":\"fantomeA\",\"hors\":true}");
			}
			if (holding) {
				BlockPos aim = aimed(p);
				if (aim == null && d.ghost) {
					sendPreview(p, "{\"kind\":\"fantomeA\",\"hors\":true}");
				}
				if (aim != null) {
					try {
						StructureStore.Def def = store.def(d.structure);
						BlockPos feet = aim.above();
						BlockPos c = corner(def, d.turn, feet);
						if (d.ghost) {
							// Le client dessine le fantôme en 3D à ce coin ; les particules restent pour un jeu sans le mod.
							sendPreview(p, "{\"kind\":\"fantomeA\",\"x\":" + c.getX() + ",\"y\":" + c.getY() + ",\"z\":" + c.getZ() + "}");
						}
						outline(p, Box.at(c, d.turn.width(def.taille[0], def.taille[2]), def.taille[1],
							d.turn.length(def.taille[0], def.taille[2])), PREVIEW);
						// Une colonne rouge là où se tiendront les pieds : le point que l'on vise.
						for (int k = 0; k < 4; k++) {
							p.level().sendParticles(p, ANCHOR, true, true, feet.getX() + 0.5, feet.getY() + 0.2 + k * 0.5, feet.getZ() + 0.5,
								1, 0, 0, 0, 0);
						}
					} catch (GameException gone) {
						d.structure = null; // supprimée du catalogue entre-temps
					}
				}
			}
		}
	}

	/** Les douze arêtes d'un pavé, en particules visibles de ce seul joueur (jamais plus de quelques centaines). */
	private static void outline(ServerPlayer p, Box b, DustParticleOptions dust) {
		double[] x = {b.x0(), b.x1() + 1};
		double[] y = {b.y0(), b.y1() + 1};
		double[] z = {b.z0(), b.z1() + 1};
		double step = Math.max(0.5, 4.0 * (b.width() + b.height() + b.length()) / 360);
		ServerLevel level = p.level();
		for (int i = 0; i < 2; i++) {
			for (int k = 0; k < 2; k++) {
				for (double t = x[0]; t <= x[1]; t += step) {
					level.sendParticles(p, dust, true, true, t, y[i], z[k], 1, 0, 0, 0, 0);
				}
				for (double t = y[0]; t <= y[1]; t += step) {
					level.sendParticles(p, dust, true, true, x[i], t, z[k], 1, 0, 0, 0, 0);
				}
				for (double t = z[0]; t <= z[1]; t += step) {
					level.sendParticles(p, dust, true, true, x[i], y[k], t, 1, 0, 0, 0, 0);
				}
			}
		}
	}

	/** La ligne au-dessus de la barre d'objets quand le constructeur tient un outil de l'éditeur ; null sinon. */
	String status(ServerPlayer p) {
		ValcombeUi.MapTool tool = ValcombeUi.mapTool(p.getMainHandItem());
		Desk d = desks.get(p.getScoreboardName());
		if (tool == ValcombeUi.MapTool.STRUCTURE) {
			if (d == null || d.structure == null) {
				return "Aucune structure en main : /vc structure liste";
			}
			try {
				// La ligne doit tenir dans la largeur de l'écran : les gestes sont rappelés par l'outil lui-même.
				StructureStore.Def def = store.def(d.structure);
				return "« " + def.nom + " » " + d.turn.width(def.taille[0], def.taille[2]) + " × " + def.taille[1] + " × "
					+ d.turn.length(def.taille[0], def.taille[2]) + (d.turn.label().isEmpty() ? "" : " · " + d.turn.label())
					+ " · clic droit : poser";
			} catch (GameException gone) {
				return null;
			}
		}
		return null;
	}

	/**
	 * Pour l'écran en jeu et l'Atelier : ce que ce constructeur a en cours. La sélection est celle de WorldEdit
	 * (largeur, hauteur, longueur), les nombres à annuler et à rétablir ceux de l'« annuler » commun.
	 */
	public Map<String, Object> state(String player) {
		Map<String, Object> out = new java.util.LinkedHashMap<>();
		Desk d = desks.get(player);
		ServerPlayer p = server == null ? null : server.getPlayerList().getPlayerByName(player);
		WorldEditGate gate = WorldEditGate.current();
		WorldEditLink.Selection sel = gate == null || p == null ? null : gate.link().selection(p);
		out.put("construction", McHost.isBuilder(player));
		var access = fr.valcombe.mc.worlds.BuildAccess.current();
		out.put("worldedit", access != null && p != null && access.canUseWorldEdit(p));
		out.put("selection", sel == null || !sel.complete() || sel.level() != p.level() ? null
			: java.util.List.of(sel.width(), sel.height(), sel.length()));
		out.put("structure", d == null ? null : d.structure);
		out.put("orientation", d == null ? "" : d.turn.label());
		out.put("annulables", gate == null || p == null ? history.undoable() : gate.undo().undoable(p));
		out.put("retablissables", gate == null || p == null ? history.redoable() : gate.undo().redoable(p));
		return out;
	}
}
