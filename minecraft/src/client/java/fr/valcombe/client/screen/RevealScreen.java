package fr.valcombe.client.screen;

import com.google.gson.JsonObject;

import fr.valcombe.client.ClientState;
import fr.valcombe.client.hd.Hd;
import fr.valcombe.client.hd.HdText;
import fr.valcombe.client.hd.HdStyle;
import fr.valcombe.client.hd.HdToken;
import fr.valcombe.client.hd.RingLayout;
import fr.valcombe.client.ui.Theme;
import fr.valcombe.rules.Role;
import fr.valcombe.rules.RoleType;

import java.util.List;

/**
 * La révélation de fin de partie, chez tous : à gauche le camp gagnant, pourquoi, et qui était le Démon ; à droite le
 * cercle des joueurs, chaque jeton retourné sur son vrai rôle (barré s'il est mort, et ce qu'il croyait être s'il se trompait). Elle s'ouvre après la
 * veillée sur la place ; la partie se rejoue sur le cercle en un clic (VigilScreen).
 */
public class RevealScreen extends BookScreen {

	public RevealScreen() {
		super("Fin de la partie");
	}

	private static JsonObject game() {
		return ClientState.obj(view(), "lastGame");
	}

	@Override
	protected Chapter chapter() {
		return null;
	}

	/** Le joueur qui était le Démon, ou null. */
	private static JsonObject demon(JsonObject g) {
		for (JsonObject p : objects(g, "players")) {
			Role r = NotebookScreen.roleOf(ClientState.str(p, "role"));
			if (r != null && r.type == RoleType.DEMON) {
				return p;
			}
		}
		return null;
	}

	/** Haut des gestes de la page de gauche, en unités. */
	private int gesturesTop;

	@Override
	protected void buildPages() {
		JsonObject g = game();
		List<JsonObject> players = g == null ? List.of() : objects(g, "players");
		List<String> names = names(players);
		if (!players.isEmpty()) {
			RingLayout.Result ring = ring(names, top, bottom);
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
		boolean replay = VigilScreen.available(view());
		int row = 24;
		int y = bottom + 2 - 17;
		int w = (cw - 6) / 2;
		link(lx, bottom - 13, w, "Chronique", go(ChronicleScreen::new));
		link(lx + w + 6, bottom - 13, w, "Fermer", this::onClose);
		if (replay) {
			y -= row + 6;
			gesture(lx, y, row + 4, "e_etoile", "Revivre la partie", "Nuit par nuit, avec tous les secrets.", go(VigilScreen::new)).primary();
		}
		gesturesTop = y;
	}

	@Override
	protected void drawHd(Hd hd) {
		JsonObject g = game();
		int cx = hd.px(lx) + hd.px(cw) / 2;
		if (g == null) {
			hd.textCentered(HdStyle.TEXTE, "La partie est terminée.", cx, hd.px(top + 6), Hd.INK);
			return;
		}
		String winner = ClientState.str(g, "winner");
		String title = "GOOD".equals(winner) ? "Le bien l'emporte" : "EVIL".equals(winner) ? "Le mal l'emporte" : "Partie terminée";
		HdStyle big = HdStyle.TITRE.size(15);
		hd.textCentered(big, hd.ellipsize(big, title, hd.px(cw)), cx, hd.px(top - 2), "EVIL".equals(winner) ? Theme.EVIL : "GOOD".equals(winner) ? Theme.GOOD : Hd.WINE);
		hd.separator(hd.px(lx + 10), hd.px(top + 20), hd.px(cw - 20));
		String reason = ClientState.str(g, "reason");
		int day = ClientState.num(g, "day", 0);
		String line = (reason == null ? "" : reason) + (day > 0 ? "\nAu jour " + day + "." : "");
		int y = hd.px(top + 26);
		for (String l : hd.wrap(HdStyle.TEXTE, line.strip(), hd.px(cw))) {
			hd.textCentered(HdStyle.TEXTE, l, cx, y, Hd.INK);
			y += hd.u(HdText.pas() + 2);
		}
		JsonObject demon = demon(g);
		int from = y / hd.scale() + 4;
		int h = Math.min(150, gesturesTop - 22 - from);
		if (demon != null && h >= 36) {
			plate(hd, NotebookScreen.roleOf(ClientState.str(demon, "role")), ClientState.str(demon, "roleName") + " : " + ClientState.str(demon, "name"),
				lx, from + Math.max(0, (gesturesTop - 22 - from - h) / 2), h);
		}
	}
}
