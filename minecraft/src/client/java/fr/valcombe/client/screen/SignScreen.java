package fr.valcombe.client.screen;

import com.mojang.blaze3d.platform.InputConstants;

import fr.valcombe.client.hd.Hd;
import fr.valcombe.client.hd.HdGlyphButton;
import fr.valcombe.client.hd.HdScreen;
import fr.valcombe.client.hd.HdSprites;
import fr.valcombe.client.hd.HdStyle;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.KeyEvent;

/**
 * Signes rapides (touche G) : une roue de six signes autour du viseur, sans cacher la place. Un clic, ou un chiffre de 1
 * à 6, et le symbole s'affiche quelques secondes au-dessus de la tête.
 */
public class SignScreen extends HdScreen {
	private static final String[][] SIGNS = {
		{"✔ Oui", "oui"}, {"? Question", "question"}, {"✋ D'accord", "accord"},
		{"… Je réfléchis", "reflexion"}, {"! Attention", "attention"}, {"✘ Non", "non"},
	};
	/** Place de chaque signe autour du centre, en unités : le tour se lit dans le sens des aiguilles d'une montre. */
	private static final int[][] AT = {{60, -40}, {84, 0}, {60, 40}, {-60, 40}, {-84, 0}, {-60, -40}};
	private static final int W = 100;
	private static final int H = 22;

	public SignScreen() {
		super("Faire un signe");
	}

	@Override
	protected int[] panelSize() {
		return new int[] {300, 130};
	}

	@Override
	protected void build() {
		for (int i = 0; i < SIGNS.length; i++) {
			String id = SIGNS[i][1];
			addRenderableWidget(new HdGlyphButton(width / 2 + AT[i][0] - W / 2, height / 2 + AT[i][1] - H / 2, W, H, SIGNS[i][0], () -> sign(id)));
		}
	}

	private void sign(String id) {
		send("vc signe " + id);
		onClose();
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		int n = event.input() - InputConstants.KEY_1;
		if (n >= 0 && n < SIGNS.length) {
			sign(SIGNS[n][1]);
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		try (Hd hd = Hd.begin(g)) {
			// Pas de voile : on reste sur la place. Une ombre douce seulement, sous la roue.
			int d = hd.u(420);
			int cx = hd.px(width) / 2;
			int cy = hd.px(height) / 2;
			hd.image(HdSprites.LUEUR, cx - d / 2, cy - d / 3, d, d * 2 / 3, 0x8C140A0C);
			for (int i = 0; i < SIGNS.length; i++) {
				// Le chiffre qui fait le même signe, du côté extérieur.
				int x = cx + hd.u(AT[i][0]) + (AT[i][0] > 0 ? 1 : -1) * hd.u(W / 2 + 8);
				hd.textCentered(HdStyle.FORT.size(12), String.valueOf(i + 1), x, cy + hd.u(AT[i][1]) - hd.lineHeight(HdStyle.FORT.size(12)) / 2, 0xFFFFE3A0);
			}
		}
	}
}
