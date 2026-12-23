package fr.valcombe.client.screen;

import com.google.gson.JsonObject;

import com.mojang.blaze3d.platform.InputConstants;

import fr.valcombe.client.ClientState;
import fr.valcombe.client.MapHand;
import fr.valcombe.client.Vignettes;
import fr.valcombe.client.hd.Hd;
import fr.valcombe.client.hd.HdStyle;
import fr.valcombe.client.ui.WaxButton;
import fr.valcombe.mc.SeatCircle;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/**
 * L'atelier carte vu du ciel : le vrai village, la caméra au-dessus (CameraMixin). On glisse une maison ou un trône pour
 * le déplacer, on clique dessus pour le tourner, le changer, le retoucher ou le retirer. En haut, le nombre de joueurs et
 * le style ; en bas, ce qui se pose. Échap : redescendre.
 * <p>
 * Glisser le sol déplace la vue, la molette la rapproche (ou tourne ce qu'on tient), le bouton droit la fait pivoter.
 * <p>
 * Le même écran sert les pieds sur terre : ouvert sur un objet qu'on a devant soi, il ne montre que ses boutons.
 */
public class SkyScreen extends AirScreen {
	private static final Map<String, String> THEMES = Map.of("gothique", "Gothique", "monastere", "Monastère", "port", "Port");

	/** Ce que regarde la caméra, d'où et de quel côté ; gardé d'une ouverture à l'autre dans le même atelier. */
	private static String world;
	private static Vec3 target = Vec3.ZERO;
	private static double distance = 70;
	private static float yaw = 180;
	private static float pitch = 62;
	/** A-t-on déjà déplacé quelque chose ? L'aide ne sert qu'avant. */
	private static boolean learned;

	/** Une case de la rangée du bas : ce qu'on prend, son nom, et son image (un objet du mod, ou une vignette). */
	private record Tile(MapHand.Kind kind, String name, String id, String stamp, ItemStack icon) {
	}

	/** Ouvert sur l'objet qu'on a devant soi : la caméra reste au joueur, sans barre du haut ni rangée du bas. */
	private final boolean near;
	private List<Tile> tiles = List.of();
	/** La rangée du bas montre les modèles du bâtiment choisi. */
	private boolean changing;
	private boolean all;
	private final List<WaxButton> bar = new ArrayList<>();
	private MapHand.Target barFor;

	private MapHand.Target pressed;
	private Vec3 grabbed;
	private double pressX;
	private double pressY;
	private boolean fromStrip;
	private boolean turning;
	/** Nombre de joueurs voulu : envoyé quand on a fini de cliquer. */
	private int seats = -1;
	private long seatsAt;
	/** Le dernier compte connu ou demandé : pendant que le village se rebâtit, la vue ne le dit pas. */
	private int known = 8;

	public SkyScreen() {
		super("Vue du ciel");
		near = false;
	}

	/** Les boutons de cet objet, sans quitter le sol. */
	public SkyScreen(MapHand.Target what) {
		super(what.name());
		near = true;
		MapHand.select(what);
	}

	/** Est-ce l'écran ouvert les pieds sur terre ? */
	public boolean isNear() {
		return near;
	}

	@Override
	int top() {
		return near ? 0 : BAR;
	}

	@Override
	int strip() {
		return near && !changing ? 0 : STRIP;
	}

	@Override
	int tileCount() {
		return tiles.size();
	}

	// ------------------------------------------------------------------
	// La caméra
	// ------------------------------------------------------------------

	public static boolean isOpen() {
		return Minecraft.getInstance().gui.screen() instanceof SkyScreen;
	}

	/** La caméra est-elle au-dessus du village ? */
	public static boolean isAloft() {
		return Minecraft.getInstance().gui.screen() instanceof SkyScreen s && !s.near;
	}

	@Override
	boolean flies() {
		return !near;
	}

	@Override
	public float cameraYaw() {
		return yaw;
	}

	@Override
	public float cameraPitch() {
		return pitch;
	}

	@Override
	public Vec3 cameraAt() {
		return eye();
	}

	public static Vec3 eye() {
		return target.subtract(Vec3.directionFromRotation(pitch, yaw).scale(distance));
	}

	/** La direction sous la souris, ou null si elle est sur un bouton ou une barre. */
	public static Vec3 aim() {
		return Minecraft.getInstance().gui.screen() instanceof SkyScreen s ? s.underMouse() : null;
	}

	/** Le point du sol de la place sous la souris (le plan, pas le relief), pour faire glisser la vue. */
	private Vec3 ground(double x, double y) {
		Vec3 d = direction(x, y);
		return d.y > -0.05 ? null : eye().add(d.scale((target.y - eye().y) / d.y));
	}

	/** Cadre tout le village à la première ouverture dans cet atelier. */
	private void frame(JsonObject d) {
		String here = ClientState.str(d, "monde");
		if (here == null || here.equals(world) || !d.has("place")) {
			return;
		}
		world = here;
		var c = d.getAsJsonArray("place");
		target = new Vec3(c.get(0).getAsInt() + 0.5, c.get(1).getAsInt() + 1, c.get(2).getAsInt() + 0.5);
		double far = 12;
		for (JsonObject m : objects(d, "reperes")) {
			if (!"salle".equals(ClientState.str(m, "type"))) {
				far = Math.max(far, Math.hypot(ClientState.num(m, "x", 0) - target.x, ClientState.num(m, "z", 0) - target.z));
			}
		}
		yaw = 180;
		pitch = 62;
		target = target.add(0, 0, far * 0.4); // la rangée du bas prend plus de place que la barre du haut
		distance = Mth.clamp(far * 2.7, 24, farthest());
	}

	/** Plus loin, le brouillard avalerait le village. */
	private double farthest() {
		return Math.max(48, minecraft.options.getEffectiveRenderDistance() * 16 * 0.85);
	}

	// ------------------------------------------------------------------
	// Ouvrir, fermer
	// ------------------------------------------------------------------

	@Override
	public void added() {
		super.added();
		if (!near) {
			MapHand.select(null);
		}
		MapHand.resume(); // on était descendu retoucher un bâtiment à pied : il revient sur l'Établi
	}

	@Override
	public void removed() {
		super.removed();
		MapHand.letGo();
		MapHand.select(null);
	}

	// ------------------------------------------------------------------
	// Les boutons
	// ------------------------------------------------------------------

	@Override
	protected void build() {
		bar.clear();
		barFor = null;
		JsonObject d = MapWorkshopScreen.data();
		if (d == null || !d.has("monde")) {
			return; // refermé au prochain tick
		}
		if (!near) {
			frame(d);
		}
		if (!MapHand.inWorkshop()) {
			return; // le village se bâtit : on le regarde
		}
		if (near) {
			buildBar();
			buildTiles(d);
			return;
		}
		boolean op = ClientState.bool(d, "operateur");
		boolean made = ClientState.bool(d, "genere");
		int y = 4;
		if (op || !made) {
			button(52, y, 18, "−", () -> players(-1)).key("moins");
			button(92, y, 18, "+", () -> players(1)).key("plus");
		}
		if (made && op) {
			int x = 122;
			for (String t : fr.valcombe.mc.Village.THEMES) {
				button(x, y, 62, THEMES.getOrDefault(t, t), () -> {
					if (!t.equals(theme())) {
						MapHand.village(ClientState.num(MapWorkshopScreen.data(), "trones", 8), t);
					}
				});
				x += 64;
			}
		}
		button(width - 118, y, 52, "Annuler", () -> MapHand.undo(false));
		button(width - 62, y, 58, "Terminé", () -> {
			if (op) {
				send("vc atelier carte enregistrer");
			}
			minecraft.gui.setScreen(new MapWorkshopScreen());
		});
		buildBar();
		buildTiles(d);
	}

	private static String theme() {
		String t = ClientState.str(MapWorkshopScreen.data(), "theme");
		return t == null ? "" : t;
	}

	/** Un joueur de plus ou de moins ; le village n'est rebâti qu'une fois le compte arrêté. */
	private void players(int step) {
		int now = seats >= 0 ? seats : ClientState.num(MapWorkshopScreen.data(), "trones", known);
		seats = SeatCircle.seats(now + step);
		seatsAt = Util.getMillis();
	}

	/** Les boutons de l'objet choisi, à côté de lui. */
	private void buildBar() {
		MapHand.Target t = MapHand.selected();
		if (t == null) {
			changing = false;
			return;
		}
		barFor = t;
		boolean built = t.kind() == MapHand.Kind.BATIMENT;
		if (built || t.kind() == MapHand.Kind.TRONE) {
			act("Tourner", 52, () -> MapHand.turn(t));
		}
		if (built) {
			act("Changer", 52, () -> {
				changing = !changing;
				scroll = 0;
				rebuildSoon();
			});
			act("Modifier", 52, () -> {
				EtabliScreen.open(t.feet(), near);
				if (near) {
					onClose();
				}
			});
		}
		if (t.kind() != MapHand.Kind.CENTRE) {
			act("Retirer", 52, () -> {
				MapHand.remove(t);
				if (near) {
					onClose();
				} else {
					rebuildSoon();
				}
			});
		}
	}

	private void act(String label, int w, Runnable action) {
		bar.add(button(0, 0, w, label, action).key("choisi:" + label));
	}

	/** Garde les boutons au-dessus de l'objet choisi, sans sortir de l'écran. */
	private void placeBar() {
		if (barFor == null || bar.isEmpty()) {
			return;
		}
		int w = -2;
		for (WaxButton b : bar) {
			w += b.getWidth() + 2;
		}
		boolean hidden = MapHand.heldName() != null;
		if (near) {
			// On a l'objet en face de soi : ses boutons au milieu, sans courir après son toit.
			layBar(Math.max(4, (width - w) / 2), height / 2 + 10, !hidden);
			return;
		}
		Vec3 top = new Vec3(barFor.box().getCenter().x, barFor.box().maxY, barFor.box().getCenter().z);
		double[] at = onScreen(top);
		int x = Mth.clamp((int) at[0] - w / 2, 4, Math.max(4, width - w - 4));
		int y = Mth.clamp((int) at[1] - 26, BAR + 4, height - STRIP - 24);
		layBar(x, y, !hidden);
	}

	private void layBar(int x, int y, boolean visible) {
		for (WaxButton b : bar) {
			b.visible = visible;
			b.setX(x);
			b.setY(y);
			x += b.getWidth() + 2;
		}
	}

	private static Tile tool(MapHand.Kind kind, String name, String model) {
		ItemStack s = new ItemStack(Items.STICK);
		s.set(DataComponents.ITEM_MODEL, Identifier.fromNamespaceAndPath("valcombe", "outil_" + model));
		return new Tile(kind, name, null, null, s);
	}

	private void buildTiles(JsonObject d) {
		List<Tile> out = new ArrayList<>();
		String mark = changing && barFor != null ? MapHand.markOf(barFor) : null;
		if (near && mark == null) {
			tiles = out;
			return;
		}
		if (mark == null) {
			out.add(tool(MapHand.Kind.TRONE, "Trône", "trone"));
		}
		List<JsonObject> catalog = objects(d, "catalogue");
		for (String shelf : List.of("perso", "maisons", "place", "decor")) {
			for (JsonObject s : catalog) {
				if (shelf.equals(ClientState.str(s, "categorie")) && (mark == null || mark.equals(ClientState.str(s, "repere")))) {
					out.add(new Tile(MapHand.Kind.STRUCTURE, ClientState.str(s, "nom"), ClientState.str(s, "id"),
						ClientState.str(s, "vignette"), null));
				}
			}
		}
		if (mark == null && !ClientState.bool(d, "genere")) {
			// Une carte bâtie à la main : dire où sont ses maisons, sa salle et sa place.
			out.add(tool(MapHand.Kind.MAISON, "Repère maison", "maison"));
			out.add(tool(MapHand.Kind.SALLE, "Repère salle", "salle"));
			out.add(tool(MapHand.Kind.CENTRE, "Centre", "centre"));
		}
		tiles = out;
		scroll = Mth.clamp(scroll, 0, maxScroll());
		if (mark != null) {
			toggle(width - 154, height - STRIP - 22, 150, mark.equals("maison") ? "Toutes les maisons" : "Tous les mêmes", all, () -> {
				all = !all;
				rebuildSoon();
			});
		}
	}

	/** Le milieu de cette case de la rangée du bas, amenée à l'écran ; null si elle n'y est pas. Pour les tests en jeu. */
	public double[] tile(String name) {
		for (int i = 0; i < tiles.size(); i++) {
			if (tiles.get(i).name().equals(name)) {
				return showTile(i);
			}
		}
		return null;
	}

	// ------------------------------------------------------------------
	// La souris et le clavier
	// ------------------------------------------------------------------

	@Override
	public boolean mouseClicked(MouseButtonEvent e, boolean twice) {
		if (super.mouseClicked(e, twice)) {
			return true;
		}
		MapHand.look(); // la souris a pu bouger depuis la dernière image
		pressX = e.x();
		pressY = e.y();
		pressed = null;
		grabbed = null;
		fromStrip = false;
		if (near && e.button() == InputConstants.MOUSE_BUTTON_RIGHT) {
			onClose();
			return true;
		}
		turning = e.button() == InputConstants.MOUSE_BUTTON_RIGHT;
		if (!MapHand.inWorkshop() || e.button() != InputConstants.MOUSE_BUTTON_LEFT) {
			return true;
		}
		int i = tileAt(e.x(), e.y());
		if (i >= 0) {
			Tile t = tiles.get(i);
			if (changing) {
				MapHand.change(barFor, t.id(), all);
			} else {
				MapHand.take(t.kind(), t.name(), t.id());
				fromStrip = true;
				rebuildSoon();
			}
			return true;
		}
		if (!overWorld(e.x(), e.y())) {
			return true;
		}
		if (MapHand.heldName() != null) {
			drop();
			return true;
		}
		pressed = MapHand.hover();
		if (near && pressed == null) {
			onClose(); // un clic à côté referme
			return true;
		}
		MapHand.select(pressed);
		changing = false;
		if (pressed == null) {
			grabbed = ground(e.x(), e.y());
		}
		rebuildSoon();
		return true;
	}

	/** À chaque image, bouton tenu : ce qu'on glisse suit la souris (l'objet, le sol, ou la vue qui pivote). */
	private void follow() {
		double x = mouseX();
		double y = mouseY();
		if (turning) {
			yaw = Mth.wrapDegrees(yaw + (float) (x - pressX) * 0.6f);
			pitch = Mth.clamp(pitch + (float) (y - pressY) * 0.4f, 25, 89);
			pressX = x;
			pressY = y;
		} else if (pressed != null && MapHand.heldName() == null && Math.hypot(x - pressX, y - pressY) > 3) {
			MapHand.grab(pressed);
			learned = true;
		} else if (grabbed != null) {
			Vec3 now = ground(x, y);
			if (now != null) {
				Vec3 to = target.add(grabbed.subtract(now));
				target = new Vec3(Mth.clamp(to.x, -200, 200), target.y, Mth.clamp(to.z, -200, 200));
			}
		}
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent e) {
		boolean out = super.mouseReleased(e);
		turning = false;
		grabbed = null;
		// Glissé jusqu'au sol : posé en relâchant. Un simple clic sur une case la garde en main jusqu'au clic suivant.
		if (MapHand.heldName() != null && (pressed != null || fromStrip && overWorld(e.x(), e.y()))) {
			drop();
		}
		pressed = null;
		fromStrip = false;
		return out;
	}

	private void drop() {
		MapHand.look();
		MapHand.put();
		learned = true;
		rebuildSoon();
	}

	@Override
	public boolean mouseScrolled(double x, double y, double sx, double sy) {
		if (super.mouseScrolled(x, y, sx, sy)) {
			return true;
		}
		if (y >= height - strip()) {
			scrollBy(-(sy + sx) * TILE);
		} else if (MapHand.heldName() != null) {
			MapHand.turnHeld(sy > 0 ? 1 : -1);
		} else if (!near) {
			distance = Mth.clamp(distance * Math.pow(0.88, sy), 12, farthest());
		}
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent e) {
		if (e.key() == InputConstants.KEY_ESCAPE && (MapHand.heldName() != null || changing)) {
			MapHand.letGo();
			changing = false;
			rebuildSoon();
			return true;
		}
		int letter = e.hasControlDownWithQuirk() ? e.shortcutKey() : 0; // la lettre écrite sur la touche, quel que soit le clavier
		if (e.key() == InputConstants.KEY_BACKSPACE || letter == 'z' || letter == 'y') {
			MapHand.undo(letter == 'y' || e.hasShiftDown() || minecraft.hasShiftDown());
			return true;
		}
		MapHand.Target t = MapHand.selected();
		if (e.key() == InputConstants.KEY_DELETE && t != null && t.kind() != MapHand.Kind.CENTRE) {
			MapHand.remove(t);
			if (near) {
				onClose();
			} else {
				rebuildSoon();
			}
			return true;
		}
		return super.keyPressed(e);
	}

	@Override
	public void tick() {
		super.tick();
		JsonObject shown = MapWorkshopScreen.data();
		if (shown == null || !shown.has("monde")) {
			onClose(); // on a quitté l'atelier, ou il vient de fermer
			return;
		}
		if (MapHand.inWorkshop()) {
			known = ClientState.num(MapWorkshopScreen.data(), "trones", known);
		}
		if (seats >= 0 && Util.getMillis() - seatsAt > 700 && MapHand.inWorkshop()) {
			JsonObject d = MapWorkshopScreen.data();
			if (seats != ClientState.num(d, "trones", 0)) {
				if (ClientState.bool(d, "genere")) {
					MapHand.village(seats, theme());
				} else {
					MapHand.circle(seats);
				}
			}
			seats = -1;
		}
	}

	// ------------------------------------------------------------------
	// Dessin
	// ------------------------------------------------------------------

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		follow();
		placeBar();
		try (Hd hd = Hd.begin(g)) {
			JsonObject d = MapWorkshopScreen.data();
			if (!MapHand.inWorkshop()) {
				message(hd, "Le village se bâtit…", Hd.LIGHT, hd.px(height) / 2);
				return;
			}
			HdStyle st = HdStyle.FORT;
			if (!near) {
				band(hd, 0, hd.px(BAR), true);
				int ty = hd.px(4) + (hd.px(18) - hd.lineHeight(st)) / 2;
				hd.text(st, "Joueurs", hd.px(8), ty, Hd.LIGHT);
				hd.textCentered(st, String.valueOf(seats >= 0 ? seats : ClientState.num(d, "trones", 0)), hd.px(81), ty, Hd.GOLD);
			}
			if (strip() > 0) {
				band(hd, hd.px(height - STRIP), hd.px(height), false);
			}
			eachTile(i -> tile(hd, tiles.get(i), i, tileAt(mouseX, mouseY) == i));
			String said = MapHand.fresh();
			int over = tileAt(mouseX, mouseY);
			int y = hd.px(height - strip()) - hd.u(18);
			if (said != null) {
				message(hd, said, MapHand.freshIsError() ? 0xFFFF7A6A : Hd.LIGHT, y);
			} else if (over >= 0) {
				message(hd, tiles.get(over).name(), Hd.LIGHT, y); // les noms longs sont coupés dans leur case
			} else if (near) {
				if (!changing && barFor != null) {
					message(hd, barFor.name(), Hd.LIGHT, hd.px(height / 2 + 10) - hd.u(18));
				}
			} else if (!ClientState.bool(d, "jouable")) {
				message(hd, ClientState.str(d, "verdict"), 0xFFFFB07A, y);
			} else if (!learned) {
				message(hd, "Glisse une maison pour la déplacer, clique dessus pour la changer", Hd.LIGHT, y);
			}
			if (!near && ClientState.bool(d, "genere") && ClientState.bool(d, "operateur")) {
				int i = fr.valcombe.mc.Village.THEMES.indexOf(theme());
				hd.frame(hd.px(122 + 64 * i) - hd.u(1), hd.px(4) - hd.u(1), hd.px(62) + hd.u(2), hd.px(18) + hd.u(2), hd.u(1.5), Hd.GOLD);
			}
		}
	}

	private void tile(Hd hd, Tile t, int i, boolean over) {
		tile(hd, i, t.name(), over, false, (x, y, side) -> {
			if (t.icon() == null) {
				Vignettes.draw(hd, "structure:" + t.id(), t.stamp(), x, y, side, side);
			} else {
				item(hd, t.icon(), x, y, side);
			}
		});
	}
}
