package fr.valcombe.client.screen;

import fr.valcombe.client.Ambience;
import fr.valcombe.client.ClientConfig;
import fr.valcombe.client.ValcombeClient;
import fr.valcombe.client.hd.Hd;
import fr.valcombe.client.hd.HdFonts;
import fr.valcombe.client.hd.HdStyle;
import fr.valcombe.client.hd.HdText;

import java.util.List;

/**
 * Réglages du joueur, sur une double page : à gauche ses préférences (gardées sur son PC et par le launcher), à droite
 * les touches de Valcombe telles qu'il les a réglées.
 */
public class PrefsScreen extends BookScreen {
	private static final String[] SIZES = {"normale", "grande", "très grande"};
	private static final List<String[]> KEYS = List.of(
		new String[] {"menu", "Ouvrir ce livre"},
		new String[] {"hand", "Lever ou baisser la main pendant un vote"},
		new String[] {"sign", "Faire un signe au-dessus de ta tête"},
		new String[] {"role", "Revoir ton rôle d'un coup d'œil"},
		new String[] {"voice", "Chuchoter, parler ou crier"});
	private static final String[] NOTES = {
		"Un triangle pour le mal, un rond pour le bien.",
		"Une ambiance en boucle, la nuit seulement.",
		"Quand tu mènes la partie, sur la place.",
		"Dans tous les écrans de Valcombe."};

	public PrefsScreen() {
		super("Préférences");
	}

	@Override
	protected Chapter chapter() {
		return Chapter.AUTRES;
	}

	private int row() {
		return Math.min(38, (bottom - top - HEADING - 16) / NOTES.length);
	}

	@Override
	protected void buildPages() {
		ClientConfig c = ClientConfig.get();
		int y = top + HEADING + 2;
		pref(y, "Mode daltonien", c.daltonien, () -> c.daltonien = !c.daltonien);
		pref(y + row(), "Fond sonore de la nuit", c.ambiance, () -> {
			c.ambiance = !c.ambiance;
			Ambience.refresh();
		});
		pref(y + 2 * row(), "Rôles au-dessus des joueurs", c.rolesAuDessus, () -> c.rolesAuDessus = !c.rolesAuDessus);
		int t = Math.floorMod(c.tailleTexte, 3);
		button(lx, y + 3 * row(), cw, "Taille du texte : " + SIZES[t], () -> {
			c.tailleTexte = (t + 1) % 3;
			c.save();
			HdFonts.forgetFits();
			rebuildSoon();
		});
		link(rx + cw / 2 - 40, bottom - 13, 80, "Retour", go(() -> new MainScreen(true)));
	}

	/** Interrupteur « libellé : oui/non » d'une préférence locale : bascule, enregistre, puis redessine l'écran. */
	private void pref(int y, String label, boolean on, Runnable flip) {
		toggle(lx, y, cw, label, on, () -> {
			flip.run();
			ClientConfig.get().save();
			rebuildSoon();
		});
	}

	@Override
	protected void drawHd(Hd hd) {
		int y = heading(hd, "Préférences", lx) + 2;
		for (int i = 0; i < NOTES.length; i++) {
			hd.text(HdStyle.PETIT, hd.ellipsize(HdStyle.PETIT, NOTES[i], hd.px(cw - 8)), hd.px(lx + 6), hd.px(y + i * row() + 18), Hd.INK_SOFT);
		}
		hd.textCentered(HdStyle.PETIT, "Gardées sur ce PC, retrouvées par le launcher.", hd.px(lx) + hd.px(cw) / 2, hd.px(bottom - 9), Hd.INK_SOFT);
		y = heading(hd, "Touches", rx) + 2;
		int step = Math.min(30, (bottom - 40 - y) / KEYS.size());
		HdStyle st = HdStyle.FORT.size(10.5f);
		for (String[] k : KEYS) {
			// La touche, comme sur un clavier : un petit pavé de papier.
			String name = hd.ellipsize(st, ValcombeClient.keyName(k[0]), hd.px(58));
			int w = Math.max(hd.u(18), hd.width(st, name) + hd.u(10));
			hd.sprite(fr.valcombe.client.hd.HdSprites.BOUTON, hd.px(rx), hd.px(y), w, hd.u(18));
			hd.text(st, name, hd.px(rx) + (w - hd.width(st, name)) / 2, hd.px(y) + (hd.u(17) - hd.lineHeight(st)) / 2, Hd.WINE);
			int tx = hd.px(rx) + Math.max(w, hd.u(26)) + hd.u(6);
			int room = hd.px(rx + cw) - tx;
			int lines = Math.min(2, HdText.lines(hd, HdText.SERRE, k[1], room));
			HdText.paragraph(hd, HdText.SERRE, k[1], tx, hd.px(y) + (hd.u(18) - lines * hd.u(HdText.pas())) / 2, room, Hd.INK, hd.u(HdText.pas()),
				hd.u(2 * HdText.pas() + 4));
			y += step;
		}
		HdText.paragraph(hd, HdStyle.PETIT, "Elles se changent dans Options, Commandes, Touches.", hd.px(rx), hd.px(bottom - 36), hd.px(cw), Hd.INK_SOFT,
			hd.u(10), hd.u(26));
	}
}
