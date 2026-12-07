package fr.valcombe.client.screen;

import com.google.gson.JsonObject;

import fr.valcombe.client.ClientState;
import fr.valcombe.client.hd.Hd;
import fr.valcombe.client.hd.HdScreen;
import fr.valcombe.client.hd.HdStyle;

import java.util.List;

/**
 * Les invités d'un atelier, pour un opérateur : qui peut y construire (mode créatif, WorldEdit) en plus des opérateurs.
 * « Inviter un joueur… » ouvre une boîte de saisie ; « Retirer » (deux clics) lui ferme l'atelier. La liste suit les
 * vues du serveur : une invitation faite ailleurs (tablette, autre opérateur) apparaît ici.
 */
public class GuestsScreen extends HdScreen {
	private static final int ROWS = 7;
	private final String id;
	private final String nom;
	/** Le retrait armé (premier clic), ou null. */
	private String armed;

	public GuestsScreen(String id, String nom) {
		super("Invités de l'atelier");
		this.id = id;
		this.nom = nom;
	}

	@Override
	protected int[] panelSize() {
		return new int[] {300, 230};
	}

	private List<String> guests() {
		for (JsonObject d : WorldsScreen.destinations()) {
			if (id.equals(ClientState.str(d, "id"))) {
				List<String> g = WorldsScreen.guests(d);
				return g == null ? List.of() : g;
			}
		}
		return List.of();
	}

	@Override
	protected void build() {
		List<String> g = guests();
		int y = py + 44;
		for (int i = 0; i < Math.min(g.size(), ROWS); i++) {
			String who = g.get(i);
			boolean ready = who.equals(armed);
			button(px + pw - 104, y, 90, ready ? "Confirmer" : "Retirer", () -> {
				if (!ready) {
					armed = who;
					rebuildSoon();
					return;
				}
				armed = null;
				send("vc atelier retirer " + who + " " + id);
			}).style(HdStyle.PETIT).key("retirer:" + who)
				.tooltip(ready ? "Second clic : " + who + " ne pourra plus construire ici." : "Retirer l'invitation de " + who + ".");
			y += 20;
		}
		button(px + 14, py + ph - 26, 140, "Inviter un joueur…", () -> minecraft.gui.setScreen(new TextInputScreen(
			"Inviter dans l'atelier", "Le nom du joueur qui pourra construire dans « " + nom + " » (mode créatif, WorldEdit).",
			() -> new GuestsScreen(id, nom)).hint("Nom du joueur…").max(16).submit("Inviter",
				who -> "vc atelier inviter " + who.strip().split("\\s+")[0] + " " + id))).primary();
		button(px + pw - 104, py + ph - 26, 90, "Retour", this::onClose);
	}

	@Override
	protected void drawHd(Hd hd) {
		List<String> g = guests();
		hd.text(HdStyle.FORT, hd.ellipsize(HdStyle.FORT, nom, hd.px(pw - 28)), hd.px(px + 14), hd.px(py + 12), Hd.WINE);
		hd.text(HdStyle.PETIT, g.isEmpty() ? "Personne n'est invité : seuls les opérateurs y construisent."
			: g.size() == 1 ? "1 joueur invité à construire." : g.size() + " joueurs invités à construire.",
			hd.px(px + 14), hd.px(py + 26), Hd.INK_SOFT);
		int y = py + 44;
		for (int i = 0; i < Math.min(g.size(), ROWS); i++) {
			hd.text(HdStyle.TEXTE, hd.ellipsize(HdStyle.TEXTE, g.get(i), hd.px(pw - 130)), hd.px(px + 14), hd.px(y + 4), Hd.INK);
			y += 20;
		}
		if (g.size() > ROWS) {
			hd.text(HdStyle.PETIT, "et " + (g.size() - ROWS) + " autres (tablette, page Ateliers).", hd.px(px + 14), hd.px(y + 2), Hd.INK_SOFT);
		}
	}

	@Override
	public void onClose() {
		minecraft.gui.setScreen(new WorldsScreen(id));
	}
}
