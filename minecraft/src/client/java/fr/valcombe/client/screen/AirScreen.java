package fr.valcombe.client.screen;

import fr.valcombe.client.hd.Hd;
import fr.valcombe.client.hd.HdScreen;
import fr.valcombe.client.hd.HdStyle;

import java.util.function.IntConsumer;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import org.joml.Vector3fc;

/**
 * Un écran où l'on travaille dans le vrai monde, la caméra détachée du joueur (CameraMixin) : le village vu du ciel
 * ({@link SkyScreen}), un bâtiment sur l'Établi ({@link EtabliScreen}). Il sait où tombe la souris dans le monde, et
 * dessine la barre du haut, la rangée de cases du bas et le message au-dessus d'elle.
 */
public abstract class AirScreen extends HdScreen {
	static final int BAR = 26;
	static final int STRIP = 62;
	static final int TILE = 72;

	/** Défilement de la rangée du bas. */
	double scroll;

	AirScreen(String title) {
		super(title);
	}

	/** L'écran ouvert, s'il tient la caméra ; null sinon. */
	public static AirScreen flying() {
		return Minecraft.getInstance().gui.screen() instanceof AirScreen s && s.flies() ? s : null;
	}

	/** Tient-il la caméra ? */
	boolean flies() {
		return true;
	}

	public abstract Vec3 cameraAt();

	public abstract float cameraYaw();

	public abstract float cameraPitch();

	/** Combien de cases dans la rangée du bas. */
	abstract int tileCount();

	int top() {
		return BAR;
	}

	int strip() {
		return STRIP;
	}

	@Override
	protected int[] panelSize() {
		return new int[] {width, height};
	}

	@Override
	public boolean showsReplies() {
		return false; // la réponse s'affiche au-dessus de la rangée du bas
	}

	@Override
	public void added() {
		super.added();
		if (!Minecraft.getInstance().gui.hud.isHidden()) {
			Minecraft.getInstance().gui.hud.toggle(); // la barre d'objets n'a rien à faire dans le ciel
		}
	}

	@Override
	public void removed() {
		super.removed();
		if (Minecraft.getInstance().gui.hud.isHidden()) {
			Minecraft.getInstance().gui.hud.toggle();
		}
	}

	// ------------------------------------------------------------------
	// La souris dans le monde
	// ------------------------------------------------------------------

	double mouseX() {
		return minecraft.mouseHandler.xpos() * width / minecraft.getWindow().getScreenWidth();
	}

	double mouseY() {
		return minecraft.mouseHandler.ypos() * height / minecraft.getWindow().getScreenHeight();
	}

	/** La direction sous la souris, ou null si elle est sur un bouton ou une barre. */
	Vec3 underMouse() {
		double x = mouseX();
		double y = mouseY();
		return overWorld(x, y) ? direction(x, y) : null;
	}

	Vec3 direction(double x, double y) {
		Camera c = minecraft.gameRenderer.mainCamera();
		double t = Math.tan(Math.toRadians(c.getFov()) / 2);
		double up = (1 - 2 * y / height) * t;
		double left = (1 - 2 * x / width) * t * width / height;
		return vec(c.forwardVector()).add(vec(c.upVector()).scale(up)).add(vec(c.leftVector()).scale(left)).normalize();
	}

	private static Vec3 vec(Vector3fc v) {
		return new Vec3(v.x(), v.y(), v.z());
	}

	/** Où ce point du monde tombe à l'écran, en unités d'interface ; pour les tests en jeu aussi. */
	public double[] onScreen(Vec3 at) {
		Vec3 p = minecraft.gameRenderer.projectPointToScreen(at);
		return new double[] {(p.x + 1) / 2 * width, (1 - p.y) / 2 * height};
	}

	boolean overWorld(double x, double y) {
		return y > top() && y < height - strip() && getChildAt(x, y).isEmpty();
	}

	// ------------------------------------------------------------------
	// La rangée du bas
	// ------------------------------------------------------------------

	double maxScroll() {
		return Math.max(0, tileCount() * TILE + 6 - width);
	}

	void scrollBy(double d) {
		scroll = Mth.clamp(scroll + d, 0, maxScroll());
	}

	int tileAt(double x, double y) {
		int i = (int) Math.floor((x + scroll - 4) / TILE);
		return y < height - strip() || i < 0 || i >= tileCount() ? -1 : i;
	}

	/** Le milieu de cette case, amenée à l'écran. */
	double[] showTile(int i) {
		scroll = Mth.clamp(i * TILE - width / 2.0, 0, maxScroll());
		return new double[] {4 + i * TILE + TILE / 2.0 - scroll, height - STRIP / 2.0};
	}

	/** Appelle draw pour chaque case visible. */
	void eachTile(IntConsumer draw) {
		for (int i = 0; i < tileCount(); i++) {
			double x = 4 + i * TILE - scroll;
			if (x > -TILE && x < width) {
				draw.accept(i);
			}
		}
	}

	/** Dessine l'image d'une case, dans ce carré. */
	interface Icon {
		void draw(int x, int y, int side);
	}

	void tile(Hd hd, int i, String name, boolean over, boolean on, Icon icon) {
		int x = hd.px((int) Math.round(4 + i * TILE - scroll));
		int y = hd.px(height - STRIP + 4);
		int w = hd.px(TILE - 3);
		int h = hd.px(STRIP - 8);
		hd.fill(x, y, x + w, y + h, over ? 0x60D9B45A : 0x30FFFFFF);
		if (over || on) {
			hd.frame(x, y, w, h, Math.max(1, hd.u(1)), Hd.GOLD);
		}
		HdStyle st = HdStyle.PETIT;
		int text = hd.lineHeight(st) + hd.u(1);
		int side = h - text - hd.u(2);
		icon.draw(x + (w - side) / 2, y + hd.u(2), side);
		hd.textCentered(st, hd.ellipsize(st, name, w - hd.u(2)), x + w / 2, y + h - text, Hd.LIGHT);
	}

	static void item(Hd hd, ItemStack s, int x, int y, int side) {
		var g = hd.graphics();
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		g.pose().scale(side / 16f, side / 16f);
		g.fakeItem(s, 0, 0);
		g.pose().popMatrix();
	}

	static void band(Hd hd, int y0, int y1, boolean top) {
		int w = hd.screenWidth();
		hd.fill(0, y0, w, y1, 0xF61E1216);
		int t = Math.max(1, hd.u(0.75));
		hd.fill(0, top ? y1 - t : y0, w, top ? y1 : y0 + t, 0xFFD9B45A);
	}

	void message(Hd hd, String text, int color, int y) {
		HdStyle st = HdStyle.FORT;
		String t = hd.ellipsize(st, text == null ? "" : text, hd.px(width) - hd.u(30));
		int w = hd.width(st, t) + hd.u(14);
		int x = (hd.px(width) - w) / 2;
		hd.fill(x, y - hd.u(2), x + w, y + hd.lineHeight(st) + hd.u(1), 0xB01E1216);
		hd.text(st, t, x + hd.u(7), y, color);
	}
}
