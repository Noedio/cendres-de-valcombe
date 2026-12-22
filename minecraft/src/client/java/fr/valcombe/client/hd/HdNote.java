package fr.valcombe.client.hd;

import com.mojang.blaze3d.platform.InputConstants;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.util.Util;

/**
 * Note écrite à même la page : du papier réglé, sans cadre, où le texte passe à la ligne. Même saisie que HdTextField
 * (sélection, presse-papiers, texte gardé d'une reconstruction à l'autre), plus les flèches haut et bas.
 */
public class HdNote extends HdTextField {
	/** Interligne, en unités. */
	private static final int PITCH = 13;

	public HdNote(int x, int y, int w, int h, String narration) {
		super(x, y, w, h, narration);
		style(HdStyle.TEXTE.size(10.5f));
	}

	private int pitch(int scale) {
		return Math.max(PITCH * scale, HdFonts.lineHeight(style, scale));
	}

	/** Début de chaque ligne dans le texte ; la coupe se fait après une espace, ou au milieu d'un mot trop long. */
	private List<Integer> starts(int scale) {
		String text = editor.text();
		int room = getWidth() * scale;
		List<Integer> out = new ArrayList<>();
		out.add(0);
		int from = 0;
		int space = -1;
		for (int i = 0; i < text.length(); i++) {
			if (text.charAt(i) == ' ') {
				space = i;
				continue;
			}
			if (i > from && HdFonts.width(style, scale, text.substring(from, i + 1)) > room) {
				from = space >= from ? space + 1 : i;
				space = -1;
				out.add(from);
			}
		}
		return out;
	}

	private static int lineOf(List<Integer> starts, int position) {
		int line = 0;
		while (line + 1 < starts.size() && starts.get(line + 1) <= position) {
			line++;
		}
		return line;
	}

	private String line(List<Integer> starts, int i) {
		return editor.text().substring(starts.get(i), i + 1 < starts.size() ? starts.get(i + 1) : editor.text().length());
	}

	/** Lignes visibles, et première ligne montrée : celle du curseur reste toujours en vue. */
	private int rows(int scale) {
		return Math.max(1, getHeight() * scale / pitch(scale));
	}

	private int first(List<Integer> starts, int scale) {
		int cursor = isFocused() ? lineOf(starts, editor.cursor()) : 0;
		return Math.max(0, cursor - rows(scale) + 1);
	}

	private int indexOn(List<Integer> starts, int line, double x, int scale) {
		int i = Math.max(0, Math.min(starts.size() - 1, line));
		int at = starts.get(i) + HdFonts.indexAt(style, scale, line(starts, i), x);
		// La fin d'une ligne coupée est le début de la suivante : on s'arrête avant son espace.
		return i + 1 < starts.size() ? Math.min(at, starts.get(i + 1) - 1) : at;
	}

	@Override
	protected int indexAtMouse(double mx, double my) {
		int scale = Hd.guiScale();
		List<Integer> starts = starts(scale);
		int line = first(starts, scale) + (int) Math.floor((my - getY()) * scale / pitch(scale));
		return indexOn(starts, line, (mx - getX()) * scale, scale);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		int code = event.input();
		if (editable() && (code == InputConstants.KEY_UP || code == InputConstants.KEY_DOWN)) {
			int scale = Hd.guiScale();
			List<Integer> starts = starts(scale);
			int line = lineOf(starts, editor.cursor());
			int to = line + (code == InputConstants.KEY_UP ? -1 : 1);
			if (to >= 0 && to < starts.size()) {
				double x = HdFonts.width(style, scale, editor.text().substring(starts.get(line), editor.cursor()));
				editor.moveTo(indexOn(starts, to, x, scale), event.hasShiftDown());
				remember();
				blinkFrom = Util.getMillis();
			}
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	protected void extractWidgetRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		try (Hd hd = Hd.begin(g)) {
			int scale = hd.scale();
			int x = hd.px(getX());
			int y = hd.px(getY());
			int w = hd.px(getWidth());
			int pitch = pitch(scale);
			int rows = rows(scale);
			int lh = hd.lineHeight(style);
			int rule = Math.max(1, hd.u(0.5));
			if (isFocused() || isHovered()) {
				hd.sprite(HdSprites.LAVIS, x - hd.u(5), y - hd.u(4), w + hd.u(10), rows * pitch + hd.u(8), isFocused() ? 0x70FFFBEA : 0x40FFFBEA);
			}
			for (int i = 1; i <= rows; i++) {
				hd.fill(x, y + i * pitch - rule, x + w, y + i * pitch, isFocused() ? 0x907A3E30 : 0x557A3E30);
			}
			String text = editor.text();
			if (text.isEmpty() && !isFocused()) {
				hd.text(style, hd.ellipsize(style, hint, w), x, y + (pitch - lh) / 2, 0xFF7D6751);
				return;
			}
			List<Integer> starts = starts(scale);
			int first = first(starts, scale);
			for (int i = first; i < Math.min(starts.size(), first + rows); i++) {
				int from = starts.get(i);
				String line = line(starts, i);
				int ty = y + (i - first) * pitch + (pitch - lh) / 2;
				int a = Math.max(0, Math.min(line.length(), editor.selectionStart() - from));
				int b = Math.max(0, Math.min(line.length(), editor.selectionEnd() - from));
				if (editor.hasSelection() && b > a) {
					hd.fill(x + hd.width(style, line.substring(0, a)), ty, x + hd.width(style, line.substring(0, b)), ty + lh, Hd.TEXT_SELECTION);
				}
				boolean cut = i == first + rows - 1 && i + 1 < starts.size() && !isFocused();
				hd.text(style, cut ? hd.ellipsize(style, line.stripTrailing() + "…", w) : line, x, ty, Hd.INK);
			}
			if (isFocused() && ((Util.getMillis() - blinkFrom) / 530) % 2 == 0) {
				int line = lineOf(starts, editor.cursor());
				int cx = x + hd.width(style, text.substring(starts.get(line), editor.cursor()));
				int cy = y + (line - first) * pitch + (pitch - lh) / 2;
				hd.fill(cx, cy + hd.u(1), cx + Math.max(1, hd.u(0.75)), cy + lh - hd.u(1), Hd.WINE);
			}
		}
	}
}
