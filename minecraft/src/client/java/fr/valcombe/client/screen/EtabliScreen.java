package fr.valcombe.client.screen;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import com.mojang.blaze3d.platform.InputConstants;

import fr.valcombe.client.Calque;
import fr.valcombe.client.ClientState;
import fr.valcombe.client.MapHand;
import fr.valcombe.client.hd.Hd;
import fr.valcombe.client.hd.HdStyle;
import fr.valcombe.client.ui.WaxButton;
import fr.valcombe.mc.etabli.Batisse.Genre;
import fr.valcombe.mc.etabli.Matieres;
import fr.valcombe.mc.etabli.Piece;
import fr.valcombe.mc.etabli.Plan;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.GZIPInputStream;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FlowerPotBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * L'Établi : la caméra tourne autour d'un seul bâtiment. En bas, ce qui s'ajoute (portes, fenêtres, toits, meubles) ; on le
 * prend, il paraît là où l'on vise, un clic le pose. Un clic sur une partie de la maison la choisit : la changer, la
 * retirer ; la glisser la déplace. « Voir dedans » soulève le toit.
 * <p>
 * Le serveur fait les gestes ({@code /vc etabli}, voir Etabli) et renvoie le bâtiment avec ses éléments. L'aperçu est fait
 * de vrais blocs, que ce joueur seul voit ({@link Calque}).
 */
public class EtabliScreen extends AirScreen {
	private static final int GOLD = 0xFFFFD27A;
	private static final int RED = 0xFFFF7A6A;
	private static final int PANEL = 104;
	private static final float PITCH = 18;
	private static final Map<Genre, String> NOMS = Map.of(Genre.PORTE, "Porte", Genre.FENETRE, "Fenêtre", Genre.TOIT, "Toit", Genre.MUR, "Mur",
		Genre.POUTRE, "Poutres", Genre.SOL, "Sol");
	private static final Map<Genre, String> TOUS = Map.of(Genre.PORTE, "Toutes les portes", Genre.FENETRE, "Toutes les fenêtres", Genre.MUR,
		"Tous les murs", Genre.OBJET, "Tous les mêmes");

	/** Un élément du bâtiment : ses cases, et le bloc qui dit ce que c'est. */
	private record Element(Genre genre, Block montre, List<BlockPos> cases) {
		AABB boite() {
			AABB b = new AABB(cases.get(0));
			for (BlockPos p : cases) {
				b = b.minmax(new AABB(p));
			}
			return b;
		}
	}

	/** Le bâtiment tel que le serveur vient de l'envoyer. */
	private static final class Ouvrage {
		final JsonObject o;
		final BlockPos min;
		final BlockPos pieds;
		final int w;
		final int h;
		final int l;
		final int tour;
		final String parcelle;
		final boolean modifie;
		final Plan plan;
		final List<Element> elements = new ArrayList<>();
		final Map<BlockPos, Element> a = new HashMap<>();

		Ouvrage(JsonObject o) {
			this.o = o;
			min = pos(o.getAsJsonArray("min"));
			pieds = pos(o.getAsJsonArray("pieds"));
			w = ClientState.num(o, "w", 0);
			h = ClientState.num(o, "h", 0);
			l = ClientState.num(o, "l", 0);
			tour = ClientState.num(o, "tour", 0);
			parcelle = ClientState.str(o, "parcelle");
			modifie = ClientState.bool(o, "modifie");
			JsonObject q = o.getAsJsonObject("plan");
			JsonArray r = q.getAsJsonArray("rect");
			int[] etages = new int[q.getAsJsonArray("etages").size()];
			for (int i = 0; i < etages.length; i++) {
				etages[i] = q.getAsJsonArray("etages").get(i).getAsInt();
			}
			plan = new Plan(ClientState.bool(q, "murs"), r.get(0).getAsInt(), r.get(1).getAsInt(), r.get(2).getAsInt(), r.get(3).getAsInt(),
				etages, ClientState.num(q, "toit", 0), Matieres.bloc(ClientState.str(q, "mur")), Matieres.bloc(ClientState.str(q, "couverture")),
				Matieres.bloc(ClientState.str(q, "plancher")));
			JsonArray genres = o.getAsJsonArray("genres");
			for (int i = 0; i < genres.size(); i++) {
				elements.add(new Element(Genre.valueOf(genres.get(i).getAsString()),
					Matieres.bloc(o.getAsJsonArray("montres").get(i).getAsString()), new ArrayList<>()));
			}
			byte[] rangs = deplie(ClientState.str(o, "cases"));
			for (int i = 0; i < rangs.length / 2; i++) {
				int n = (rangs[2 * i] & 255) << 8 | rangs[2 * i + 1] & 255;
				if (n > 0) {
					BlockPos p = min.offset(i % w, i / (w * l), i / w % l);
					elements.get(n - 1).cases().add(p);
					a.put(p, elements.get(n - 1));
				}
			}
		}

		private static BlockPos pos(JsonArray a) {
			return new BlockPos(a.get(0).getAsInt(), a.get(1).getAsInt(), a.get(2).getAsInt());
		}

		private static byte[] deplie(String s) {
			try (GZIPInputStream in = new GZIPInputStream(new ByteArrayInputStream(Base64.getDecoder().decode(s)))) {
				return in.readAllBytes();
			} catch (IOException e) {
				throw new IllegalStateException(e);
			}
		}

		boolean maison() {
			return "maison".equals(ClientState.str(o, "repere"));
		}

		AABB boite() {
			AABB b = new AABB(pieds);
			for (BlockPos p : a.keySet()) {
				b = b.minmax(new AABB(p));
			}
			return b;
		}
	}

	/** Une case du bas : une pièce à poser, ou une matière. */
	private record Tile(String nom, ItemStack icone, Piece piece, Block bloc) {
	}

	/** Ce qu'on tient : une pièce neuve, ou un élément qu'on déplace (de : la case par où on le porte). */
	private static final class Tenu {
		Piece piece;
		Element element;
		BlockPos de;
		/** Au mur : le côté vers lequel il regarde ; UP : il pose par terre ; DOWN : il pend. */
		Direction tient = Direction.UP;
		int quarts;
	}

	/** Le bâtiment qui attend que son monde soit là pour s'ouvrir. */
	private static JsonObject attente;
	private static long attenteAt;
	private static boolean near;

	private Ouvrage ouvrage;
	private Vec3 target;
	private double distance;
	private float yaw;
	private float pitch = PITCH;

	private List<Tile> tiles = List.of();
	private final List<WaxButton> bar = new ArrayList<>();
	/** L'étage dont on voit l'intérieur ; -1 : la maison entière. */
	private int dedans = -1;
	/** La case cliquée de l'élément choisi. */
	private BlockPos choisi;
	private boolean changing;
	private boolean tous;
	private boolean question;
	private boolean fini;

	private Tenu tenu;
	/** Ce qu'on vise à cet instant, et l'élément dessous. */
	private BlockHitResult vise;
	private Element survol;
	private Map<BlockPos, BlockState> apercu = Map.of();
	/** La commande que donnerait un clic, et pourquoi elle est refusée. */
	private String commande;
	private String refus;
	/** L'aperçu posé reste le temps que le serveur réponde. */
	private long tientJusqua;

	private BlockPos pressed;
	private double pressX;
	private double pressY;
	private boolean turning;
	private boolean fromStrip;
	private String said = "";
	private boolean saidError;
	private long saidAt = -10_000;

	private EtabliScreen(JsonObject o) {
		super("L'établi");
		ouvrage = new Ouvrage(o);
		cadre();
		yaw = Mth.wrapDegrees(ouvrage.tour * 90 + 32f); // la façade, vue de trois quarts
	}

	/** Le bâtiment entier dans l'image, ou l'étage dont on voit l'intérieur. */
	private void cadre() {
		AABB b = ouvrage.a.isEmpty() ? new AABB(ouvrage.pieds).inflate(5, 3, 5) : ouvrage.boite();
		double haut = b.getYsize();
		target = b.getCenter();
		if (dedans >= 0) {
			target = new Vec3(target.x, ouvrage.plan.etages()[dedans] + 1, target.z);
			haut = 4;
		}
		distance = Mth.clamp(Math.max(haut * 1.5, Math.hypot(b.getXsize(), b.getZsize())) * 0.86 + 2, 8, 70);
		target = target.add(0, -distance * 0.07, 0); // la rangée du bas prend plus de place que la barre du haut
	}

	// ------------------------------------------------------------------
	// Ouvrir, fermer
	// ------------------------------------------------------------------

	/** Met ce bâtiment de l'atelier carte sur l'Établi ; ground : on y vient les pieds sur terre. */
	public static void open(BlockPos feet, boolean ground) {
		near = ground;
		send0("ouvrir " + xyz(feet));
	}

	/** Met cette structure du catalogue sur l'Établi : on est conduit à sa parcelle. */
	public static void open(String id) {
		near = true;
		send0("parcelle " + id);
	}

	public static void received(JsonObject o) {
		if (Minecraft.getInstance().gui.screen() instanceof EtabliScreen s) {
			s.update(new Ouvrage(o));
		} else if (ClientState.bool(o, "ouvre")) {
			attente = o;
			attenteAt = Util.getMillis();
		}
	}

	public static void register() {
		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			if (attente == null) {
				return;
			}
			if (mc.level == null || Util.getMillis() - attenteAt > 15_000) {
				attente = null;
				return;
			}
			BlockPos feet = Ouvrage.pos(attente.getAsJsonArray("pieds"));
			boolean free = mc.gui.screen() == null || mc.gui.screen() instanceof AirScreen;
			if (free && mc.level.dimension().identifier().toString().equals(ClientState.str(attente, "monde")) && mc.level.isLoaded(feet)) {
				JsonObject o = attente;
				attente = null;
				mc.gui.setScreen(new EtabliScreen(o));
			}
		});
		ClientPlayConnectionEvents.DISCONNECT.register((handler, mc) -> mc.execute(() -> attente = null));
		LevelRenderEvents.END_MAIN.register(context -> {
			if (Minecraft.getInstance().gui.screen() instanceof EtabliScreen s) {
				try (var collect = Minecraft.getInstance().levelRenderer.collectPerFrameRenderThreadGizmos()) {
					s.draw();
				}
			}
		});
	}

	private void update(Ouvrage o) {
		Plan p = ouvrage.plan;
		Plan q = o.plan;
		boolean taille = p.x0() != q.x0() || p.x1() != q.x1() || p.z0() != q.z0() || p.z1() != q.z1() || p.toit() != q.toit();
		ouvrage = o;
		tientJusqua = Math.min(tientJusqua, Util.getMillis() + 150);
		dedans = o.plan.murs() ? Math.min(dedans, o.plan.etages().length - 1) : -1;
		if (choisi != null && !o.a.containsKey(choisi)) {
			choisi = null;
			changing = false;
		}
		if (taille) {
			cadre(); // plus large, plus haute : on recule d'autant
		}
		rebuildSoon();
	}

	@Override
	public void removed() {
		super.removed();
		Calque.show(Map.of());
		if (!fini && ouvrage.parcelle == null) {
			MapHand.finish("une"); // fermé sans répondre : ce qu'on a fait est gardé, pour elle seule
		}
	}

	/** Terminé : on demande pour quelles maisons, s'il y a lieu ; une parcelle s'enregistre. */
	private void done() {
		if (ouvrage.parcelle != null) {
			if (ouvrage.modifie) {
				send("vc structures enregistrer " + ouvrage.parcelle);
			}
			minecraft.gui.setScreen(null);
		} else if (ouvrage.modifie) {
			question = true;
			choisi = null;
			changing = false;
			lache();
			rebuildSoon();
		} else {
			leave("une");
		}
	}

	private void leave(String choice) {
		fini = true;
		MapHand.finish(choice);
		minecraft.gui.setScreen(near ? null : new SkyScreen());
	}

	@Override
	public void onClose() {
		if (question) {
			leave("une");
		} else if (ouvrage.parcelle != null) {
			minecraft.gui.setScreen(null); // les changements restent sur la parcelle, à enregistrer
		} else {
			done();
		}
	}

	private static void send0(String geste) {
		ClientState.send("vc etabli " + geste);
	}

	private static String xyz(BlockPos p) {
		return p.getX() + " " + p.getY() + " " + p.getZ();
	}

	/** La réponse du serveur au dernier geste. */
	public void say(String text, boolean error) {
		said = text;
		saidError = error;
		saidAt = Util.getMillis();
		if (error) {
			tientJusqua = 0;
		}
	}

	/** Fait ce geste ; ce que l'aperçu montre reste jusqu'à la réponse. */
	private void geste(String g) {
		send0(g);
		tientJusqua = Util.getMillis() + 1500;
	}

	// ------------------------------------------------------------------
	// La caméra
	// ------------------------------------------------------------------

	@Override
	public Vec3 cameraAt() {
		return target.subtract(Vec3.directionFromRotation(pitch, yaw).scale(distance));
	}

	@Override
	public float cameraYaw() {
		return yaw;
	}

	@Override
	public float cameraPitch() {
		return pitch;
	}

	// ------------------------------------------------------------------
	// Les boutons
	// ------------------------------------------------------------------

	@Override
	int tileCount() {
		return tiles.size();
	}

	private Element element() {
		return choisi == null ? null : ouvrage.a.get(choisi);
	}

	private String nom(Element e) {
		return e.genre() == Genre.OBJET ? e.montre().getName().getString() : NOMS.get(e.genre());
	}

	@Override
	protected void build() {
		bar.clear();
		if (question) {
			boolean m = ouvrage.maison();
			act(m ? "Cette maison" : "Celui-ci", 90, () -> leave("une"));
			act(m ? "Toutes les maisons" : "Tous les mêmes", 112, () -> leave("toutes"));
			if (ClientState.bool(MapWorkshopScreen.data(), "operateur")) {
				act("Nouveau modèle", 100, () -> leave("modele"));
			}
			tiles = List.of();
			return;
		}
		int y = 4;
		int fin = ouvrage.parcelle == null ? 58 : 72;
		button(width - 4 - fin, y, fin, ouvrage.parcelle != null && ouvrage.modifie ? "Enregistrer" : "Terminé", this::done);
		if (ouvrage.parcelle == null) {
			button(width - 116, y, 52, "À pied", () -> {
				fini = true;
				MapHand.enter(ClientState.str(ouvrage.o, "nom"), ouvrage.pieds, near);
				minecraft.gui.setScreen(null);
			}).tooltip("Descendre devant elle, pour la retoucher bloc par bloc.");
		}
		button(width - (ouvrage.parcelle == null ? 170 : 130), y, 52, "Annuler", () -> geste("annuler"));
		if (ouvrage.plan.murs()) {
			int n = ouvrage.plan.etages().length;
			button(PANEL + 4, y, 92, dedans < 0 ? "Voir dedans" : dedans > 0 ? "Étage du dessous" : "Voir dehors", () -> {
				dedans = dedans < 0 ? n - 1 : dedans - 1;
				pitch = dedans >= 0 ? Math.max(pitch, 58) : PITCH;
				cadre();
				choisi = null;
				changing = false;
				scroll = 0;
				rebuildSoon();
			});
			taille(0, "largeur");
			taille(1, "profondeur");
			taille(2, "etage");
		}
		Element e = element();
		if (e != null) {
			if (!Matieres.choix(Calque.real(choisi).getBlock()).isEmpty()) {
				act("Changer", 52, () -> {
					changing = !changing;
					tous = e.genre() == Genre.MUR;
					scroll = 0;
					rebuildSoon();
				});
			}
			if (e.genre() == Genre.OBJET) {
				act("Tourner", 52, () -> geste("deplacer " + xyz(choisi) + " " + xyz(choisi) + " 1"));
			}
			if (e.genre() != Genre.SOL) {
				act("Retirer", 52, this::retire);
			}
			if (changing && TOUS.containsKey(e.genre())) {
				toggle(width - 154, height - STRIP - 22, 150, TOUS.get(e.genre()), tous, () -> {
					tous = !tous;
					rebuildSoon();
				});
			}
		}
		buildTiles();
	}

	/** Ce qu'on tient a-t-il un sens, que la molette change ? */
	private boolean tourne() {
		return tenu.element != null ? tenu.element.genre() == Genre.OBJET && !tenu.tient.getAxis().isHorizontal()
			: tenu.piece.dedans && tenu.piece != Piece.TABLE && tenu.piece != Piece.TAPIS && tenu.piece != Piece.LAMPE && tenu.piece != Piece.PLANTE
				&& tenu.piece != Piece.TONNEAU && tenu.piece != Piece.ETABLI && tenu.piece != Piece.BIBLIOTHEQUE;
	}

	private void taille(int row, String mot) {
		int y = BAR + 6 + row * 20;
		button(PANEL - 46, y, 18, "−", () -> geste(mot + " moins")).key(mot + "-");
		button(PANEL - 26 + 8, y, 18, "+", () -> geste(mot + " plus")).key(mot + "+");
	}

	private void act(String label, int w, Runnable action) {
		bar.add(button(0, 0, w, label, action).key("choisi:" + label));
	}

	private void retire() {
		geste("retirer " + xyz(choisi));
		choisi = null;
		changing = false;
		rebuildSoon();
	}

	private void buildTiles() {
		List<Tile> out = new ArrayList<>();
		if (changing && choisi != null) {
			for (Block b : Matieres.choix(Calque.real(choisi).getBlock())) {
				Block montre = b instanceof FlowerPotBlock pot && pot.getPotted() != Blocks.AIR ? pot.getPotted() : b;
				out.add(new Tile(montre.getName().getString(), new ItemStack(montre), null, b));
			}
		} else {
			boolean murs = ouvrage.plan.murs();
			for (Piece p : Piece.values()) {
				boolean ici = p == Piece.MAISON ? ouvrage.a.isEmpty() : murs ? p.dedans == dedans >= 0 : !p.estToit();
				// Une porte et une fenêtre se posent aussi de l'intérieur, un tonneau aussi dehors.
				ici |= dedans >= 0 && (p == Piece.PORTE || p == Piece.FENETRE) || murs && dedans < 0 && (p == Piece.TONNEAU || p == Piece.PLANTE);
				ici &= murs || p != Piece.PORTE && p != Piece.PORTE_DOUBLE && p != Piece.FENETRE && p != Piece.GRANDE_FENETRE && p != Piece.BALCON
					&& p != Piece.MUR && p != Piece.CHEMINEE;
				if (ici) {
					Tile t = new Tile(p.nom, new ItemStack(Matieres.bloc(p.image)), p, null);
					if (p == Piece.MAISON) {
						out.add(0, t);
					} else {
						out.add(t);
					}
				}
			}
		}
		tiles = out;
		scrollBy(0);
	}

	/** Le milieu de cette case de la rangée du bas ; null si elle n'y est pas. Pour les tests en jeu. */
	public double[] tile(String nom) {
		for (int i = 0; i < tiles.size(); i++) {
			if (tiles.get(i).nom().equals(nom)) {
				return showTile(i);
			}
		}
		return null;
	}

	private void placeBar() {
		int w = -2;
		for (WaxButton b : bar) {
			w += b.getWidth() + 2;
		}
		int x = (width - w) / 2;
		int y = height / 2;
		Element e = element();
		if (!question && e != null) {
			AABB b = e.boite();
			double[] at = onScreen(new Vec3(b.getCenter().x, b.maxY, b.getCenter().z));
			x = Mth.clamp((int) at[0] - w / 2, PANEL + 6, Math.max(PANEL + 6, width - w - 4));
			y = Mth.clamp((int) at[1] - 26, BAR + 4, height - STRIP - 44);
		}
		for (WaxButton b : bar) {
			b.visible = question || tenu == null;
			b.setX(x);
			b.setY(y);
			x += b.getWidth() + 2;
		}
	}

	// ------------------------------------------------------------------
	// Ce qu'on vise
	// ------------------------------------------------------------------

	/** Le monde tel que la souris le touche : sans l'aperçu ni le toit soulevé, ni l'objet qu'on porte. */
	private final class Vrai implements BlockGetter {
		@Override
		public BlockEntity getBlockEntity(BlockPos p) {
			return null;
		}

		@Override
		public BlockState getBlockState(BlockPos p) {
			Element e = ouvrage.a.get(p);
			if (cache(p) || e != null && tenu != null && tenu.element == e && e.genre() == Genre.OBJET) {
				return Blocks.AIR.defaultBlockState();
			}
			// Une vitre, une porte sont minces : on les attrape par toute leur ouverture.
			return e != null && (e.genre() == Genre.PORTE || e.genre() == Genre.FENETRE) ? Blocks.GLASS.defaultBlockState() : Calque.real(p);
		}

		@Override
		public FluidState getFluidState(BlockPos p) {
			return getBlockState(p).getFluidState();
		}

		@Override
		public int getHeight() {
			return minecraft.level.getHeight();
		}

		@Override
		public int getMinY() {
			return minecraft.level.getMinY();
		}
	}

	private final Vrai vrai = new Vrai();

	/** Cette case est-elle soulevée avec le toit pour voir dedans ? */
	private boolean cache(BlockPos p) {
		return dedans >= 0 && p.getY() >= plafond() && ouvrage.a.containsKey(p);
	}

	private int plafond() {
		return ouvrage.plan.plafond(ouvrage.plan.etages()[dedans]);
	}

	/** À chaque image : ce qui est sous la souris, et ce que donnerait un clic. */
	private void look() {
		if (Util.getMillis() < tientJusqua) {
			return; // le serveur n'a pas encore répondu : l'aperçu ne bouge pas
		}
		vise = null;
		survol = null;
		commande = null;
		refus = null;
		apercu = Map.of();
		if (question) {
			return;
		}
		int i = tileAt(mouseX(), mouseY());
		if (tenu == null && i >= 0) {
			Tile t = tiles.get(i);
			if (t.bloc() != null) {
				matiere(t.bloc());
			} else if (t.piece().estToit() || t.piece() == Piece.MAISON) {
				essaie(t.piece(), new BlockHitResult(Vec3.atCenterOf(ouvrage.pieds), Direction.UP, ouvrage.pieds.below(), false), 0);
			}
			return;
		}
		Vec3 d = underMouse();
		if (d == null) {
			return;
		}
		Vec3 eye = cameraAt();
		BlockHitResult hit = vrai.clip(new ClipContext(eye, eye.add(d.scale(160)), ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE,
			minecraft.player));
		if (hit.getType() != HitResult.Type.BLOCK) {
			return;
		}
		vise = hit;
		survol = ouvrage.a.get(hit.getBlockPos());
		if (tenu != null && tenu.piece != null) {
			essaie(tenu.piece, hit, tenu.quarts);
		} else if (tenu != null) {
			porte(hit);
		}
	}

	/** L'aperçu de cette pièce posée là. */
	private void essaie(Piece p, BlockHitResult hit, int tours) {
		int quarts = devant(p, hit) + tours & 3;
		Piece.Pose pose = p.pose(ouvrage.plan, hit.getBlockPos(), hit.getDirection(), quarts, Calque::real);
		if (!pose.bonne()) {
			refus = pose.refus();
			return;
		}
		if (pose.blocs().keySet().stream().anyMatch(this::dehors)) {
			refus = "Trop loin ou trop haut";
			return;
		}
		Map<BlockPos, BlockState> out = new HashMap<>();
		if (p.estToit()) {
			ouvrage.elements.stream().filter(e -> e.genre() == Genre.TOIT)
				.forEach(e -> e.cases().forEach(c -> out.put(c, Blocks.AIR.defaultBlockState())));
		}
		out.putAll(pose.blocs());
		apercu = out;
		commande = "poser " + p.name() + " " + xyz(hit.getBlockPos()) + " " + hit.getDirection().getSerializedName() + " " + quarts;
	}

	private boolean dehors(BlockPos p) {
		BlockPos m = ouvrage.min;
		return p.getX() < m.getX() || p.getY() < m.getY() || p.getZ() < m.getZ() || p.getX() >= m.getX() + ouvrage.w
			|| p.getY() >= m.getY() + ouvrage.h || p.getZ() >= m.getZ() + ouvrage.l;
	}

	/** Un meuble tourne le dos au mur qu'on vise, sinon il nous regarde ; un lit et une chaise ont leur dossier de ce côté. */
	private int devant(Piece p, BlockHitResult hit) {
		if (p == Piece.MUR) {
			return 0;
		}
		Direction d = hit.getDirection().getAxis().isHorizontal() ? hit.getDirection() : Direction.fromYRot(yaw).getOpposite();
		return (p == Piece.LIT || p == Piece.CHAISE ? d.getOpposite() : d).get2DDataValue();
	}

	/** L'aperçu de l'élément qu'on déplace. */
	private void porte(BlockHitResult hit) {
		Element e = tenu.element;
		Plan p = ouvrage.plan;
		BlockPos b = hit.getBlockPos();
		BlockPos a;
		int quarts = tenu.quarts;
		boolean ouverture = e.genre() != Genre.OBJET;
		if (ouverture) {
			Direction la = p.dehors(b.getX(), b.getZ());
			if (la == null || b.getY() >= p.toit() || b.getY() < p.etages()[0]) {
				refus = "Vise un mur";
				return;
			}
			a = new BlockPos(b.getX(), p.pieds(b.getY()) + tenu.de.getY() - p.pieds(tenu.de.getY()), b.getZ());
			quarts = la.get2DDataValue() - p.dehors(tenu.de.getX(), tenu.de.getZ()).get2DDataValue();
		} else {
			Direction f = hit.getDirection();
			a = Piece.libre(vrai.getBlockState(b)) ? b : b.relative(f);
			if (tenu.tient.getAxis().isHorizontal()) {
				if (!f.getAxis().isHorizontal()) {
					refus = "Vise un mur";
					return;
				}
				quarts = f.get2DDataValue() - tenu.tient.get2DDataValue();
			} else if (tenu.tient == Direction.DOWN && f != Direction.DOWN) {
				refus = "Vise le plafond";
				return;
			} else if (tenu.tient == Direction.UP) {
				for (int i = 0; i < 24 && Piece.libre(vrai.getBlockState(a.below())); i++) {
					a = a.below();
				}
			}
		}
		Rotation r = Rotation.values()[quarts & 3];
		Map<BlockPos, BlockState> pose = new LinkedHashMap<>();
		for (BlockPos c : e.cases()) {
			pose.put(a.offset(c.subtract(tenu.de).rotate(r)), Calque.real(c).rotate(r));
		}
		for (BlockPos c : pose.keySet()) {
			Element la = ouvrage.a.get(c);
			boolean ok = ouverture ? p.dehors(c.getX(), c.getZ()) != null && (la == e || la != null && la.genre() == Genre.MUR)
				: Piece.libre(vrai.getBlockState(c));
			if (!ok || dehors(c)) {
				refus = "Pas la place ici";
				return;
			}
		}
		Map<BlockPos, BlockState> out = new HashMap<>();
		e.cases().forEach(c -> out.put(c, ouverture && p.surMur(c.getX(), c.getZ()) ? p.mur().defaultBlockState() : Blocks.AIR.defaultBlockState()));
		out.putAll(pose);
		apercu = out;
		commande = a.equals(tenu.de) && (quarts & 3) == 0 ? "" : "deplacer " + xyz(tenu.de) + " " + xyz(a) + " " + (quarts & 3);
	}

	/** L'aperçu de l'élément choisi dans cette matière. */
	private void matiere(Block b) {
		Element e = element();
		if (e == null) {
			return;
		}
		Block avant = Calque.real(choisi).getBlock();
		Map<BlockPos, BlockState> out = new HashMap<>();
		boolean t = tous && TOUS.containsKey(e.genre());
		for (Element o : ouvrage.elements) {
			if (o == e || t && o.genre() == e.genre()) {
				for (BlockPos p : o.cases()) {
					if (!cache(p) && Matieres.ensemble(Calque.real(p).getBlock(), avant)) {
						out.put(p, Matieres.change(Calque.real(p), b));
					}
				}
			}
		}
		apercu = out;
		commande = "matiere " + xyz(choisi) + " " + Matieres.nom(b) + (t ? " tous" : " un");
	}

	/** Montre l'aperçu, et l'intérieur si on l'a demandé. */
	private void peint() {
		Map<BlockPos, BlockState> out = new HashMap<>();
		if (dedans >= 0) {
			ouvrage.a.keySet().stream().filter(this::cache).forEach(p -> out.put(p, Blocks.AIR.defaultBlockState()));
		}
		apercu.forEach((p, s) -> {
			if (dedans < 0 || p.getY() < plafond()) {
				out.put(p, s);
			}
		});
		Calque.show(out);
	}

	// ------------------------------------------------------------------
	// La souris et le clavier
	// ------------------------------------------------------------------

	private void prend(BlockPos at) {
		Element e = ouvrage.a.get(at);
		if (e == null || e.genre() != Genre.PORTE && e.genre() != Genre.FENETRE && e.genre() != Genre.OBJET) {
			return;
		}
		tenu = new Tenu();
		tenu.element = e;
		tenu.de = e.cases().get(0); // rangées de bas en haut
		if (e.genre() == Genre.OBJET && Piece.libre(Calque.real(tenu.de.below()))) {
			tenu.tient = Direction.DOWN;
			for (BlockPos c : e.cases()) {
				for (Direction d : Direction.Plane.HORIZONTAL) {
					Element mur = ouvrage.a.get(c.relative(d));
					if (mur != null && mur.genre() != Genre.OBJET && tenu.tient == Direction.DOWN) {
						tenu.tient = d.getOpposite();
						tenu.de = new BlockPos(c.getX(), tenu.de.getY(), c.getZ());
					}
				}
			}
		}
		choisi = null;
		changing = false;
	}

	private void lache() {
		tenu = null;
		commande = null;
		refus = null;
		apercu = Map.of();
	}

	/** Pose ce qu'on tient, ou fait ce que montre l'aperçu. */
	private void pose() {
		look();
		boolean fait = commande != null && !commande.isEmpty();
		if (fait) {
			geste(commande);
		} else if (refus != null) {
			say(refus, true);
		}
		tenu = null;
		rebuildSoon();
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent e, boolean twice) {
		if (super.mouseClicked(e, twice)) {
			return true;
		}
		pressX = e.x();
		pressY = e.y();
		pressed = null;
		fromStrip = false;
		turning = e.button() == InputConstants.MOUSE_BUTTON_RIGHT;
		if (turning || question || e.button() != InputConstants.MOUSE_BUTTON_LEFT) {
			return true;
		}
		tientJusqua = 0;
		look();
		int i = tileAt(e.x(), e.y());
		if (i >= 0) {
			Tile t = tiles.get(i);
			if (t.bloc() != null || t.piece().estToit() || t.piece() == Piece.MAISON) {
				tenu = null;
				pose();
			} else {
				tenu = new Tenu();
				tenu.piece = t.piece();
				choisi = null;
				fromStrip = true;
				rebuildSoon();
			}
			return true;
		}
		if (!overWorld(e.x(), e.y())) {
			return true;
		}
		if (tenu != null) {
			pose();
			return true;
		}
		BlockPos la = survol == null ? null : vise.getBlockPos();
		if (la == null) {
			turning = true; // à côté du bâtiment : on tourne autour
		}
		pressed = la;
		choisi = la;
		changing = false;
		rebuildSoon();
		return true;
	}

	/** À chaque image, bouton tenu : la vue tourne, ou l'élément se détache et suit la souris. */
	private void follow() {
		double x = mouseX();
		double y = mouseY();
		if (pressed != null && tenu == null && Math.hypot(x - pressX, y - pressY) > 3) {
			prend(pressed);
			if (tenu == null) {
				turning = true; // un mur, un toit : cela ne se glisse pas
			}
			pressed = null;
			fromStrip = tenu != null;
			rebuildSoon();
		}
		if (turning) {
			yaw = Mth.wrapDegrees(yaw + (float) (x - pressX) * 0.7f);
			pitch = Mth.clamp(pitch + (float) (y - pressY) * 0.5f, 2, 88);
			pressX = x;
			pressY = y;
		}
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent e) {
		boolean out = super.mouseReleased(e);
		turning = false;
		pressed = null;
		// Glissé jusqu'au bâtiment : posé en relâchant. Un simple clic sur une case la garde en main jusqu'au clic suivant.
		if (tenu != null && fromStrip && (tenu.piece == null || overWorld(e.x(), e.y()))) {
			pose();
		}
		fromStrip = false;
		return out;
	}

	@Override
	public boolean mouseScrolled(double x, double y, double sx, double sy) {
		if (super.mouseScrolled(x, y, sx, sy)) {
			return true;
		}
		if (y >= height - strip()) {
			scrollBy(-(sy + sx) * TILE);
		} else if (tenu != null) {
			tenu.quarts = Math.floorMod(tenu.quarts + (sy > 0 ? 1 : -1), 4);
		} else {
			distance = Mth.clamp(distance * Math.pow(0.88, sy), 5, 80);
		}
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent e) {
		if (e.key() == InputConstants.KEY_ESCAPE && (tenu != null || changing)) {
			lache();
			changing = false;
			rebuildSoon();
			return true;
		}
		int letter = e.hasControlDownWithQuirk() ? e.shortcutKey() : 0;
		if (!question && (e.key() == InputConstants.KEY_BACKSPACE || letter == 'z' || letter == 'y')) {
			geste(letter == 'y' || e.hasShiftDown() || minecraft.hasShiftDown() ? "retablir" : "annuler");
			return true;
		}
		Element c = element();
		if (e.key() == InputConstants.KEY_DELETE && c != null && c.genre() != Genre.SOL) {
			retire();
			return true;
		}
		return super.keyPressed(e);
	}

	// ------------------------------------------------------------------
	// Pour les tests en jeu
	// ------------------------------------------------------------------

	/** Ce que montre l'établi en ce moment : ce qu'on vise, ce qu'on tient, le dernier message. */
	public String etat() {
		return "vise " + (survol == null ? "rien" : nom(survol)) + ", tient " + (tenu == null ? "rien" : tenu.piece != null ? tenu.piece.nom
			: nom(tenu.element)) + ", ferait « " + commande + " », refus « " + refus + " », dit « " + said + " »";
	}

	public Plan plan() {
		return ouvrage.plan;
	}

	// ------------------------------------------------------------------
	// Dessin
	// ------------------------------------------------------------------

	private void draw() {
		Element c = element();
		if (c != null) {
			habille(c, 0x38FFD27A);
			Gizmos.cuboid(c.boite().inflate(0.04), GizmoStyle.stroke(GOLD, 3f)).setAlwaysOnTop();
		}
		if (survol != null && survol != c && tenu == null && Util.getMillis() >= tientJusqua) {
			habille(survol, 0x20FFFFFF);
		}
		if (tenu != null && !apercu.isEmpty()) {
			AABB b = null;
			for (Map.Entry<BlockPos, BlockState> s : apercu.entrySet()) {
				if (tenu.element == null || !tenu.element.cases().contains(s.getKey())) {
					AABB un = new AABB(s.getKey());
					b = b == null ? un : b.minmax(un);
				}
			}
			if (b != null) {
				Gizmos.cuboid(b.inflate(0.02), GizmoStyle.stroke(GOLD, 2.5f));
			}
		} else if (tenu != null && refus != null && vise != null) {
			Gizmos.cuboid(new AABB(vise.getBlockPos()).inflate(0.02), GizmoStyle.strokeAndFill(RED, 2.5f, 0x40FF7A6A));
		}
	}

	/** Teinte les faces visibles de cet élément. */
	private void habille(Element e, int argb) {
		GizmoStyle st = GizmoStyle.fill(argb);
		for (BlockPos p : e.cases()) {
			if (cache(p)) {
				continue;
			}
			AABB forme = Calque.real(p).getShape(vrai, p).isEmpty() ? new AABB(0, 0, 0, 1, 1, 1) : Calque.real(p).getShape(vrai, p).bounds();
			for (Direction d : Direction.values()) {
				if (ouvrage.a.get(p.relative(d)) != e) {
					face(forme.move(p).inflate(0.012), d, st);
				}
			}
		}
	}

	private static void face(AABB b, Direction d, GizmoStyle st) {
		switch (d) {
			case UP, DOWN -> {
				double y = d == Direction.UP ? b.maxY : b.minY;
				Gizmos.rect(new Vec3(b.minX, y, b.minZ), new Vec3(b.maxX, y, b.minZ), new Vec3(b.maxX, y, b.maxZ), new Vec3(b.minX, y, b.maxZ), st);
			}
			case NORTH, SOUTH -> {
				double z = d == Direction.SOUTH ? b.maxZ : b.minZ;
				Gizmos.rect(new Vec3(b.minX, b.minY, z), new Vec3(b.maxX, b.minY, z), new Vec3(b.maxX, b.maxY, z), new Vec3(b.minX, b.maxY, z), st);
			}
			default -> {
				double x = d == Direction.EAST ? b.maxX : b.minX;
				Gizmos.rect(new Vec3(x, b.minY, b.minZ), new Vec3(x, b.minY, b.maxZ), new Vec3(x, b.maxY, b.maxZ), new Vec3(x, b.maxY, b.minZ), st);
			}
		}
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		follow();
		look();
		peint();
		placeBar();
		try (Hd hd = Hd.begin(g)) {
			HdStyle st = HdStyle.FORT;
			band(hd, 0, hd.px(BAR), true);
			int ty = hd.px(4) + (hd.px(18) - hd.lineHeight(st)) / 2;
			hd.text(st, hd.ellipsize(st, ClientState.str(ouvrage.o, "nom"), hd.px(PANEL - 8)), hd.px(8), ty, Hd.GOLD);
			if (question) {
				message(hd, "Garder ces changements pour :", Hd.LIGHT, hd.px(height / 2) - hd.u(20));
				return;
			}
			band(hd, hd.px(height - STRIP), hd.px(height), false);
			Plan p = ouvrage.plan;
			if (p.murs()) {
				hd.fill(0, hd.px(BAR + 2), hd.px(PANEL + 4), hd.px(BAR + 6 + 62), 0xC01E1216);
				boolean travers = (ouvrage.tour & 1) == 1;
				int[] n = {(travers ? p.z1() - p.z0() : p.x1() - p.x0()) + 1, (travers ? p.x1() - p.x0() : p.z1() - p.z0()) + 1, p.etages().length};
				String[] noms = {"Largeur", "Profond.", "Étages"};
				for (int i = 0; i < 3; i++) {
					int y = hd.px(BAR + 6 + i * 20) + (hd.px(18) - hd.lineHeight(st)) / 2;
					hd.text(st, noms[i], hd.px(6), y, Hd.LIGHT);
					hd.textCentered(st, String.valueOf(n[i]), hd.px(PANEL - 23), y, Hd.GOLD);
				}
			}
			int over = tileAt(mouseX, mouseY);
			eachTile(i -> {
				Tile t = tiles.get(i);
				tile(hd, i, t.nom(), over == i, changing && choisi != null && Calque.real(choisi).is(t.bloc()),
					(x, y, side) -> item(hd, t.icone(), x, y, side));
			});
			int y = hd.px(height - STRIP) - hd.u(18);
			Element c = element();
			if (tenu != null && refus != null) {
				message(hd, refus, RED, y);
			} else if (!said.isEmpty() && Util.getMillis() - saidAt < 2600) {
				message(hd, said, saidError ? RED : Hd.LIGHT, y);
			} else if (tenu != null) {
				message(hd, tourne() ? "Molette : tourner" : tenu.piece != null ? tenu.piece.nom : nom(tenu.element), Hd.LIGHT, y);
			} else if (over >= 0) {
				message(hd, tiles.get(over).nom(), Hd.LIGHT, y);
			} else if (survol != null || c != null) {
				message(hd, nom(survol != null ? survol : c), Hd.LIGHT, y);
			}
		}
	}
}
