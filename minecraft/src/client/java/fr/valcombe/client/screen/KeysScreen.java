package fr.valcombe.client.screen;

import fr.valcombe.client.ValcombeClient;
import fr.valcombe.client.hd.Hd;
import fr.valcombe.client.hd.HdScreen;
import fr.valcombe.client.hd.HdStyle;

import java.util.List;

/**
 * Les touches de Valcombe, telles que le joueur les a réglées (Options, Commandes, Touches) : ce
 * que fait chacune, en une ligne. Ouvert du menu J (« Touches »).
 */
public class KeysScreen extends HdScreen {
	private record Key(String id, String what) {
	}

	private static final List<Key> KEYS = List.of(
		new Key("menu", "Le menu : ton rôle, le village, les actions, l'Atelier."),
		new Key("hand", "Lever ou baisser la main pendant un vote (la plume aussi)."),
		new Key("sign", "Un signe au-dessus de ta tête (oui, non, attention…)."),
		new Key("role", "Ta fiche de rôle, d'un coup d'œil."),
		new Key("voice", "Ta voix : chuchoter, parler ou crier."));

	public KeysScreen() {
		super("Touches");
	}

	@Override
	protected int[] panelSize() {
		return new int[] {340, 70 + KEYS.size() * 28};
	}

	@Override
	protected void build() {
		button(px + pw / 2 - 50, py + ph - 26, 100, "Retour", this::onClose);
	}

	@Override
	protected void drawHd(Hd hd) {
		int y = py + 12;
		for (Key k : KEYS) {
			String name = ValcombeClient.keyName(k.id());
			hd.text(HdStyle.FORT, hd.ellipsize(HdStyle.FORT, name, hd.px(70)), hd.px(px + 14), hd.px(y), Hd.WINE);
			hd.paragraph(HdStyle.TEXTE, k.what(), hd.px(px + 90), hd.px(y), hd.px(pw - 104), Hd.INK, hd.px(27));
			y += 28;
		}
		hd.paragraph(HdStyle.PETIT, "Pour les changer : Options, Commandes, Touches, catégorie « Les Cendres de Valcombe ».", hd.px(px + 14), hd.px(y + 2),
			hd.px(pw - 28), Hd.INK_SOFT);
	}

	@Override
	public void onClose() {
		minecraft.gui.setScreen(new MainScreen());
	}
}
