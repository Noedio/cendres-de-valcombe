package fr.valcombe.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import fr.valcombe.client.hd.Hd;
import fr.valcombe.client.hd.HdStyle;
import fr.valcombe.client.screen.SkyScreen;
import fr.valcombe.mc.SeatCircle;
import fr.valcombe.mc.Turn;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Ce que l'on tient et ce que l'on vise dans la vue du ciel de l'atelier carte ({@link SkyScreen}) : trônes, maisons,
 * salle, centre, structures. L'objet sous la souris s'éclaire ; tenu, il la suit à chaque image, ses blocs avec lui.
 * <p>
 * Tout se passe ici, sauf le geste lui-même : une commande {@code /vc main ...} (voir MapWorkshop.hand), que le serveur
 * vérifie. Les objets viennent de la vue du joueur ({@code atelierCarte} : repères, bâtiments).
 */
public final class MapHand {
	/** Portée du regard, en blocs. */
	private static final double REACH = 400;
	/** La même, les pieds sur terre. */
	private static final double NEAR = 48;
	private static final int GOLD = 0xFFFFD27A;
	private static final int RED = 0xFFFF7A6A;
	/** Au-delà, l'aperçu d'un bâtiment ne montre que son cadre : des milliers de cubes ralentiraient l'image. */
	private static final int MAX_CUBES = 1600;

	/** Ce que la main sait tenir ; le mot est celui de la commande. */
	public enum Kind {
		TRONE("trone"), MAISON("maison"), SALLE("salle"), CENTRE("centre"), BATIMENT("batiment"),
		STRUCTURE("structure");

		final String word;

		Kind(String word) {
			this.word = word;
		}

		static Kind of(String word) {
			for (Kind k : values()) {
				if (k.word.equals(word)) {
					return k;
				}
			}
			return null;
		}
	}

	/** Un objet de la carte sous le regard : là où il se tient, la boîte qu'on éclaire, et son angle (un trône). */
	public record Target(Kind kind, String name, BlockPos feet, AABB box, int yaw) {
	}

	/** Ce qu'on tient : un objet repris (from), ou un neuf de la palette (from est null). */
	private static final class Held {
		final Kind kind;
		final String name;
		/** Structure du catalogue, ou null. */
		final String id;
		final Target from;
		/** Quarts de tour d'un bâtiment. */
		int quarters;
		/** Angle choisi d'un trône, ou null : il regarde le centre de la place. */
		Integer yaw;
		Shape shape;

		Held(Kind kind, String name, String id, Target from) {
			this.kind = kind;
			this.name = name;
			this.id = id;
			this.from = from;
		}
	}

	/** Les blocs d'un bâtiment tenu, tournés comme lui, relatifs à son ancre ; préparés à la réception et à chaque quart. */
	private static final class Shape {
		private final Maquette model;
		private final int ax;
		private final int ay;
		private final int az;
		private int quarters = -1;
		private AABB frame;
		private AABB[] boxes = new AABB[0];
		private GizmoStyle[] styles = new GizmoStyle[0];

		Shape(Maquette model, int ax, int ay, int az) {
			this.model = model;
			this.ax = ax;
			this.ay = ay;
			this.az = az;
		}

		void draw(BlockPos feet, int q) {
			if (q != quarters) {
				turn(q);
			}
			for (int i = 0; i < boxes.length; i++) {
				Gizmos.cuboid(boxes[i].move(feet), styles[i]);
			}
			Gizmos.cuboid(frame.move(feet), GizmoStyle.stroke(GOLD, 2f));
		}

		private void turn(int q) {
			quarters = q;
			Turn t = new Turn(q, false);
			int w = model.width;
			int l = model.length;
			int ox = t.x(ax, az, w, l);
			int oz = t.z(ax, az, w, l);
			frame = new AABB(-ox, -ay, -oz, t.width(w, l) - ox, model.height - ay, t.length(w, l) - oz);
			int n = model.cells.size() > MAX_CUBES ? 0 : model.cells.size();
			boxes = new AABB[n];
			styles = new GizmoStyle[n];
			for (int i = 0; i < n; i++) {
				Maquette.Cell c = model.cells.get(i);
				double x = t.x(c.x(), c.z(), w, l) - ox;
				double y = c.y() - ay;
				double z = t.z(c.x(), c.z(), w, l) - oz;
				boxes[i] = new AABB(x + 0.04, y + 0.04, z + 0.04, x + 0.96, y + 0.96, z + 0.96);
				styles[i] = GizmoStyle.fill(0xA0000000 | shade(c));
			}
		}
	}

	/** La couleur d'un bloc, un rien plus claire ou plus sombre d'une case à l'autre : un toit uni garde ses marches. */
	private static int shade(Maquette.Cell c) {
		double k = 0.76 + 0.16 * (c.y() & 1) + 0.08 * (c.x() + c.z() & 1);
		int rgb = c.color();
		return (int) ((rgb >> 16 & 255) * k) << 16 | (int) ((rgb >> 8 & 255) * k) << 8 | (int) ((rgb & 255) * k);
	}

	private static Held held;
	private static Target hover;
	/** L'objet choisi d'un clic : ses boutons sont à côté de lui. */
	private static Target selected;
	/** Là où tomberait ce qu'on tient, ou null (rien sous le regard). */
	private static BlockPos aim;
	private static String said = "";
	private static boolean saidError;
	private static long saidAt = -10_000;
	/** Dernière commande envoyée d'ici : sa réponse s'affiche au-dessus de la barre d'objets, pas dans le chat. */
	private static long sentAt = -10_000;

	private MapHand() {
	}

	/** Le bâtiment qu'on est allé retoucher bloc par bloc, et ce qui se trouvait là en arrivant. */
	private record Edit(Target what, BlockPos a, BlockPos b, List<BlockState> before, boolean near) {
	}

	private static Edit edit;
	/** L'atelier dont la vue du ciel s'est déjà ouverte d'elle-même. */
	private static String welcomed;

	static void register() {
		LevelRenderEvents.END_MAIN.register(context -> {
			boolean walking = Minecraft.getInstance().gui.screen() == null && edit == null && holding();
			if (!inWorkshop() || !walking && !SkyScreen.isOpen()) {
				hover = null;
				return;
			}
			try (var collect = Minecraft.getInstance().levelRenderer.collectPerFrameRenderThreadGizmos()) {
				look();
				draw();
			}
		});
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			JsonObject a = workshop();
			if (a == null || !a.has("monde")) {
				welcomed = null;
				edit = null;
				return;
			}
			String world = ClientState.str(a, "monde");
			if (client.player != null && client.gui.screen() == null && inWorkshop() && !world.equals(welcomed)) {
				welcomed = world;
				client.gui.setScreen(new SkyScreen());
			}
		});
	}

	// ------------------------------------------------------------------
	// L'atelier, tel que le serveur l'envoie
	// ------------------------------------------------------------------

	private static JsonObject workshop() {
		return ClientState.obj(ClientState.view(), "atelierCarte");
	}

	/** Le joueur est dans un atelier carte prêt à être retouché. */
	public static boolean inWorkshop() {
		JsonObject a = workshop();
		return a != null && a.has("reperes") && !ClientState.bool(a, "pose");
	}

	/** Le joueur a l'outil « Carte : main » en main, dans un atelier. */
	private static boolean holding() {
		LocalPlayer p = Minecraft.getInstance().player;
		if (p == null || !inWorkshop()) {
			return false;
		}
		var name = p.getMainHandItem().get(DataComponents.CUSTOM_NAME);
		return name != null && name.getString().equals("Carte : main");
	}

	private static BlockPos pos(JsonArray a) {
		return new BlockPos(a.get(0).getAsInt(), a.get(1).getAsInt(), a.get(2).getAsInt());
	}

	private static Target building(JsonObject o) {
		JsonArray b = o.getAsJsonArray("boite");
		BlockPos feet = pos(o.getAsJsonArray("pieds"));
		// Au-dessus du sol seulement : la rangée du plancher fait partie du terrain que l'on voit autour.
		int y0 = Math.min(b.get(4).getAsInt(), Math.max(b.get(1).getAsInt(), feet.getY()));
		return new Target(Kind.BATIMENT, ClientState.str(o, "nom"), feet, new AABB(b.get(0).getAsInt(), y0, b.get(2).getAsInt(),
			b.get(3).getAsInt() + 1, b.get(4).getAsInt() + 1, b.get(5).getAsInt() + 1), 0);
	}

	private static Target mark(JsonObject o) {
		Kind k = Kind.of(ClientState.str(o, "type"));
		BlockPos at = new BlockPos(ClientState.num(o, "x", 0), ClientState.num(o, "y", 0), ClientState.num(o, "z", 0));
		// Un trône : lui seul. Les autres n'ont que leur étiquette, qui flotte au-dessus.
		double top = k == Kind.TRONE ? 1.7 : 2.7;
		AABB box = new AABB(at.getX() - 0.1, at.getY(), at.getZ() - 0.1, at.getX() + 1.1, at.getY() + top, at.getZ() + 1.1);
		return new Target(k, ClientState.str(o, "nom"), at, box, ClientState.num(o, "angle", 0));
	}

	// ------------------------------------------------------------------
	// Le regard
	// ------------------------------------------------------------------

	/** Ce que vise la souris à cet instant : l'objet dessous, ou la place de ce qu'on tient. */
	public static void look() {
		LocalPlayer p = Minecraft.getInstance().player;
		boolean aloft = SkyScreen.isAloft();
		Vec3 eye = aloft ? SkyScreen.eye() : p.getEyePosition();
		Vec3 dir = SkyScreen.isOpen() ? SkyScreen.aim() : p.getViewVector(1);
		hover = null;
		aim = null;
		if (dir == null) {
			return; // la souris est sur un bouton
		}
		Vec3 end = eye.add(dir.scale(aloft ? REACH : NEAR));
		if (held != null) {
			BlockHitResult hit = ray(p, eye, end, held.from != null && held.kind == Kind.BATIMENT ? held.from.box() : null);
			aim = hit == null ? null : standing(p, hit);
			return;
		}
		hover = pick(eye, end, ray(p, eye, end, null));
	}

	/** Le premier bloc sur le regard, comme si ceux de la boîte through n'étaient pas là (le bâtiment qu'on porte déjà). */
	private static BlockHitResult ray(LocalPlayer p, Vec3 eye, Vec3 end, AABB through) {
		Vec3 from = eye;
		for (int i = 0; i < 2; i++) {
			BlockHitResult hit = p.level().clip(new ClipContext(from, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, p));
			if (hit.getType() != HitResult.Type.BLOCK) {
				return null;
			}
			if (through == null || !through.contains(Vec3.atCenterOf(hit.getBlockPos()))) {
				return hit;
			}
			Optional<Vec3> out = through.clip(end, from); // la sortie de la boîte, vue depuis l'autre bout
			if (out.isEmpty()) {
				return hit;
			}
			from = out.get();
		}
		return null;
	}

	/** Là où l'on se tiendrait en visant ce bloc : dessus, ou au pied du mur dont on vise le côté. */
	private static BlockPos standing(LocalPlayer p, BlockHitResult hit) {
		var level = p.level();
		BlockPos b = hit.getBlockPos();
		if (level.getBlockState(b).getCollisionShape(level, b).isEmpty()) {
			return b; // une herbe, une fleur : on se tient dedans
		}
		if (hit.getDirection() == Direction.UP) {
			return b.above();
		}
		BlockPos at = b.relative(hit.getDirection());
		for (int i = 0; i < 24; i++) {
			BlockPos under = at.below();
			if (!level.getBlockState(under).getCollisionShape(level, under).isEmpty()) {
				return at;
			}
			at = under;
		}
		return b.above();
	}

	/** L'objet visé : un repère à découvert, puis le bâtiment dont on voit un bloc, puis un repère derrière un mur. */
	private static Target pick(Vec3 eye, Vec3 end, BlockHitResult hit) {
		JsonObject a = workshop();
		double wall = hit == null ? REACH : hit.getLocation().distanceTo(eye);
		Target near = null;
		double nearAt = Double.MAX_VALUE;
		for (JsonElement e : a.getAsJsonArray("reperes")) {
			Target m = mark(e.getAsJsonObject());
			double d = m.kind() == null ? -1 : m.box().contains(eye) ? 0 : m.box().clip(eye, end).map(eye::distanceTo).orElse(-1.0);
			if (d >= 0 && d < nearAt) {
				near = m;
				nearAt = d;
			}
		}
		Target built = null;
		Target owner = null;
		for (JsonElement e : a.getAsJsonArray("batiments")) {
			Target b = building(e.getAsJsonObject());
			if (hit != null && b.box().contains(Vec3.atCenterOf(hit.getBlockPos()))
				&& (built == null || b.box().getSize() < built.box().getSize())) {
				built = b;
			}
			if (near != null && near.kind() != Kind.TRONE && near.feet().equals(b.feet())) {
				owner = b; // le repère d'un bâtiment : c'est lui qu'on prend, le repère suit
			}
		}
		if (owner != null) {
			near = owner;
		}
		return near != null && nearAt <= wall + 0.5 || built == null ? near : built;
	}

	/** L'angle d'un trône posé là : celui choisi à la molette, ou vers le centre de la place. */
	private static int yaw(Held h, BlockPos at) {
		return h.yaw != null ? h.yaw : towards(at, place());
	}

	private static BlockPos place() {
		JsonArray c = workshop().getAsJsonArray("place");
		return pos(c);
	}

	private static int towards(BlockPos at, BlockPos center) {
		return Math.round(Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(at.getX() - center.getX(), center.getZ() - at.getZ()))));
	}

	// ------------------------------------------------------------------
	// Les gestes
	// ------------------------------------------------------------------

	/** Prend dans la rangée du bas de quoi poser ; id : la structure du catalogue, ou null. */
	public static void take(Kind kind, String name, String id) {
		held = new Held(kind, name, id, null);
		selected = null;
		if (kind == Kind.STRUCTURE) {
			send("montrer structure " + id);
		}
	}

	/** Soulève cet objet : il suit la souris jusqu'à ce qu'on le repose. */
	public static void grab(Target t) {
		held = new Held(t.kind(), t.name(), null, t);
		if (t.kind() == Kind.TRONE && Math.abs(Mth.wrapDegrees((float) (t.yaw() - towards(t.feet(), place())))) >= 12) {
			held.yaw = t.yaw();
		}
		if (t.kind() == Kind.BATIMENT) {
			send("montrer batiment " + xyz(t.feet()));
		}
	}

	/** Pose ce qu'on tient sous la souris ; hors du sol, il retourne d'où il vient. */
	public static void put() {
		Held h = held;
		held = null;
		if (h == null || aim == null) {
			return;
		}
		int turn = h.kind == Kind.TRONE ? yaw(h, aim) : h.quarters;
		if (h.from != null) {
			boolean same = aim.equals(h.from.feet()) && (h.kind == Kind.TRONE ? turn == h.from.yaw() : turn == 0);
			if (!same) {
				send("deplacer " + h.kind.word + " " + xyz(h.from.feet()) + " " + xyz(aim) + " " + turn);
				Vec3 d = Vec3.atLowerCornerOf(aim.subtract(h.from.feet()));
				selected = new Target(h.kind, h.name, aim, h.from.box().move(d), turn);
			}
			return;
		}
		send(h.kind == Kind.STRUCTURE ? "structure " + h.id + " " + xyz(aim) + " " + turn
			: "poser " + h.kind.word + " " + xyz(aim) + " " + turn);
		selected = new Target(h.kind == Kind.STRUCTURE ? Kind.BATIMENT : h.kind, h.name, aim, new AABB(aim), turn);
	}

	public static void letGo() {
		held = null;
	}

	/** Tourne ce qu'on tient d'un cran. */
	public static void turnHeld(int step) {
		if (held.kind == Kind.TRONE && aim != null) {
			int now = Math.round(yaw(held, aim) / 45f);
			held.yaw = Math.round(Mth.wrapDegrees((float) (45 * (now + step))));
		} else {
			held.quarters = Math.floorMod(held.quarters + step, 4);
		}
	}

	/** Tourne sur place l'objet choisi : un trône d'un huitième de tour, un bâtiment d'un quart. */
	public static void turn(Target t) {
		int turn = t.kind() == Kind.TRONE ? Math.round(Mth.wrapDegrees((float) (45 * (Math.round(t.yaw() / 45f) + 1)))) : 1;
		send("deplacer " + t.kind().word + " " + xyz(t.feet()) + " " + xyz(t.feet()) + " " + turn);
	}

	public static void remove(Target t) {
		send("retirer " + t.kind().word + " " + xyz(t.feet()));
		selected = null;
	}

	/** Donne ce modèle du catalogue au bâtiment choisi, ou à tous ceux de sa sorte. */
	public static void change(Target t, String id, boolean all) {
		send("changer " + xyz(t.feet()) + (all ? " toutes " : " une ") + id);
	}

	/** Rebâtit le village généré : tant de trônes, ce style. */
	public static void village(int seats, String theme) {
		selected = null;
		send("village " + seats + " " + ClientState.num(workshop(), "taille", 1) + " " + theme);
	}

	/** Les trônes d'une carte faite à la main, rangés en cercle autour de la place. */
	public static void circle(int seats) {
		selected = null;
		BlockPos c = place();
		double r = 0;
		int n = 0;
		for (JsonElement e : workshop().getAsJsonArray("reperes")) {
			Target m = mark(e.getAsJsonObject());
			if (m.kind() == Kind.TRONE) {
				r += Math.hypot(m.feet().getX() - c.getX(), m.feet().getZ() - c.getZ());
				n++;
			}
		}
		send("cercle " + xyz(c) + " " + SeatCircle.radius(n == 0 ? 9 : (int) Math.round(r / n), seats) + " " + seats);
	}

	// ------------------------------------------------------------------
	// Retoucher un bâtiment bloc par bloc
	// ------------------------------------------------------------------

	/** Descend devant ce bâtiment pour le retoucher à la main. */
	public static void enter(Target t, boolean near) {
		AABB x = t.box();
		// La même marge que le serveur (MapEditor.GROW) : on peut l'agrandir un peu.
		BlockPos a = BlockPos.containing(x.minX - 3, x.minY - 1, x.minZ - 3);
		BlockPos b = BlockPos.containing(x.maxX + 2, x.maxY + 7, x.maxZ + 2);
		edit = new Edit(t, a, b, blocks(a, b), near);
		send("entrer " + xyz(t.feet()));
	}

	private static List<BlockState> blocks(BlockPos a, BlockPos b) {
		var level = Minecraft.getInstance().level;
		List<BlockState> out = new ArrayList<>();
		for (BlockPos p : BlockPos.betweenClosed(a, b)) {
			out.add(level.getBlockState(p));
		}
		return out;
	}

	/** Le bâtiment qu'on vient de retoucher, s'il a changé (à demander : pour lui seul, ou pour tous) ; null sinon. */
	public static Target edited() {
		if (edit == null) {
			return null;
		}
		if (blocks(edit.a(), edit.b()).equals(edit.before())) {
			edit = null;
			return null;
		}
		return edit.what();
	}

	/** Fin de la retouche : « une », « toutes » ou « modele ». */
	public static void finish(String choice) {
		edit = null;
		send("finir " + choice);
	}

	// ------------------------------------------------------------------
	// Choisir
	// ------------------------------------------------------------------

	public static Target hover() {
		return hover;
	}

	public static void select(Target t) {
		selected = t;
	}

	/** L'objet choisi, tel qu'il est maintenant ; null s'il n'est plus là. */
	public static Target selected() {
		if (selected == null || !inWorkshop()) {
			return null;
		}
		boolean built = selected.kind() == Kind.BATIMENT;
		for (JsonElement e : workshop().getAsJsonArray(built ? "batiments" : "reperes")) {
			Target t = built ? building(e.getAsJsonObject()) : mark(e.getAsJsonObject());
			if (t.kind() == selected.kind() && t.feet().equals(selected.feet())) {
				return t;
			}
		}
		return null;
	}

	/** Le repère que porte ce bâtiment (« maison », « salle » ou rien). */
	public static String markOf(Target t) {
		for (JsonElement e : workshop().getAsJsonArray("batiments")) {
			if (building(e.getAsJsonObject()).feet().equals(t.feet())) {
				return ClientState.str(e.getAsJsonObject(), "repere");
			}
		}
		return "";
	}

	/** Un objet par son nom, comme sous la souris ; pour les tests en jeu. */
	public static Target named(String name) {
		for (String list : List.of("batiments", "reperes")) {
			for (JsonElement e : workshop().getAsJsonArray(list)) {
				Target t = list.equals("batiments") ? building(e.getAsJsonObject()) : mark(e.getAsJsonObject());
				if (name.equals(t.name())) {
					return t;
				}
			}
		}
		return null;
	}

	/** Clic droit avec la main (MinecraftMixin) : les boutons de ce qu'on a devant soi, sinon la vue du ciel. */
	public static boolean rightClick() {
		if (Minecraft.getInstance().gui.screen() != null || !holding()) {
			return false;
		}
		look();
		Target t = edit != null ? edit.near() ? edit.what() : null : hover;
		Minecraft.getInstance().gui.setScreen(t == null || t.kind() == Kind.CENTRE ? new SkyScreen() : new SkyScreen(t));
		return true;
	}

	/** Annule (ou rétablit) le dernier geste ; ce qu'on tenait est d'abord rendu. */
	public static void undo(boolean redo) {
		if (!inWorkshop()) {
			return;
		}
		if (held != null && !redo) {
			held = null;
			return;
		}
		if (!redo && ClientState.bool(workshop(), "rebati")) {
			send("rendre"); // rien n'a été touché depuis que le village a été rebâti : c'est cela qu'on annule
			return;
		}
		sentAt = Util.getMillis();
		ClientState.send(redo ? "vc retablir" : "vc annuler");
	}

	private static void send(String gesture) {
		sentAt = Util.getMillis();
		ClientState.send("vc main " + gesture);
	}

	private static String xyz(BlockPos p) {
		return p.getX() + " " + p.getY() + " " + p.getZ();
	}

	/** Les blocs de ce qu'on vient de prendre arrivent du serveur. */
	static void received(JsonObject o) {
		Maquette m = Maquette.parse(o);
		if (held != null && m != null && m.id.equals(held.id != null ? held.id : held.name)) {
			held.shape = new Shape(m, ClientState.num(o, "ax", 0), ClientState.num(o, "ay", 0), ClientState.num(o, "az", 0));
		}
	}

	/** Cette réponse du serveur est-elle celle d'un geste de la main ? Elle s'affiche alors ici plutôt que dans le chat. */
	static boolean hears() {
		return Util.getMillis() - sentAt < 3000 && inWorkshop();
	}

	static void say(String text, boolean error) {
		int more = text.indexOf(" Rétablir : /vc");
		// Sans la commande (une touche le fait) ni le compte (il revient juste après, à la même place).
		said = (more > 0 ? text.substring(0, more) : text).replaceFirst(" \\([^()]*\\)\\.$", ".");
		saidError = error;
		saidAt = Util.getMillis();
	}

	static void forget() {
		held = null;
		hover = null;
		aim = null;
		selected = null;
		edit = null;
		welcomed = null;
		saidAt = -10_000;
	}

	/** Ce que tient la main (son nom), ou null ; pour les tests en jeu. */
	public static String heldName() {
		return held == null ? null : held.name;
	}

	/** Ce que vise la main vide (son nom), ou null ; pour les tests en jeu. */
	public static String hoverName() {
		return hover == null ? null : hover.name();
	}

	/** L'aperçu du bâtiment tenu est-il arrivé ? Pour les tests en jeu. */
	public static boolean previewReady() {
		return held != null && held.shape != null;
	}

	/** Le dernier message affiché ; pour les tests en jeu. */
	public static String lastSaid() {
		return said;
	}

	// ------------------------------------------------------------------
	// Dans le monde
	// ------------------------------------------------------------------

	private static void draw() {
		Target chosen = selected();
		if (chosen != null && held == null) {
			Gizmos.cuboid(chosen.box().inflate(0.06), GizmoStyle.stroke(GOLD, 5f)).setAlwaysOnTop();
		}
		if (hover != null && (chosen == null || !hover.feet().equals(chosen.feet()))) {
			// Un repère se voit à travers les murs ; un bâtiment garde ses couleurs sous son cadre.
			if (hover.kind() == Kind.BATIMENT) {
				Gizmos.cuboid(hover.box().inflate(0.03), GizmoStyle.stroke(GOLD, 3f));
			} else {
				Gizmos.cuboid(hover.box().inflate(0.03), GizmoStyle.strokeAndFill(GOLD, 3f, 0x28FFD27A)).setAlwaysOnTop();
			}
		}
		Held h = held;
		if (h == null) {
			return;
		}
		if (h.from != null) {
			// D'où il vient : son cadre reste, pâle, tant qu'il n'est pas reposé.
			Gizmos.cuboid(h.from.box(), GizmoStyle.stroke(0x80FFD27A, 1.5f));
		}
		if (aim == null) {
			return;
		}
		switch (h.kind) {
			case TRONE -> throne(aim, yaw(h, aim));
			case MAISON -> post(aim, 0x55D46A);
			case SALLE -> post(aim, 0xC27BFF);
			case CENTRE -> post(aim, 0x6FE3FF);
			default -> {
				if (h.shape != null) {
					h.shape.draw(aim, h.quarters);
				} else {
					post(aim, 0xFFD27A);
				}
			}
		}
	}

	/** Un repère à poser : une borne de sa couleur, là où l'on se tiendra. */
	private static void post(BlockPos at, int rgb) {
		AABB box = new AABB(at.getX() + 0.2, at.getY(), at.getZ() + 0.2, at.getX() + 0.8, at.getY() + 1.9, at.getZ() + 0.8);
		Gizmos.cuboid(box, GizmoStyle.strokeAndFill(0xFF000000 | rgb, 2.5f, 0x60000000 | rgb));
	}

	/** Un trône à poser : une assise, un dossier, et une flèche vers où il regarde. */
	private static void throne(BlockPos at, int yaw) {
		double a = Math.toRadians(yaw);
		Vec3 front = new Vec3(-Math.sin(a), 0, Math.cos(a));
		Vec3 side = new Vec3(front.z, 0, -front.x);
		Vec3 base = Vec3.atBottomCenterOf(at);
		GizmoStyle wood = GizmoStyle.strokeAndFill(GOLD, 2f, 0xA0B07A2E);
		block(base, front, side, -0.4, 0.4, 0, 0.5, 0.4, wood);
		block(base, front, side, -0.4, -0.22, 0.5, 1.5, 0.4, wood);
		Vec3 tip = base.add(0, 0.55, 0);
		Gizmos.arrow(tip.add(front.scale(0.45)), tip.add(front.scale(1.3)), GOLD, 3f);
	}

	/** Un pavé orienté : de back à fore devant soi, de y0 à y1 en hauteur, half de chaque côté. */
	private static void block(Vec3 base, Vec3 front, Vec3 side, double back, double fore, double y0, double y1, double half,
			GizmoStyle style) {
		Vec3[] c = new Vec3[8];
		for (int i = 0; i < 8; i++) {
			c[i] = base.add(front.scale((i & 1) == 0 ? back : fore)).add(side.scale((i & 2) == 0 ? -half : half))
				.add(0, (i & 4) == 0 ? y0 : y1, 0);
		}
		for (int[] f : List.of(new int[] {4, 5, 7, 6}, new int[] {0, 1, 5, 4}, new int[] {2, 3, 7, 6}, new int[] {0, 2, 6, 4},
			new int[] {1, 3, 7, 5})) {
			Gizmos.rect(c[f[0]], c[f[1]], c[f[2]], c[f[3]], style);
		}
	}

	// ------------------------------------------------------------------
	// Au-dessus de la barre d'objets
	// ------------------------------------------------------------------

	/** Les pieds sur terre, dans un atelier : ce que fait le clic droit, ou la réponse au dernier geste. */
	static void drawHud(Hd hd, int w, int h) {
		if (!inWorkshop()) {
			return;
		}
		int y = hd.px(h) - hd.u(74);
		if (Util.getMillis() - saidAt < 2600) {
			line(hd, said, saidError ? RED : Hd.LIGHT, w, y);
		} else if (holding()) {
			line(hd, edit != null ? "Clic droit : terminer"
				: "Clic droit : " + (hover == null || hover.kind() == Kind.CENTRE ? "vue du ciel" : hover.name()), Hd.LIGHT, w, y);
		} else if (edit != null) {
			line(hd, edit.what().name() + " : casse, pose, puis reprends la main", Hd.LIGHT, w, y);
		}
	}

	/** Le dernier message, tant qu'il est récent, pour la vue du ciel ; null sinon. */
	public static String fresh() {
		return Util.getMillis() - saidAt < 3500 && !said.isEmpty() ? said : null;
	}

	public static boolean freshIsError() {
		return saidError;
	}

	private static void line(Hd hd, String text, int color, int w, int y) {
		HdStyle st = HdStyle.FORT;
		String t = hd.ellipsize(st, text, hd.px(w) - hd.u(40));
		hd.textShadow(st, t, hd.px(w) / 2 - hd.width(st, t) / 2, y, color, 0xE0140A0C);
	}
}
