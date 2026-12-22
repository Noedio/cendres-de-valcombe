package fr.valcombe.client.screen;

import com.google.gson.JsonObject;

import fr.valcombe.client.ClientState;
import fr.valcombe.client.hd.Hd;
import fr.valcombe.client.hd.HdGlyphs;
import fr.valcombe.client.hd.HdScreen;
import fr.valcombe.client.hd.HdStyle;
import fr.valcombe.client.hd.HdText;

import java.util.ArrayList;
import java.util.List;

/** « Relire le jour » : les dernières annonces publiques, pour réfléchir pendant que les autres sont réveillés. */
public class DayScreen extends HdScreen {
	private static final HdStyle LINE = HdStyle.TEXTE.size(10.5f);
	/** Lignes remontées depuis la plus récente. */
	private int scroll;

	public DayScreen() {
		super("Ce qui s'est dit");
	}

	@Override
	protected int[] panelSize() {
		return new int[] {380, 250};
	}

	@Override
	protected void build() {
		button(px + pw / 2 - 50, py + ph - 26, 100, "Retour", () -> minecraft.gui.setScreen(new MainScreen()));
	}

	private int visible() {
		return Math.max(1, (ph - 54) / HdText.pas());
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double dx, double dy) {
		scroll = Math.max(0, scroll + (int) Math.signum(dy) * 2);
		return true;
	}

	@Override
	protected void drawHd(Hd hd) {
		JsonObject v = view();
		List<String> lines = new ArrayList<>();
		for (String text : strings(v, "feed")) {
			List<String> parts = hd.wrap(LINE, "• " + text, hd.px(pw - 32));
			lines.addAll(parts);
		}
		if (lines.isEmpty()) {
			hd.paragraph(HdStyle.TEXTE, "Rien n'a encore été annoncé.", hd.px(px + 16), hd.px(py + 24), hd.px(pw - 32), Hd.INK);
			return;
		}
		int rows = visible();
		scroll = Math.min(scroll, Math.max(0, lines.size() - rows));
		int first = Math.max(0, lines.size() - rows - scroll);
		int y = py + 20;
		for (int i = first; i < Math.min(lines.size(), first + rows); i++) {
			HdGlyphs.text(hd, LINE, lines.get(i), hd.px(px + 16), hd.px(y), Hd.INK);
			y += HdText.pas();
		}
		if (first > 0) {
			hd.textRight(HdStyle.PETIT, "Molette : plus tôt", hd.px(px + pw - 14), hd.px(py + ph - 22), Hd.INK_SOFT);
		}
	}
}
