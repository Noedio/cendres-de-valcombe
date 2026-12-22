package fr.valcombe.client.hd;

import fr.valcombe.client.ui.Theme;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.Util;

/**
 * Bouton écrit dans le livre : pas de plaque, de l'encre. Trois formes :
 * <ul>
 * <li>{@link #gesture} : une ligne avec un emblème, le geste et ce qu'il fait ;</li>
 * <li>{@link #link} : un petit libellé souligné, pour les actions secondaires ;</li>
 * <li>{@link #ribbon} : un signet de tissu qui dépasse du livre, un par chapitre.</li>
 * </ul>
 * Il hérite de HdButton : action, clavier, narration et tests en jeu restent les mêmes.
 */
public final class BookButton extends HdButton {
	private enum Look {
		GESTURE, LINK, RIBBON
	}

	private static final HdStyle HINT = HdStyle.PETIT.size(8.5f);
	private final Look look;
	private String icon;
	private String hint;
	private int tint;
	private boolean open;
	private boolean chosen;

	private BookButton(Look look, int x, int y, int w, int h, String label, Runnable action) {
		super(x, y, w, h, label, action);
		this.look = look;
	}

	/** Un geste : emblème (textures/gui/roles), libellé, et une explication courte si la ligne est assez haute. */
	public static BookButton gesture(int x, int y, int w, int h, String icon, String label, String hint, Runnable action) {
		BookButton b = new BookButton(Look.GESTURE, x, y, w, h, label, action);
		b.icon = icon;
		b.hint = hint;
		if (hint != null && !b.showsHint()) {
			b.tooltip(hint);
		}
		return b;
	}

	public static BookButton link(int x, int y, int w, int h, String label, Runnable action) {
		BookButton b = new BookButton(Look.LINK, x, y, w, h, label, action);
		b.style(HdStyle.FORT.size(9.5f));
		return b;
	}

	/** Un signet ; open : c'est le chapitre ouvert, il dépasse davantage. */
	public static BookButton ribbon(int x, int y, int w, int h, String label, int tint, boolean open, Runnable action) {
		BookButton b = new BookButton(Look.RIBBON, x, y, w, h, label, action);
		b.style(HdStyle.FORT.size(10));
		b.tint = tint;
		b.open = open;
		return b;
	}

	/** Un geste dont la page est ouverte : sa ligne reste lavée d'ocre. */
	public BookButton chosen(boolean on) {
		this.chosen = on;
		return this;
	}

	/** Un signet dépasse du livre : il tient dans la fenêtre, pas dans le panneau. */
	public boolean isRibbon() {
		return look == Look.RIBBON;
	}

	private boolean showsHint() {
		return hint != null && getHeight() >= 26;
	}

	@Override
	protected void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		try (Hd hd = Hd.begin(g)) {
			int x = hd.px(getX());
			int y = hd.px(getY());
			int w = hd.px(getWidth());
			int h = hd.px(getHeight());
			switch (look) {
				case GESTURE -> gesture(hd, x, y, w, h);
				case LINK -> link(hd, x, y, w, h);
				case RIBBON -> ribbon(hd, x, y, w, h);
			}
		}
	}

	private void gesture(Hd hd, int x, int y, int w, int h) {
		boolean over = active && isHoveredOrFocused();
		boolean urgent = isPrimary() && active;
		int rule = Math.max(1, hd.u(0.4));
		if (urgent) {
			double breath = 0.5 + 0.5 * Math.sin(Util.getMillis() / 420.0);
			hd.sprite(HdSprites.LAVIS, x - hd.u(2), y, w + hd.u(4), h - hd.u(1), over ? 0xFFA82A2C : 0xFF7A2230);
			hd.sprite(HdSprites.LAVIS, x - hd.u(2), y, w + hd.u(4), h - hd.u(1), (int) (breath * 0x20) << 24 | 0xF2A04E);
		} else if (over || chosen) {
			hd.sprite(HdSprites.LAVIS, x - hd.u(2), y, w + hd.u(4), h - hd.u(1), chosen ? 0x66B07C2C : 0x4A8E2A34);
		} else {
			hd.fill(x + h, y + h - rule, x + w, y + h, 0x507A3E30);
		}
		int d = Math.min(h - hd.u(3), hd.u(22));
		int ix = x + hd.u(3);
		int iy = y + (h - hd.u(1) - d) / 2;
		if (icon != null) {
			hd.image(Theme.tex("token_neutral"), ix, iy, d, d, active ? -1 : 0x80FFFFFF);
			int s = d * 22 / 32;
			hd.image(Theme.tex("roles/" + icon), ix + (d - s) / 2, iy + (d - s) / 2, s, s, active ? -1 : 0x80FFFFFF);
		}
		int tx = ix + d + hd.u(5);
		int room = x + w - tx - hd.u(3);
		HdStyle st = labelStyle();
		int ink = !active ? 0xFF8A7B6C : urgent ? Hd.LIGHT : over ? Hd.WINE : Hd.INK;
		String label = hd.ellipsize(st, getMessage().getString(), room);
		if (showsHint()) {
			int lh = hd.lineHeight(st);
			int hh = hd.lineHeight(HINT);
			int top = y + (h - hd.u(1) - lh - hh + hd.u(3)) / 2;
			hd.text(st, label, tx, top, ink);
			hd.text(HINT, hd.ellipsize(HINT, hint, room), tx, top + lh - hd.u(3), urgent ? 0xFFF8E9CF : Hd.INK_SOFT);
		} else {
			hd.textMiddle(st, label, tx, y, h - hd.u(1), ink);
		}
	}

	private void link(Hd hd, int x, int y, int w, int h) {
		boolean over = active && isHoveredOrFocused();
		hd.sprite(HdSprites.LAVIS, x, y, w, h, over ? 0xF07A2230 : active ? 0x3C7A3E30 : 0x1C5B4636);
		HdStyle st = labelStyle();
		String label = HdGlyphs.ellipsize(hd, st, getMessage().getString(), w - hd.u(1));
		HdGlyphs.text(hd, st, label, x + (w - HdGlyphs.width(hd, st, label)) / 2, y + (h - hd.lineHeight(st)) / 2,
			over ? Hd.LIGHT : active ? 0xFF5A1E2A : 0xFF8A7B6C);
	}

	private void ribbon(Hd hd, int x, int y, int w, int h) {
		boolean over = isHoveredOrFocused();
		// Le chapitre ouvert dépasse ; les autres montent un peu sous la souris.
		int drop = open ? 0 : over ? hd.u(2) : hd.u(4);
		int color = open ? tint : shade(tint, over ? 0.9 : 0.66);
		hd.sprite(HdSprites.SIGNET, x, y + drop, w, h - drop, color);
		HdStyle st = labelStyle();
		String label = hd.ellipsize(st, getMessage().getString(), w - hd.u(8));
		int tx = x + (w - hd.width(st, label)) / 2;
		int ty = y + drop + (h - drop - hd.lineHeight(st)) / 2 + hd.u(0.5);
		hd.textShadow(st, label, tx, ty, open || over ? 0xFFFFF6DC : 0xFFE6D8BC, 0xB0140A0C);
	}

	static int shade(int c, double k) {
		return 0xFF000000 | (int) ((c >> 16 & 255) * k) << 16 | (int) ((c >> 8 & 255) * k) << 8 | (int) ((c & 255) * k);
	}
}
