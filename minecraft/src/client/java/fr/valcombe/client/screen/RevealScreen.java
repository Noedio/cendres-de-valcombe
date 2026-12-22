package fr.valcombe.client.screen;

import com.google.gson.JsonObject;

import fr.valcombe.client.ClientState;
import fr.valcombe.client.hd.Hd;
import fr.valcombe.client.hd.HdScreen;
import fr.valcombe.client.hd.HdStyle;
import fr.valcombe.client.hd.HdToken;
import fr.valcombe.client.hd.RingLayout;
import fr.valcombe.client.hd.SeatRing;

import java.util.ArrayList;
import java.util.List;

/**
 * La révélation de fin de partie, chez tous : le camp gagnant et pourquoi, puis le cercle des joueurs, chaque jeton
 * retourné sur son vrai rôle (barré s'il est mort, et ce qu'il croyait être s'il se trompait). Elle s'ouvre après la
 * veillée sur la place ; la partie se rejoue sur le cercle en un clic (VigilScreen).
 */
public class RevealScreen extends HdScreen {
	private static final int HEAD = 54;

	public RevealScreen() {
		super("Fin de la partie");
	}

	private static JsonObject game() {
		return ClientState.obj(view(), "lastGame");
	}

	@Override
	protected int[] panelSize() {
		return new int[] {440, 300};
	}

	@Override
	protected void build() {
		JsonObject g = game();
		List<JsonObject> players = g == null ? List.of() : objects(g, "players");
		List<String> names = new ArrayList<>();
		for (JsonObject p : players) {
			String n = ClientState.str(p, "name");
			names.add(n == null ? "" : n);
		}
		if (!players.isEmpty()) {
			RingLayout.Result ring = SeatRing.layout(names,
				SeatRing.spec(px + 8, py + HEAD, pw - 16, ph - HEAD - 34).tokens(30, 16));
			for (int i = 0; i < players.size(); i++) {
				JsonObject p = players.get(i);
				boolean alive = ClientState.bool(p, "alive");
				String role = ClientState.str(p, "roleName");
				String believed = ClientState.str(p, "believed");
				String team = ClientState.str(p, "team");
				String tip = names.get(i) + " : " + role + ("GOOD".equals(team) ? ", camp du bien" : ", camp du mal")
					+ (believed != null ? " (se croyait " + believed + ")" : "")
					+ (ClientState.bool(p, "traveller") ? ", voyageur" : "") + (alive ? "" : ", mort");
				token(new HdToken(ring.seats().get(i).cx(), ring.seats().get(i).cy(), ring.size(), names.get(i),
					ClientState.str(p, "role"), team, alive, false, null).seat(ring.seats().get(i)).tooltip(tip));
			}
		}
		int by = py + ph - 26;
		int left = px + pw / 2 - 186;
		if (VigilScreen.available(view())) {
			button(left, by, 120, "Revivre la partie", () -> minecraft.gui.setScreen(new VigilScreen())).primary();
		} else {
			left -= 62; // deux boutons seulement : ils restent au milieu
		}
		button(left + 124, by, 120, "Chronique", () -> minecraft.gui.setScreen(new ChronicleScreen()));
		button(left + 248, by, 120, "Fermer", this::onClose);
	}

	@Override
	protected void drawHd(Hd hd) {
		JsonObject g = game();
		if (g == null) {
			hd.textCentered(HdStyle.TEXTE, "La partie est terminée.", hd.px(px + pw / 2), hd.px(py + 20), Hd.INK);
			return;
		}
		String winner = ClientState.str(g, "winner");
		String title = "GOOD".equals(winner) ? "Victoire du bien" : "EVIL".equals(winner) ? "Victoire du mal" : "Partie terminée";
		int color = "EVIL".equals(winner) ? Hd.WINE : Hd.BRONZE_INK;
		HdStyle big = HdStyle.GRAND_TITRE;
		hd.textCentered(big, title, hd.px(px + pw / 2), hd.px(py + 8), color);
		String reason = ClientState.str(g, "reason");
		int day = (int) ClientState.num(g, "day", 0);
		String line = (reason == null ? "" : reason) + (day > 0 ? (reason == null || reason.isEmpty() ? "" : " ") + "Au jour " + day + "." : "");
		int y = hd.px(py + 8) + hd.lineHeight(big) + hd.u(2);
		int width = hd.px(pw - 40);
		for (String l : hd.wrap(HdStyle.TEXTE, line, width)) {
			hd.textCentered(HdStyle.TEXTE, l, hd.px(px + pw / 2), y, Hd.INK);
			y += hd.lineHeight(HdStyle.TEXTE);
		}
	}
}
