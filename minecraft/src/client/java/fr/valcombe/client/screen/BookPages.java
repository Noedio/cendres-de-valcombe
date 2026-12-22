package fr.valcombe.client.screen;

import com.mojang.blaze3d.platform.InputConstants;

import fr.valcombe.client.hd.BookButton;
import fr.valcombe.client.hd.Hd;
import fr.valcombe.client.hd.HdFonts;
import fr.valcombe.client.hd.HdGlyphs;
import fr.valcombe.client.hd.HdStyle;
import fr.valcombe.client.hd.HdText;
import fr.valcombe.client.ui.Theme;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.input.KeyEvent;

/**
 * Un récit qui coule d'une page à l'autre, comme dans un livre : pas d'ascenseur, on tourne les pages (molette, flèches,
 * coins du bas). Les titres ne restent jamais seuls en bas d'une page.
 */
public abstract class BookPages extends BookScreen {
	private static final HdStyle HEAD = HdStyle.SECTION.size(10.5f);

	/** Un paragraphe du récit : un titre, ou une phrase dans sa couleur. */
	protected record Paragraph(String text, int color, boolean heading) {
	}

	private record Line(String text, int color, boolean heading, boolean first) {
	}

	private final List<List<Line>> pages = new ArrayList<>();
	/** Double page ouverte ; -1 : la dernière (récit en cours). */
	protected int spread;

	protected BookPages(String title) {
		super(title);
	}

	/** Le récit, dans l'ordre. */
	protected abstract List<Paragraph> story();

	/** Ce qu'on lit quand il n'y a rien à raconter. */
	protected abstract String nothing();

	/** Bouton de sortie en bas de la page de gauche, ou null : les signets suffisent. */
	protected Runnable back() {
		return null;
	}

	private int spreads() {
		return Math.max(1, (pages.size() + 1) / 2);
	}

	@Override
	protected void buildPages() {
		pages.clear();
		int scale = Hd.guiScale();
		int row = HdText.pas();
		// La première page porte le titre du chapitre ; toutes gardent une rangée en bas pour les coins et le numéro.
		int height = bottom - 16 - top;
		List<Line> page = new ArrayList<>();
		int room = height - HEADING;
		for (Paragraph p : story()) {
			List<String> parts = HdFonts.wrap(p.heading() ? HEAD : HdText.SERRE, scale, p.text(), (cw - (p.heading() ? 0 : 7)) * scale);
			int need = p.heading() ? row + 7 : row * Math.min(2, parts.size());
			if (room < (p.heading() ? need + 2 * row : need) && !page.isEmpty()) {
				pages.add(page);
				page = new ArrayList<>();
				room = height;
			}
			for (int i = 0; i < parts.size(); i++) {
				int h = p.heading() ? row + 7 : row;
				if (room < h && !page.isEmpty()) {
					pages.add(page);
					page = new ArrayList<>();
					room = height;
				}
				page.add(new Line(parts.get(i), p.color(), p.heading(), i == 0));
				room -= h;
			}
		}
		if (!page.isEmpty()) {
			pages.add(page);
		}
		if (spread < 0 || spread >= spreads()) {
			spread = spreads() - 1;
		}
		if (spread > 0) {
			corner(lx, "‹", "Page précédente", -1);
		}
		if (spread + 1 < spreads()) {
			corner(rx + cw - 24, "›", "Page suivante", 1);
		}
		if (back() != null) {
			link(lx + cw / 2 - 32, bottom - 13, 64, "Retour", back());
		}
	}

	private void corner(int x, String sign, String what, int step) {
		addRenderableWidget(BookButton.link(x, bottom - 13, 24, 15, sign, () -> flip(step))).style(HdStyle.FORT.size(16)).tooltip(what);
	}

	private void flip(int step) {
		int to = spread + step;
		if (to < 0 || to >= spreads()) {
			return;
		}
		spread = to;
		turn(step > 0);
		rebuildSoon();
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double dx, double dy) {
		flip(dy > 0 ? -1 : 1);
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (event.input() == InputConstants.KEY_LEFT || event.input() == InputConstants.KEY_RIGHT) {
			flip(event.input() == InputConstants.KEY_LEFT ? -1 : 1);
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	protected void drawHd(Hd hd) {
		int y = top;
		if (spread == 0) {
			y = heading(hd, getTitle().getString(), lx);
		}
		if (pages.isEmpty()) {
			HdText.paragraph(hd, HdStyle.TEXTE, nothing(), hd.px(lx), hd.px(y + 4), hd.px(cw), Hd.INK_SOFT, hd.u(14));
			return;
		}
		drawPage(hd, 2 * spread, lx, y);
		drawPage(hd, 2 * spread + 1, rx, top);
		if (2 * spread + 1 >= pages.size()) {
			// Page encore blanche : la plume, en filigrane.
			int d = hd.u(70);
			hd.image(Theme.tex("roles/e_plume"), hd.px(rx) + (hd.px(cw) - d) / 2, hd.px(top + (bottom - top) / 2) - d / 2, d, d, 0x24FFFFFF);
		}
		if (back() == null) {
			number(hd, 2 * spread, lx);
		}
		number(hd, 2 * spread + 1, rx);
	}

	private void number(Hd hd, int index, int x) {
		if (index < pages.size() && pages.size() > 1) {
			hd.textCentered(HdStyle.PETIT, String.valueOf(index + 1), hd.px(x) + hd.px(cw) / 2, hd.px(bottom - 11), Hd.INK_SOFT);
		}
	}

	private void drawPage(Hd hd, int index, int x, int y) {
		if (index >= pages.size()) {
			return;
		}
		int row = HdText.pas();
		for (Line l : pages.get(index)) {
			if (l.heading()) {
				hd.text(HEAD, l.text(), hd.px(x), hd.px(y + 3), l.color());
				int line = Math.max(1, hd.u(0.5));
				int ly = hd.px(y + 3) + hd.lineHeight(HEAD);
				hd.fill(hd.px(x), ly, hd.px(x + cw), ly + line, 0x607A3E30);
				y += row + 7;
			} else {
				if (l.first()) {
					hd.disc(hd.px(x) + hd.u(2), hd.px(y) + hd.lineHeight(HdText.SERRE) / 2, Math.max(1, hd.u(1.2)), l.color());
				}
				HdGlyphs.text(hd, HdText.SERRE, l.text(), hd.px(x + 7), hd.px(y), l.color());
				y += row;
			}
		}
	}
}
