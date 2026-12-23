package fr.valcombe.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import fr.valcombe.client.hd.Hd;
import fr.valcombe.client.hd.HdStyle;
import fr.valcombe.client.screen.PaletteScreen;
import fr.valcombe.mc.SeatCircle;
import fr.valcombe.mc.Turn;

import java.util.List;
import java.util.Optional;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.event.client.player.ClientPreAttackCallback;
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
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * La main de l'atelier carte : un seul outil pour tout ce qu'une carte porte (trônes, maisons, salle, centre, structures).
 * On vise de loin, l'objet s'éclaire ; clic droit le prend, un second le pose, la molette le tourne, clic gauche le retire.
 * Clic droit dans le vide ouvre la palette ({@link PaletteScreen}). Ce qu'on tient suit le regard à chaque image.
 * <p>
 * Tout se passe ici, sauf le geste lui-même : une commande {@code /vc main ...} (voir MapWorkshop.hand), que le serveur
 * vérifie. Les objets viennent de la vue du joueur ({@code atelierCarte} : repères, bâtiments).
 */
public final class MapHand {
	/** Portée du regard, en blocs. */
	private static final double REACH = 96;
	private static final int GOLD = 0xFFFFD27A;
	private static final int RED = 0xFFFF7A6A;
	/** Au-delà, l'aperçu d'un bâtiment ne montre que son cadre : des milliers de cubes ralentiraient l'image. */
	private static final int MAX_CUBES = 1600;

	/** Ce que la main sait tenir ; le mot est celui de la commande. */
	public enum Kind {
		TRONE("trone"), CERCLE("cercle"), MAISON("maison"), SALLE("salle"), CENTRE("centre"), BATIMENT("batiment"),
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
	private record Target(Kind kind, String name, BlockPos feet, AABB box, int yaw) {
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
		/** Cercle de trônes : son milieu une fois choisi, et leur nombre. */
		BlockPos center;
		int count;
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
	/** Là où tomberait ce qu'on tient, ou null (rien sous le regard). */
	private static BlockPos aim;
	/** Le bouton droit a été relâché depuis le dernier geste : le tenir enfoncé ne pose pas dix trônes. */
	private static boolean released = true;
	private static String said = "";
	private static boolean saidError;
	private static long saidAt = -10_000;
	/** Dernière commande envoyée d'ici : sa réponse s'affiche au-dessus de la barre d'objets, pas dans le chat. */
	private static long sentAt = -10_000;

	private MapHand() {
	}

	static void register() {
		LevelRenderEvents.END_MAIN.register(context -> {
			if (!active()) {
				return;
			}
			try (var collect = Minecraft.getInstance().levelRenderer.collectPerFrameRenderThreadGizmos()) {
				look();
				draw();
			}
		});
		ClientPreAttackCallback.EVENT.register((client, player, clicks) -> {
			if (!active()) {
				return false;
			}
			if (clicks > 0) {
				leftClick();
			}
			return true; // la main ne casse rien
		});
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			if (!client.options.keyUse.isDown()) {
				released = true;
			}
			if (held != null && !holding()) {
				held = null; // un autre objet en main : ce qu'on portait reste où il était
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

	private static boolean holding() {
		LocalPlayer p = Minecraft.getInstance().player;
		if (p == null || !inWorkshop()) {
			return false;
		}
		var name = p.getMainHandItem().get(DataComponents.CUSTOM_NAME);
		return name != null && name.getString().equals("Carte : main");
	}

	/** La main est en main, dans un atelier, sans écran ouvert : c'est elle qui reçoit les clics. */
	public static boolean active() {
		return Minecraft.getInstance().gui.screen() == null && holding();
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
		// Jusqu'à l'étiquette comprise : c'est elle qu'on vise d'instinct.
		AABB box = new AABB(at.getX() - 0.1, at.getY(), at.getZ() - 0.1, at.getX() + 1.1, at.getY() + 2.7, at.getZ() + 1.1);
		return new Target(k, ClientState.str(o, "nom"), at, box, ClientState.num(o, "angle", 0));
	}

	// ------------------------------------------------------------------
	// Le regard
	// ------------------------------------------------------------------

	/** Ce que vise le joueur à cet instant : l'objet sous le regard, ou la place de ce qu'il tient. */
	private static void look() {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer p = mc.player;
		float t = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
		Vec3 eye = p.getEyePosition(t);
		Vec3 end = eye.add(p.getViewVector(t).scale(REACH));
		if (held != null) {
			hover = null;
			BlockHitResult hit = ray(p, eye, end, held.from != null && held.kind == Kind.BATIMENT ? held.from.box() : null);
			aim = hit == null ? null : standing(p, hit);
			return;
		}
		aim = null;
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

	/** Le rayon du cercle en cours : du milieu choisi au regard. */
	private static int radius(Held h) {
		BlockPos c = h.center == null ? aim : h.center;
		double r = c == null || aim == null ? 0 : Math.hypot(aim.getX() - c.getX(), aim.getZ() - c.getZ());
		return SeatCircle.radius(h.center == null ? 9 : (int) Math.round(r), h.count);
	}

	// ------------------------------------------------------------------
	// Les gestes
	// ------------------------------------------------------------------

	/** Prend dans la palette de quoi poser ; id : la structure du catalogue, ou null. */
	public static void take(Kind kind, String name, String id) {
		held = new Held(kind, name, id, null);
		if (kind == Kind.CERCLE) {
			int seats = ClientState.num(workshop(), "trones", 0);
			held.count = SeatCircle.seats(seats < 5 ? 12 : seats);
		}
		if (kind == Kind.STRUCTURE) {
			send("montrer structure " + id);
		}
	}

	/** Clic droit (MinecraftMixin) : vrai si la main l'a pris pour elle. */
	public static boolean rightClick() {
		if (!active()) {
			return false;
		}
		if (!released) {
			return true;
		}
		released = false;
		look();
		if (held != null) {
			put();
		} else if (hover != null) {
			held = new Held(hover.kind(), hover.name(), null, hover);
			if (hover.kind() == Kind.TRONE && Math.abs(Mth.wrapDegrees((float) (hover.yaw() - towards(hover.feet(), place())))) >= 12) {
				held.yaw = hover.yaw();
			}
			if (hover.kind() == Kind.BATIMENT) {
				send("montrer batiment " + xyz(hover.feet()));
			}
		} else {
			Minecraft.getInstance().gui.setScreen(new PaletteScreen());
		}
		return true;
	}

	/** Pose ce qu'on tient là où l'on vise. */
	private static void put() {
		Held h = held;
		if (aim == null) {
			say("Visez le sol.", true);
			return;
		}
		if (h.kind == Kind.CERCLE) {
			if (h.center == null) {
				h.center = aim;
				return;
			}
			send("cercle " + xyz(h.center) + " " + radius(h) + " " + h.count);
			held = null;
			return;
		}
		int turn = h.kind == Kind.TRONE ? yaw(h, aim) : h.quarters;
		if (h.from != null) {
			boolean same = aim.equals(h.from.feet()) && (h.kind == Kind.TRONE ? turn == h.from.yaw() : turn == 0);
			if (!same) {
				send("deplacer " + h.kind.word + " " + xyz(h.from.feet()) + " " + xyz(aim) + " " + turn);
			}
			held = null;
			return;
		}
		send(h.kind == Kind.STRUCTURE ? "structure " + h.id + " " + xyz(aim) + " " + turn
			: "poser " + h.kind.word + " " + xyz(aim) + " " + turn);
		if (h.kind == Kind.SALLE || h.kind == Kind.CENTRE) {
			held = null; // il n'y en a qu'un ; le reste demeure en main pour en poser d'autres
		}
	}

	private static void leftClick() {
		if (held != null) {
			held = null;
			return;
		}
		look();
		if (hover == null) {
			return;
		}
		if (hover.kind() == Kind.CENTRE) {
			say("Le centre se déplace, il ne se retire pas.", true);
			return;
		}
		send("retirer " + hover.kind().word + " " + xyz(hover.feet()));
	}

	/** Molette (MouseHandlerMixin) : tourne ce qu'on tient ; vrai si la barre d'objets ne doit pas bouger. */
	public static boolean scroll(double amount) {
		if (held == null || amount == 0 || !active()) {
			return false;
		}
		int step = amount > 0 ? 1 : -1;
		switch (held.kind) {
			case TRONE -> {
				if (aim != null) {
					int now = Math.round(yaw(held, aim) / 45f);
					held.yaw = Math.round(Mth.wrapDegrees((float) (45 * (now + step))));
				}
			}
			case CERCLE -> held.count = SeatCircle.seats(held.count + step);
			case BATIMENT, STRUCTURE -> held.quarters = Math.floorMod(held.quarters + step, 4);
			default -> {
			}
		}
		return true;
	}

	/** Annule (ou rétablit) le dernier geste, quel que soit l'objet en main ; ce qu'on tenait est d'abord rendu. */
	static void undo(boolean redo) {
		if (!inWorkshop()) {
			return;
		}
		if (held != null && !redo) {
			held = null;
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
		if (hover != null) {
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
			case CERCLE -> circle(h);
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

	private static void circle(Held h) {
		BlockPos c = h.center == null ? aim : h.center;
		post(c, 0x6FE3FF);
		for (BlockPos seat : SeatCircle.seats(Minecraft.getInstance().level, c, radius(h), h.count)) {
			throne(seat, towards(seat, c));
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

	private static final int LEFT = 0;
	private static final int RIGHT = 1;
	private static final int WHEEL = 2;

	/** Le nom de ce qu'on vise ou tient, et ce que font les boutons ; la réponse au dernier geste la remplace un instant. */
	static void drawHud(Hd hd, int w, int h) {
		if (!active()) {
			long t = Util.getMillis() - saidAt;
			if (t < 2600 && inWorkshop()) {
				line(hd, said, saidError ? RED : Hd.LIGHT, w, hd.px(h) - hd.u(74));
			}
			return;
		}
		JsonObject a = workshop();
		String title;
		Object[] keys;
		if (held != null) {
			title = held.kind == Kind.CERCLE ? "Cercle de " + held.count + " trônes" : held.name;
			boolean turns = held.kind == Kind.TRONE || held.kind == Kind.BATIMENT || held.kind == Kind.STRUCTURE;
			boolean first = held.kind == Kind.CERCLE && held.center == null;
			keys = held.kind == Kind.CERCLE ? new Object[] {RIGHT, first ? "Milieu" : "Poser", WHEEL, "Nombre", LEFT, "Laisser"}
				: turns ? new Object[] {RIGHT, "Poser", WHEEL, "Tourner", LEFT, "Laisser"}
				: new Object[] {RIGHT, "Poser", LEFT, "Laisser"};
		} else if (hover != null) {
			title = hover.name();
			keys = hover.kind() == Kind.CENTRE ? new Object[] {RIGHT, "Prendre"} : new Object[] {RIGHT, "Prendre", LEFT, "Retirer"};
		} else {
			title = ClientState.str(a, "compteur");
			keys = new Object[] {RIGHT, "Ajouter"};
		}
		boolean fresh = Util.getMillis() - saidAt < 2200;
		line(hd, fresh ? said : title == null ? "" : title, fresh && saidError ? RED : Hd.LIGHT, w, hd.px(h) - hd.u(74));
		HdStyle st = HdStyle.PETIT.size(10);
		int icon = hd.u(7);
		int gap = hd.u(3);
		int apart = hd.u(11);
		int total = -apart;
		for (int i = 0; i < keys.length; i += 2) {
			total += icon + gap + hd.width(st, (String) keys[i + 1]) + apart;
		}
		int x = hd.px(w) / 2 - total / 2;
		int y = hd.px(h) - hd.u(60);
		int lh = hd.lineHeight(st);
		hd.fill(x - hd.u(5), y - hd.u(1), x + total + hd.u(5), y + lh + hd.u(1), 0x80140A0C);
		for (int i = 0; i < keys.length; i += 2) {
			mouse(hd, x, y + (lh - hd.u(9)) / 2, (int) keys[i]);
			x += icon + gap;
			hd.text(st, (String) keys[i + 1], x, y, Hd.LIGHT);
			x += hd.width(st, (String) keys[i + 1]) + apart;
		}
	}

	private static void line(Hd hd, String text, int color, int w, int y) {
		HdStyle st = HdStyle.FORT;
		String t = hd.ellipsize(st, text, hd.px(w) - hd.u(40));
		hd.textShadow(st, t, hd.px(w) / 2 - hd.width(st, t) / 2, y, color, 0xE0140A0C);
	}

	/** Une souris de sept unités sur neuf, le bouton utile en or. */
	private static void mouse(Hd hd, int x, int y, int button) {
		int u = Math.max(1, hd.u(1));
		int body = 0xFFD8CDB8;
		int dark = 0xFF2A1E22;
		hd.fill(x, y, x + 7 * u, y + 9 * u, dark);
		hd.fill(x + u, y + 4 * u, x + 6 * u, y + 8 * u, body);
		hd.fill(x + u, y + u, x + 3 * u, y + 3 * u, button == LEFT ? 0xFFFFB52E : body);
		hd.fill(x + 4 * u, y + u, x + 6 * u, y + 3 * u, button == RIGHT ? 0xFFFFB52E : body);
		if (button == WHEEL) {
			hd.fill(x + 3 * u, y + u, x + 4 * u, y + 5 * u, 0xFFFFB52E);
		}
	}
}
