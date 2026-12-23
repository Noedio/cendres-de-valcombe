package fr.valcombe.mc;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import fr.valcombe.mc.etabli.Batisse;
import fr.valcombe.mc.etabli.Matieres;
import fr.valcombe.mc.etabli.Piece;
import fr.valcombe.mc.etabli.Plan;
import fr.valcombe.rules.GameException;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.zip.GZIPOutputStream;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueInput;

/**
 * L'Établi : retoucher un seul bâtiment, élément par élément, avec le mod. Il sert une maison d'un atelier carte (qu'on
 * garde ensuite pour elle seule, pour toutes, ou en modèle) comme une parcelle de l'atelier structures (qu'on enregistre).
 * <p>
 * Le monde fait foi : à chaque geste, le bâtiment est relu dans ses blocs ({@link Batisse}), puis renvoyé au client avec ses
 * éléments. Ce qu'on a fait à la main entre deux gestes compte donc aussi.
 */
final class Etabli {
	/** Au-delà, on retouche à la main : des centaines d'éléments ne se démêlent plus à la souris. */
	private static final int CASES_MAX = 120_000;
	private static final int PAS_MAX = 100;

	/** Où l'on travaille : la zone, son terrain nu, et là où se tiennent les pieds. parcelle : null dans un atelier carte. */
	record Zone(ServerLevel level, BlockPos min, Clip sol, BlockPos pieds, String nom, String repere, String parcelle) {
	}

	private record Etat(BlockState bloc, CompoundTag contenu) {
	}

	/** Un geste : ce qu'il y avait, ce qu'il y a. */
	private record Pas(Map<BlockPos, Etat> avant, Map<BlockPos, Etat> apres) {
	}

	private static final class Chantier {
		Zone zone;
		final Deque<Pas> faits = new ArrayDeque<>();
		final Deque<Pas> defaits = new ArrayDeque<>();
	}

	private final MapEditor editor;
	private final Map<String, Chantier> chantiers = new HashMap<>();

	/** Ceux dont la parcelle se pose encore : l'Établi s'ouvre dès qu'elle est prête. */
	private final Map<UUID, String> attend = new HashMap<>();

	Etabli(MapEditor editor) {
		this.editor = editor;
	}

	/**
	 * {@code /vc etabli ...}, envoyé par le mod :
	 * <pre>
	 * ouvrir x y z                      une maison de l'atelier carte
	 * parcelle id                       une structure du catalogue, sur sa parcelle
	 * poser PIECE x y z face quarts     en visant ce bloc sur cette face
	 * deplacer x y z x y z quarts       l'élément qui est là, porté là-bas
	 * retirer x y z
	 * matiere x y z bloc tous|un
	 * largeur|profondeur|etage plus|moins
	 * annuler | retablir
	 * </pre>
	 */
	String geste(ServerPlayer p, String text) {
		MapWorkshop.Words w = new MapWorkshop.Words(text);
		String mot = w.word();
		switch (mot) {
			case "ouvrir" -> {
				return ouvre(p, editor.retouche(p, w.pos(p)));
			}
			case "parcelle" -> {
				String id = w.word();
				atelier().approach(p, id);
				attend.put(p.getUUID(), id);
				servir(p.level().getServer());
				return attend.containsKey(p.getUUID()) ? "La parcelle se prépare : un instant…" : "";
			}
			default -> {
				// Un geste sur le bâtiment ouvert.
			}
		}
		Chantier c = chantiers.get(p.getScoreboardName());
		if (c == null || c.zone.level() != p.level()) {
			throw new GameException("Aucun bâtiment sur l'Établi.");
		}
		verifie(p, c.zone);
		String dit;
		if (mot.equals("annuler") || mot.equals("retablir")) {
			dit = rejoue(c, mot.equals("annuler"));
		} else {
			Batisse b = lit(c.zone);
			Map<BlockPos, BlockState> change;
			switch (mot) {
				case "poser" -> {
					Piece piece = piece(w.word());
					change = b.ajouter(piece, w.pos(p), face(w.word()), w.number());
					dit = "Ajouté : " + piece.nom;
				}
				case "deplacer" -> {
					change = b.deplacer(w.pos(p), w.pos(p), w.number());
					dit = "Déplacé";
				}
				case "retirer" -> {
					change = b.retirer(w.pos(p));
					dit = "Retiré";
				}
				case "matiere" -> {
					BlockPos at = w.pos(p);
					Block choix = Matieres.bloc(w.word());
					change = b.matiere(at, choix, w.word().equals("tous"));
					dit = "Changé";
				}
				case "largeur", "profondeur" -> {
					change = b.elargir(mot.equals("largeur") == ((quarts(c.zone) & 1) == 0), w.word().equals("plus"));
					dit = "";
				}
				case "etage" -> {
					boolean plus = w.word().equals("plus");
					change = b.etage(plus);
					dit = plus ? "Un étage de plus" : "Un étage de moins";
				}
				default -> throw new GameException("Geste inconnu.");
			}
			change.entrySet().removeIf(e -> c.zone.level().getBlockState(e.getKey()) == e.getValue());
			if (change.isEmpty()) {
				return "";
			}
			c.faits.push(pose(c.zone.level(), change));
			c.defaits.clear();
			if (c.faits.size() > PAS_MAX) {
				c.faits.removeLast();
			}
		}
		note(c.zone);
		envoie(p, c, false);
		return dit;
	}

	/** Ouvre l'Établi à ceux dont la parcelle vient d'être posée. */
	void servir(MinecraftServer server) {
		attend.entrySet().removeIf(e -> {
			ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
			if (p == null || !atelier().isWorkshop(p.level())) {
				return true; // parti ailleurs
			}
			try {
				if (!atelier().ready(p, e.getValue())) {
					return false;
				}
				ouvre(p, atelier().zone(p, e.getValue()));
			} catch (GameException x) {
				p.sendSystemMessage(net.minecraft.network.chat.Component.literal(x.getMessage())); // supprimée entre-temps
			}
			return true;
		});
	}

	private static Piece piece(String mot) {
		try {
			return Piece.valueOf(mot);
		} catch (IllegalArgumentException e) {
			throw new GameException("Pièce inconnue.");
		}
	}

	private static Direction face(String mot) {
		Direction d = Direction.byName(mot);
		if (d == null) {
			throw new GameException("Geste illisible.");
		}
		return d;
	}

	/** La façade d'une maison d'un village peut regarder l'est : sa largeur va alors du nord au sud. */
	private int quarts(Zone z) {
		return z.parcelle() == null ? editor.quarters(z.level(), z.pieds()) : 0;
	}

	private static StructureWorkshop atelier() {
		StructureWorkshop w = ValcombeMod.structureWorkshop();
		if (w == null) {
			throw new GameException("L'atelier structures n'est pas disponible.");
		}
		return w;
	}

	private String ouvre(ServerPlayer p, Zone zone) {
		if (zone.sol().volume() > CASES_MAX) {
			throw new GameException("Trop grand pour l'Établi : retouche-le à la main.");
		}
		Chantier c = chantiers.get(p.getScoreboardName());
		if (c == null || c.zone.level() != zone.level() || !c.zone.pieds().equals(zone.pieds())) {
			c = new Chantier();
			chantiers.put(p.getScoreboardName(), c);
		}
		c.zone = zone;
		envoie(p, c, true);
		return "";
	}

	private void verifie(ServerPlayer p, Zone z) {
		if (z.parcelle() == null) {
			editor.requireRetouche(p);
		} else {
			atelier().requireFree(p, z.parcelle());
		}
	}

	private void note(Zone z) {
		if (z.parcelle() == null) {
			ValcombeMod.mapWorkshop().noteEdit(z.level());
		} else {
			atelier().touched(z.parcelle());
		}
	}

	void forget(String name) {
		chantiers.remove(name);
	}

	static BlockState[] states(Clip c, BlockState vide) {
		BlockState[] out = new BlockState[c.cells.length];
		for (int i = 0; i < out.length; i++) {
			out[i] = c.cells[i] == Clip.EMPTY ? vide : c.palette.get(c.cells[i]);
		}
		return out;
	}

	private static Batisse lit(Zone z) {
		Clip s = z.sol();
		Clip now = Clip.capture(z.level(), z.min(), s.width, s.height, s.length);
		BlockState air = net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
		return new Batisse(z.min(), s.width, s.height, s.length, states(now, air), states(s, air), z.pieds());
	}

	// ------------------------------------------------------------------
	// Poser et annuler
	// ------------------------------------------------------------------

	private static Etat etat(ServerLevel level, BlockPos p) {
		BlockEntity be = level.getBlockEntity(p);
		return new Etat(level.getBlockState(p), be == null ? null : be.saveWithoutMetadata(level.registryAccess()));
	}

	private static void met(ServerLevel level, BlockPos p, Etat e) {
		level.setBlock(p, e.bloc(), Clip.EXACT);
		BlockEntity be = e.contenu() == null ? null : level.getBlockEntity(p);
		if (be != null) {
			be.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), e.contenu()));
			be.setChanged();
			level.sendBlockUpdated(p, e.bloc(), e.bloc(), Block.UPDATE_CLIENTS);
		}
	}

	private static Pas pose(ServerLevel level, Map<BlockPos, BlockState> change) {
		Map<BlockPos, Etat> avant = new LinkedHashMap<>();
		change.keySet().forEach(p -> avant.put(p, etat(level, p)));
		Map<BlockPos, CompoundTag> contenus = suivent(avant, change);
		change.forEach((p, s) -> met(level, p, new Etat(s, contenus.get(p))));
		// Barrières, vitres, murets et angles des toits prennent la forme que leur donnent leurs voisins.
		List<BlockPos> autour = new ArrayList<>();
		for (BlockPos p : change.keySet()) {
			autour.add(p);
			for (Direction d : Direction.values()) {
				if (!change.containsKey(p.relative(d))) {
					autour.add(p.relative(d));
				}
			}
		}
		for (BlockPos p : autour) {
			BlockState s = level.getBlockState(p);
			if (Clip.connects(s) || s.getBlock() instanceof StairBlock) {
				BlockState forme = Block.updateFromNeighbourShapes(s, level, p);
				if (forme != s && forme.is(s.getBlock())) {
					avant.computeIfAbsent(p, k -> new Etat(s, null));
					level.setBlock(p, forme, Clip.EXACT);
				}
			}
		}
		Map<BlockPos, Etat> apres = new LinkedHashMap<>();
		avant.keySet().forEach(p -> apres.put(p, etat(level, p)));
		return new Pas(avant, apres);
	}

	/** Un coffre qu'on déplace garde ce qu'il contient : ceux qui partent et ceux qui arrivent vont par paires, dans l'ordre. */
	private static Map<BlockPos, CompoundTag> suivent(Map<BlockPos, Etat> avant, Map<BlockPos, BlockState> change) {
		Map<Block, List<CompoundTag>> partent = new HashMap<>();
		Map<Block, List<BlockPos>> arrivent = new HashMap<>();
		Comparator3 ordre = new Comparator3();
		change.keySet().stream().sorted(ordre).forEach(p -> {
			Etat e = avant.get(p);
			if (e.contenu() != null) {
				partent.computeIfAbsent(e.bloc().getBlock(), k -> new ArrayList<>()).add(e.contenu());
			}
			if (change.get(p).hasBlockEntity()) {
				arrivent.computeIfAbsent(change.get(p).getBlock(), k -> new ArrayList<>()).add(p);
			}
		});
		Map<BlockPos, CompoundTag> out = new HashMap<>();
		arrivent.forEach((b, la) -> {
			List<CompoundTag> tags = partent.getOrDefault(b, List.of());
			for (int i = 0; tags.size() == la.size() && i < la.size(); i++) {
				out.put(la.get(i), tags.get(i));
			}
		});
		return out;
	}

	/** De bas en haut, puis du nord au sud, puis d'ouest en est. */
	private static final class Comparator3 implements java.util.Comparator<BlockPos> {
		@Override
		public int compare(BlockPos a, BlockPos b) {
			int c = Integer.compare(a.getY(), b.getY());
			c = c != 0 ? c : Integer.compare(a.getZ(), b.getZ());
			return c != 0 ? c : Integer.compare(a.getX(), b.getX());
		}
	}

	private static String rejoue(Chantier c, boolean annuler) {
		Pas pas = (annuler ? c.faits : c.defaits).poll();
		if (pas == null) {
			throw new GameException(annuler ? "Rien à annuler." : "Rien à rétablir.");
		}
		(annuler ? pas.avant() : pas.apres()).forEach((p, e) -> met(c.zone.level(), p, e));
		(annuler ? c.defaits : c.faits).push(pas);
		return annuler ? "Annulé" : "Rétabli";
	}

	// ------------------------------------------------------------------
	// Ce que voit le client
	// ------------------------------------------------------------------

	private void envoie(ServerPlayer p, Chantier c, boolean ouvre) {
		Zone z = c.zone;
		Batisse b = lit(z);
		JsonObject o = new JsonObject();
		o.addProperty("kind", "etabli");
		o.addProperty("ouvre", ouvre);
		o.addProperty("nom", z.nom());
		o.addProperty("repere", z.repere());
		if (z.parcelle() != null) {
			o.addProperty("parcelle", z.parcelle());
		}
		o.add("min", triple(z.min()));
		o.add("pieds", triple(z.pieds()));
		o.addProperty("w", z.sol().width);
		o.addProperty("h", z.sol().height);
		o.addProperty("l", z.sol().length);
		o.addProperty("monde", z.level().dimension().identifier().toString());
		o.addProperty("tour", quarts(z) & 3);
		o.addProperty("modifie", z.parcelle() == null ? editor.retouched(p) : Boolean.TRUE.equals(atelier().changes(z.parcelle())));
		Plan plan = b.plan();
		JsonObject q = new JsonObject();
		q.addProperty("murs", plan.murs());
		JsonArray r = new JsonArray();
		for (int v : new int[] {plan.x0(), plan.z0(), plan.x1(), plan.z1()}) {
			r.add(v);
		}
		q.add("rect", r);
		JsonArray etages = new JsonArray();
		for (int e : plan.etages()) {
			etages.add(e);
		}
		q.add("etages", etages);
		q.addProperty("toit", plan.toit());
		q.addProperty("mur", Matieres.nom(plan.mur()));
		q.addProperty("couverture", Matieres.nom(plan.couverture()));
		q.addProperty("plancher", Matieres.nom(plan.plancher()));
		o.add("plan", q);
		JsonArray genres = new JsonArray();
		JsonArray montres = new JsonArray();
		for (Batisse.Element e : b.elements()) {
			genres.add(e.genre().name());
			montres.add(Matieres.nom(b.montre(e)));
		}
		o.add("genres", genres);
		o.add("montres", montres);
		o.addProperty("cases", serre(b.rangs()));
		MapEditor.sendPreview(p, o.toString());
	}

	private static JsonArray triple(BlockPos p) {
		JsonArray a = new JsonArray();
		a.add(p.getX());
		a.add(p.getY());
		a.add(p.getZ());
		return a;
	}

	/** Le rang de l'élément de chaque case, sur deux octets, plus un (0 : aucun). */
	private static String serre(int[] rangs) {
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		try (GZIPOutputStream z = new GZIPOutputStream(out)) {
			for (int r : rangs) {
				z.write(r + 1 >> 8);
				z.write(r + 1);
			}
		} catch (IOException e) {
			throw new IllegalStateException(e);
		}
		return Base64.getEncoder().encodeToString(out.toByteArray());
	}
}
