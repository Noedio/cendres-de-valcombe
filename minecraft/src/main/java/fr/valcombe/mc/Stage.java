package fr.valcombe.mc;

import fr.valcombe.session.VoteScene;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BiConsumer;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/**
 * La scène 3D de la place : trônes, jetons en relief, étiquettes, horloge de vote géante,
 * mains levées, gibet et sellette de l'accusé, cloche et lutrin du Conteur. Les objets sont sculptés
 * (tools/figurines/objets.py, modèles « objet_… »). Tout est fait d'entités d'affichage marquées
 * « vc_scene » : le serveur les déplace, le client les anime (interpolation).
 *
 * La scène vit dans le monde de la partie qui la monte, et seulement là : ses commandes partent de ce monde et ses
 * sélecteurs s'y tiennent (distance=0..), pour qu'une autre partie, ailleurs, garde la sienne.
 *
 * Optimisation : chaque élément n'est mis à jour que s'il a changé (aucune entité n'est
 * recréée à chaque événement de partie).
 */
final class Stage {
	/** Un siège : position des pieds du joueur et lacet (regard vers le centre). */
	record Spot(Vec3 pos, float yaw) {
	}

	private static final String SCENE = "vc_scene";
	/**
	 * Génération de la scène, propre à ce lancement du serveur : une scène d'avant le redémarrage, restée
	 * dans des chunks non chargés au moment de la retirer, se reconnaît à sa marque et est purgée (voir McHost).
	 */
	static final String GEN_TAG = "vc_sc_" + (System.currentTimeMillis() / 1000 & 0x3FFFFFFF);
	/** Les deux marques de toute entité de la scène, telles qu'elles s'écrivent dans une commande. */
	private static final String TAGS = SCENE + "\",\"" + GEN_TAG;
	private static final double TOKEN_Y = 2.9;
	private static final double LABEL_Y = 3.7;
	/** Le socle d'une statuette révélée : juste au-dessus de la tête du joueur assis. */
	private static final double STATUE_Y = 2.3;
	/** Une main levée se dresse à droite du trône, du bras du fauteuil au-dessus de la tête. */
	private static final double HAND_Y = 0.9;
	private static final double HAND_SIDE = 1.05;
	private static final double HAND_SCALE = 1.5;
	private static final double GIBET_SCALE = 2;
	/** Hauteur où s'assoit l'accusé, sur la sellette de l'estrade. */
	private static final double STOOL_Y = 0.72;
	private static final double BELL_SCALE = 0.9;

	private final BiConsumer<Integer, Runnable> scheduler;
	/** Le monde où la scène est montée, ou null. */
	private ServerLevel level;
	private final List<String> order = new ArrayList<>();
	private final Map<String, Spot> spots = new HashMap<>();
	private final Map<String, String> labels = new HashMap<>();
	private final Map<String, String> models = new HashMap<>();
	private final Map<String, String> hands = new HashMap<>();
	/** Joueurs dont le trône porte le voile de deuil. */
	private final java.util.Set<String> veiled = new java.util.HashSet<>();
	private int bellToken;
	private Vec3 center;
	private double handY;
	private double handLength;
	private double handAngle;
	private double gibetDistance = 5;
	private String countText = "";
	private String gibetFor;
	private int gibetToken;
	private boolean full = true;

	Stage(BiConsumer<Integer, Runnable> scheduler) {
		this.scheduler = scheduler;
	}

	void setFullEffects(boolean full) {
		this.full = full;
	}

	boolean active() {
		return level != null && center != null;
	}

	/** Le monde où la scène est montée, ou null. */
	ServerLevel level() {
		return level;
	}

	int index(String name) {
		return order.indexOf(name);
	}

	/** Monte la scène dans ce monde pour ces sièges (dans l'ordre du cercle). */
	void setup(ServerLevel level, Vec3 center, double handY, Map<String, Spot> seats, boolean lectern, boolean thrones) {
		clear(level);
		this.level = level;
		this.center = center;
		this.handY = handY;
		double radius = 0;
		for (var e : seats.entrySet()) {
			order.add(e.getKey());
			spots.put(e.getKey(), e.getValue());
			radius += Math.hypot(e.getValue().pos().x - center.x, e.getValue().pos().z - center.z);
		}
		radius = seats.isEmpty() ? 6 : radius / seats.size();
		this.handLength = Math.max(2, radius - 1.6);
		this.gibetDistance = Math.max(4, radius - 5);
		this.thrones = thrones;
		for (int i = 0; i < order.size(); i++) {
			summonSeat(i, order.get(i), spots.get(order.get(i)));
		}
		// Aiguille de l'horloge, au repos vers le nord
		handAngle = Math.PI;
		run("summon minecraft:item_display " + xyz(center.x, handY, center.z) + " {Tags:[\"" + TAGS
			+ "\",\"vc_hand\"]," + item("objet_aiguille") + ",brightness:{sky:15,block:15},view_range:3f," + size(2 * handLength, 1)
			+ ",transformation:" + handTransform(handAngle) + "}");
		run("summon minecraft:item_display " + xyz(center.x, handY - 0.42, center.z) + " {Tags:[\"" + TAGS
			+ "\"]," + item("objet_horloge") + ",brightness:{sky:15,block:15},view_range:2f," + size(3, 1.5) + ",transformation:"
			+ transform("[0f,0f,0f]", quatY(0), "[1.7f,1.7f,1.7f]") + "}");
		if (lectern) {
			Vec3 l = new Vec3(center.x, center.y, center.z + 3.6);
			run("summon minecraft:item_display " + xyz(l.x, l.y + 0.5, l.z) + " {Tags:[\"" + TAGS + "\"],Rotation:[0f,0f],"
				+ item("lutrin") + "}");
			run("summon minecraft:interaction " + xyz(l.x, l.y, l.z) + " {Tags:[\"" + TAGS
				+ "\",\"vc_lutrin\"],width:1.2f,height:1.6f,response:1b}");
			// La cloche du Conseil, à côté du lutrin : son portique, elle-même (elle se balance), et de quoi la sonner.
			Vec3 b = bellFoot();
			run("summon minecraft:item_display " + xyz(b.x, b.y, b.z) + " {Tags:[\"" + TAGS + "\"]," + item("objet_beffroi") + ","
				+ size(2, 2.8) + ",transformation:" + Statuettes.standing(1.25, 0) + "}");
			run("summon minecraft:item_display " + xyz(b.x, b.y + 1.95, b.z) + " {Tags:[\"" + TAGS + "\",\"vc_cloche_3d\"],"
				+ item("objet_cloche") + "," + size(2, 2) + ",transformation:" + bellTransform(0) + "}");
			run("summon minecraft:interaction " + xyz(b.x, b.y, b.z) + " {Tags:[\"" + TAGS
				+ "\",\"vc_cloche\"],width:1.4f,height:2.5f,response:1b}");
		}
	}

	private boolean thrones;

	private Vec3 bellFoot() {
		return new Vec3(center.x + 2.6, center.y, center.z + 4);
	}

	/** La cloche tourne autour de son anneau, en haut du modèle : c'est lui qui reste à la position de l'entité. */
	private static String bellTransform(double angle) {
		double h = BELL_SCALE / 2;
		return transform(vec(0, -h * Math.cos(angle), -h * Math.sin(angle)),
			"[" + f(Math.sin(angle / 2)) + "f,0f,0f," + f(Math.cos(angle / 2)) + "f]", vec(BELL_SCALE, BELL_SCALE, BELL_SCALE));
	}

	/** La cloche se balance, de moins en moins fort (rien si la scène n'en a pas). */
	void ring() {
		if (!active()) {
			return;
		}
		int token = ++bellToken;
		for (int k = 0; k <= 7; k++) {
			double angle = k == 7 ? 0 : (k % 2 == 0 ? 1 : -1) * 0.55 * Math.pow(0.78, k);
			scheduler.accept(1 + k * 9, () -> {
				if (token == bellToken) {
					run("data merge entity @e[distance=0..,type=minecraft:item_display,tag=vc_cloche_3d,limit=1] {start_interpolation:0,"
						+ "interpolation_duration:9,transformation:" + bellTransform(angle) + "}");
				}
			});
		}
	}

	/** Un siège de la scène : trône (s'il le faut), point d'assise, jeton et étiquette. */
	private void summonSeat(int i, String name, Spot s) {
		Vec3 p = s.pos();
		// Trône (dossier du côté opposé au centre) et point d'assise invisible
		if (thrones) {
			run("summon minecraft:item_display " + xyz(p.x, p.y + 0.5, p.z) + " {Tags:[\"" + TAGS + "\"],Rotation:["
				+ f(s.yaw()) + "f,0f]," + item("trone") + ",view_range:1.5f," + size(1.4, 2.4) + "}");
		}
		run("summon minecraft:item_display " + xyz(p.x, p.y + 0.45, p.z) + " {Tags:[\"" + TAGS + "\",\"vc_seat_" + i
			+ "\"],Rotation:[" + f(s.yaw()) + "f,0f]}");
		// Jeton et étiquette
		run("summon minecraft:item_display " + xyz(p.x, p.y + TOKEN_Y, p.z) + " {Tags:[\"" + TAGS + "\",\"vc_tok_" + i
			+ "\"],billboard:\"vertical\"," + item("jeton_vivant") + ",brightness:{sky:15,block:15},"
			+ "transformation:" + transform("[0f,0f,0f]", quatY(0), "[1.1f,1.1f,1.1f]") + "}");
		models.put(name, "jeton_vivant");
		run("summon minecraft:text_display " + xyz(p.x, p.y + LABEL_Y, p.z) + " {Tags:[\"" + TAGS + "\",\"vc_lab_" + i
			+ "\"],billboard:\"center\",background:1073741824,brightness:{sky:15,block:15},"
			+ "transformation:" + transform("[0f,0f,0f]", quatY(0), "[1.8f,1.8f,1.8f]") + ",text:{text:\""
			+ esc(name) + "\",color:\"white\"}}");
		labels.put(name, "white|" + name);
	}

	/** Un voyageur arrive : son siège rejoint la scène, au bout du cercle. */
	void addSeat(String name, Spot s) {
		if (!active() || order.contains(name)) {
			return;
		}
		order.add(name);
		spots.put(name, s);
		summonSeat(order.size() - 1, name, s);
	}

	/**
	 * Retire toute la scène de ce monde (le monde de la partie ; null : seulement l'état en mémoire, le monde est
	 * fermé ou remis à neuf et la scène est partie avec lui). Une scène montée dans un autre monde y est retirée aussi.
	 */
	void clear(ServerLevel in) {
		if (in != null) {
			WorldSetup.kill(in, "tag=" + SCENE);
		}
		if (level != null && level != in && level.getServer().getLevel(level.dimension()) == level) {
			WorldSetup.kill(level, "tag=" + SCENE);
		}
		level = null;
		order.clear();
		spots.clear();
		labels.clear();
		models.clear();
		hands.clear();
		veiled.clear();
		bellToken++;
		center = null;
		countText = "";
		gibetFor = null;
		gibetToken++;
	}

	// ------------------------------------------------------------------
	// Jetons et étiquettes
	// ------------------------------------------------------------------
	void labels(Map<String, String> wanted) {
		if (!active()) {
			return;
		}
		for (var e : wanted.entrySet()) {
			int i = order.indexOf(e.getKey());
			if (i < 0 || e.getValue().equals(labels.get(e.getKey()))) {
				continue;
			}
			labels.put(e.getKey(), e.getValue());
			String[] parts = e.getValue().split("\\|", 2);
			run("data merge entity @e[distance=0..,type=minecraft:text_display,tag=vc_lab_" + i + ",limit=1] {text:{text:\""
				+ esc(parts[1]) + "\",color:\"" + parts[0] + "\"}}");
		}
	}

	void tokens(Map<String, String> wanted, boolean flip) {
		if (!active()) {
			return;
		}
		for (var e : wanted.entrySet()) {
			int i = order.indexOf(e.getKey());
			if (i < 0 || e.getValue().equals(models.get(e.getKey()))) {
				continue;
			}
			models.put(e.getKey(), e.getValue());
			veil(i, e.getKey(), !flip && (e.getValue().equals("jeton_mort") || e.getValue().equals("jeton_fantome")));
			String target = "@e[distance=0..,type=minecraft:item_display,tag=vc_tok_" + i + ",limit=1]";
			if (!flip) {
				run("data merge entity " + target + " {" + item(e.getValue()) + "}");
				continue;
			}
			if (e.getValue().startsWith("figurine_")) {
				revealStatue(i, target, spots.get(e.getKey()), e.getValue());
				continue;
			}
			// Révélation : le jeton montre son dos, puis se retourne lentement.
			run("data merge entity " + target + " {" + item(e.getValue()) + ",interpolation_duration:0,transformation:"
				+ transform("[0f,0f,0f]", quatY(Math.PI), "[1.1f,1.1f,1.1f]") + "}");
			int delay = 6 + 4 * i;
			scheduler.accept(delay, () -> run("data merge entity " + target
				+ " {start_interpolation:0,interpolation_duration:24,transformation:"
				+ transform("[0f,0f,0f]", quatY(0), "[1.3f,1.3f,1.3f]") + "}"));
		}
	}

	/** Le voile de deuil, jeté sur le dossier du trône d'un mort. */
	private void veil(int i, String name, boolean dead) {
		if (!dead) {
			unmourn(name);
			if (veiled.remove(name)) {
				run("kill @e[distance=0..,type=minecraft:item_display,tag=vc_voile_" + i + "]");
			}
			return;
		}
		if (!full || !veiled.add(name)) {
			return;
		}
		Spot s = spots.get(name);
		// Le trône d'un village généré est un peu plus grand que celui de la scène (voir Village.throneDisplay).
		String scale = thrones ? "[1.02f,1.02f,1.02f]" : "[1.17f,1.17f,1.17f]";
		run("summon minecraft:item_display " + xyz(s.pos().x, s.pos().y + 0.5, s.pos().z) + " {Tags:[\"" + TAGS + "\",\"vc_voile_" + i
			+ "\"],Rotation:[" + f(s.yaw()) + "f,0f]," + item("objet_trone_voile") + "," + size(1.6, 2.8) + ",transformation:"
			+ transform("[0f,0f,0f]", quatY(0), scale) + "}");
	}

	/** Révélation : la statuette du rôle sort de rien à la place du jeton, en faisant un demi-tour, face au centre du cercle. */
	private void revealStatue(int i, String target, Spot s, String model) {
		Vec3 p = s.pos();
		run("tp " + target + " " + xyz(p.x, p.y + STATUE_Y, p.z) + " " + f(s.yaw()) + " 0");
		run("data merge entity " + target + " {" + item(model) + ",billboard:\"fixed\",width:2f,height:2.5f,interpolation_duration:0,"
			+ "transformation:" + Statuettes.standing(0.02, Math.PI) + "}");
		scheduler.accept(6 + 4 * i, () -> {
			run("data merge entity " + target + " {start_interpolation:0,interpolation_duration:24,transformation:"
				+ Statuettes.standing(1, 0) + "}");
			// Le nom monte au-dessus de la statuette.
			run("data merge entity @e[distance=0..,type=minecraft:text_display,tag=vc_lab_" + i + ",limit=1] {start_interpolation:0,"
				+ "interpolation_duration:24,transformation:" + transform("[0f," + f(STATUE_Y + Statuettes.HEIGHT + 0.1 - LABEL_Y) + "f,0f]",
					quatY(0), "[1.8f,1.8f,1.8f]") + "}");
		});
	}

	// ------------------------------------------------------------------
	// Vote : horloge, mains levées, gibet
	// ------------------------------------------------------------------
	void vote(VoteScene v) {
		if (!active()) {
			return;
		}
		if (v == null) {
			pointHand(Math.PI, 30);
			setCount("");
			setHands(Map.of());
			lowerGibet();
			return;
		}
		String target = v.pointing() != null ? v.pointing() : v.nominee();
		Spot s = spots.get(target);
		if (s != null) {
			pointHand(Math.atan2(s.pos().x - center.x, s.pos().z - center.z), Math.max(1, v.moveTicks()));
			if (!v.defense() && v.moveTicks() > 0) {
				run("playsound valcombe:tic master @a[distance=0..] " +xyz(center.x, handY, center.z) + " 2 1");
			}
		}
		setCount(v.defense()
			? "⚖ " + v.nominee() + "\nse défend"
			: "⚖ " + v.nominee() + "\n" + v.locked().size() + " / " + v.threshold());
		Map<String, String> wanted = new LinkedHashMap<>();
		if (full) {
			for (String n : v.raised()) {
				wanted.put(n, "objet_main_levee");
			}
		}
		for (String n : v.locked()) {
			wanted.put(n, "objet_main_comptee");
		}
		setHands(wanted);
		if (full) {
			raiseGibet(v.nominee());
		}
	}

	/**
	 * La maison d'un mort de la nuit : deux planches en croix et une couronne sur sa porte, son cercueil devant.
	 *
	 * @param door le bas de la porte, au milieu du bloc
	 * @param out  le lacet qui regarde dehors
	 */
	void mourn(String name, Vec3 door, float out) {
		int i = order.indexOf(name);
		if (!active() || i < 0) {
			return;
		}
		double a = Math.toRadians(out);
		double ox = -Math.sin(a);
		double oz = Math.cos(a);
		run("summon minecraft:item_display " + xyz(door.x + ox * 0.62, door.y, door.z + oz * 0.62) + " {Tags:[\"" + TAGS + "\",\"vc_deuil_"
			+ i + "\"],Rotation:[" + f(out) + "f,0f]," + item("objet_porte_barree") + ",view_range:2f," + size(2, 2) + ",transformation:"
			+ Statuettes.standing(1.15, 0) + "}");
		run("summon minecraft:item_display " + xyz(door.x + ox * 2.7, door.y, door.z + oz * 2.7) + " {Tags:[\"" + TAGS + "\",\"vc_deuil_"
			+ i + "\"],Rotation:[" + f(out + 90) + "f,0f]," + item("objet_cercueil") + ",view_range:2f," + size(2.6, 1.2) + ",transformation:"
			+ Statuettes.standing(1.35, 0) + "}");
		run("playsound valcombe:craquement master @a[distance=0..] " + xyz(door.x, door.y + 1, door.z) + " 3 0.7");
	}

	/** Ce joueur est rendu à la vie : sa maison quitte le deuil. */
	void unmourn(String name) {
		int i = order.indexOf(name);
		if (active() && i >= 0) {
			run("kill @e[distance=0..,type=minecraft:item_display,tag=vc_deuil_" + i + "]");
		}
	}

	/** Une exécution : le gibet se dresse devant le condamné, puis redescend. */
	void execution(String name) {
		if (!active() || !full) {
			return;
		}
		raiseGibet(name);
		int token = gibetToken;
		scheduler.accept(120, () -> {
			if (token == gibetToken) {
				lowerGibet();
			}
		});
	}

	private void pointHand(double angle, int ticks) {
		// Toujours dans le sens des aiguilles d'une montre, par le plus court chemin sinon.
		double delta = Math.atan2(Math.sin(angle - handAngle), Math.cos(angle - handAngle));
		handAngle += delta;
		run("data merge entity @e[distance=0..,type=minecraft:item_display,tag=vc_hand,limit=1] {start_interpolation:0,"
			+ "interpolation_duration:" + ticks + ",transformation:" + handTransform(handAngle) + "}");
	}

	private String handTransform(double phi) {
		// L'aiguille part du centre du modèle et mesure 0,775 bloc : seule sa longueur suit la taille du cercle.
		return transform("[0f,0f,0f]", quatY(phi), vec(1.8, 1.8, handLength / 0.775));
	}

	private void setCount(String text) {
		if (text.equals(countText)) {
			return;
		}
		boolean had = !countText.isEmpty();
		countText = text;
		if (text.isEmpty()) {
			run("kill @e[distance=0..,type=minecraft:text_display,tag=vc_count]");
			return;
		}
		if (!had) {
			run("summon minecraft:text_display " + xyz(center.x, handY + 1.4, center.z) + " {Tags:[\"" + TAGS
				+ "\",\"vc_count\"],billboard:\"center\",background:1610612736,brightness:{sky:15,block:15},"
				+ "transformation:" + transform("[0f,0f,0f]", quatY(0), "[2.6f,2.6f,2.6f]") + ",text:{text:\""
				+ esc(text) + "\",color:\"gold\"}}");
		} else {
			run("data merge entity @e[distance=0..,type=minecraft:text_display,tag=vc_count,limit=1] {text:{text:\"" + esc(text)
				+ "\",color:\"gold\"}}");
		}
	}

	/** Les mains levées, sculptées, au trône de chaque votant : bleues tant que l'aiguille n'est pas passée, dorées une fois comptées. */
	private void setHands(Map<String, String> wanted) {
		for (String n : new ArrayList<>(hands.keySet())) {
			if (!wanted.containsKey(n)) {
				hands.remove(n);
				run("kill @e[distance=0..,type=minecraft:item_display,tag=vc_main_" + order.indexOf(n) + "]");
			}
		}
		for (var e : wanted.entrySet()) {
			int i = order.indexOf(e.getKey());
			String before = hands.get(e.getKey());
			if (i < 0 || e.getValue().equals(before)) {
				continue;
			}
			hands.put(e.getKey(), e.getValue());
			String target = "@e[distance=0..,type=minecraft:item_display,tag=vc_main_" + i + ",limit=1]";
			if (before != null) {
				run("data merge entity " + target + " {" + item(e.getValue()) + ",start_interpolation:0,interpolation_duration:4,transformation:"
					+ Statuettes.standing(HAND_SCALE * 1.15, 0) + "}");
				continue;
			}
			Spot s = spots.get(e.getKey());
			double yaw = Math.toRadians(s.yaw());
			// La droite du joueur assis, qui regarde le centre.
			run("summon minecraft:item_display " + xyz(s.pos().x - Math.cos(yaw) * HAND_SIDE, s.pos().y + HAND_Y,
				s.pos().z - Math.sin(yaw) * HAND_SIDE) + " {Tags:[\"" + TAGS + "\",\"vc_main_" + i + "\"],Rotation:[" + f(s.yaw()) + "f,0f],"
				+ item(e.getValue()) + ",brightness:{sky:15,block:15},view_range:2f," + size(1.4, 2.6) + ",transformation:"
				+ Statuettes.standing(0.05, 0) + "}");
			scheduler.accept(2, () -> run("data merge entity " + target + " {start_interpolation:0,interpolation_duration:6,transformation:"
				+ Statuettes.standing(HAND_SCALE, 0) + "}"));
		}
	}

	/** Le gibet, dressé (0) ou enfoncé sous le pavé (profondeur en blocs). */
	private static String gibetTransform(double depth) {
		return transform(vec(0, GIBET_SCALE / 2 - depth, 0), quatY(0), vec(GIBET_SCALE, GIBET_SCALE, GIBET_SCALE));
	}

	private void raiseGibet(String name) {
		if (name.equals(gibetFor)) {
			return;
		}
		// Un autre gibet est dressé ou en train de descendre : on le retire tout de suite.
		run("kill @e[distance=0..,type=minecraft:item_display,tag=vc_gibet]");
		Spot s = spots.get(name);
		if (s == null) {
			return;
		}
		gibetFor = name;
		int token = ++gibetToken;
		run("playsound valcombe:craquement master @a[distance=0..] " +xyz(center.x, center.y + 1, center.z) + " 2 0.9");
		double dx = s.pos().x - center.x;
		double dz = s.pos().z - center.z;
		double d = Math.max(0.1, Math.hypot(dx, dz));
		double gx = center.x + dx / d * gibetDistance;
		double gz = center.z + dz / d * gibetDistance;
		// L'estrade regarde le centre du cercle.
		float yaw = (float) Math.toDegrees(Math.atan2(dx, -dz));
		run("summon minecraft:item_display " + xyz(gx, center.y, gz) + " {Tags:[\"" + TAGS + "\",\"vc_gibet\",\"vc_gibet_0\"],Rotation:["
			+ f(yaw) + "f,0f]," + item("objet_gibet") + ",view_range:2f," + size(4, 4.5) + ",transformation:" + gibetTransform(4.6) + "}");
		run("summon minecraft:item_display " + xyz(gx - dx / d * 0.2, center.y + STOOL_Y, gz - dz / d * 0.2) + " {Tags:[\"" + TAGS
			+ "\",\"vc_gibet\",\"vc_sellette\"],Rotation:[" + f(yaw) + "f,0f]}");
		scheduler.accept(3, () -> {
			if (token == gibetToken) {
				run("data merge entity @e[distance=0..,type=minecraft:item_display,tag=vc_gibet_0,limit=1] {start_interpolation:0,"
					+ "interpolation_duration:30,transformation:" + gibetTransform(0) + "}");
			}
		});
	}

	/** L'accusé dont l'estrade est dressée, ou null : sa sellette porte la marque « vc_sellette ». */
	String accused() {
		return gibetFor;
	}

	private void lowerGibet() {
		if (gibetFor == null) {
			return;
		}
		gibetFor = null;
		int token = ++gibetToken;
		run("data merge entity @e[distance=0..,type=minecraft:item_display,tag=vc_gibet_0,limit=1] {start_interpolation:0,"
			+ "interpolation_duration:25,transformation:" + gibetTransform(4.6) + "}");
		scheduler.accept(28, () -> {
			if (token == gibetToken) {
				run("kill @e[distance=0..,type=minecraft:item_display,tag=vc_gibet]");
			}
		});
	}

	// ------------------------------------------------------------------
	// Outils
	// ------------------------------------------------------------------
	private void run(String cmd) {
		if (level != null) {
			WorldSetup.run(level, cmd);
		}
	}

	/** La taille d'une entité d'affichage : sans elle, le jeu la dessine même hors du champ de vision. */
	private static String size(double width, double height) {
		return "width:" + f(width) + "f,height:" + f(height) + "f";
	}

	private static String item(String model) {
		return Statuettes.item(model);
	}

	private static String f(double d) {
		return String.format(Locale.ROOT, "%.3f", d);
	}

	private static String xyz(double x, double y, double z) {
		return f(x) + " " + f(y) + " " + f(z);
	}

	private static String vec(double x, double y, double z) {
		return "[" + f(x) + "f," + f(y) + "f," + f(z) + "f]";
	}

	private static String quatY(double phi) {
		return "[0f," + f(Math.sin(phi / 2)) + "f,0f," + f(Math.cos(phi / 2)) + "f]";
	}

	private static String transform(String translation, String rotation, String scale) {
		return "{translation:" + translation + ",left_rotation:" + rotation + ",scale:" + scale
			+ ",right_rotation:[0f,0f,0f,1f]}";
	}

	private static String esc(String s) {
		return s.replace("\\", "").replace("\"", "'").replace("\n", "\\n");
	}
}
