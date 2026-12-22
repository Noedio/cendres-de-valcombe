package fr.valcombe.client.screen;

import com.google.gson.JsonObject;

import fr.valcombe.client.ClientState;
import fr.valcombe.client.hd.Hd;
import fr.valcombe.client.hd.HdScreen;
import fr.valcombe.client.hd.HdStyle;

/** Clic droit sur un joueur, de jour : l'accuser, lui parler ou le noter, sans passer par le menu. */
public class PlayerScreen extends HdScreen {
	private static final int ROW = 24;
	private final String name;

	public PlayerScreen(String name) {
		super(name);
		this.name = name;
	}

	/** De jour, entre deux joueurs assis à la même partie. */
	public static boolean offeredFor(String name) {
		JsonObject v = ClientState.view();
		return "DAY".equals(ClientState.phase()) && !ClientState.bool(v, "dayOver") && ClientState.num(v, "mySeat", -1) >= 0
			&& seat(v, name) != null;
	}

	private static JsonObject seat(JsonObject v, String name) {
		for (JsonObject s : objects(v, "seats")) {
			if (name.equals(ClientState.str(s, "name"))) {
				return s;
			}
		}
		return null;
	}

	/** Accuser ce joueur est possible maintenant. */
	private boolean canAccuse(JsonObject v) {
		JsonObject s = seat(v, name);
		return s != null && ClientState.bool(s, "alive") && ClientState.bool(v, "nominationsOpen")
			&& ClientState.bool(ClientState.obj(v, "today"), "canNominate") && ClientState.obj(v, "vote") == null;
	}

	private boolean canTalk(JsonObject v) {
		String with = ClientState.str(v, "talkingWith");
		return !name.equals(with) && !ClientState.bool(v, "inCouncil");
	}

	@Override
	protected int[] panelSize() {
		JsonObject v = view();
		int rows = 2 + (canAccuse(v) ? 1 : 0) + (canTalk(v) ? 1 : 0);
		return new int[] {200, 44 + rows * ROW};
	}

	@Override
	protected void build() {
		JsonObject v = view();
		int x = px + 16;
		int w = pw - 32;
		int y = py + 32;
		if (canAccuse(v)) {
			button(x, y, w, "Accuser", () -> {
				send("vc nominer " + name);
				onClose();
			}).primary();
			y += ROW;
		}
		button(x, y, w, "Chuchoter", () -> minecraft.gui.setScreen(new TextInputScreen("Chuchoter à " + name,
			"Seul " + name + " lit ton message ; le village voit que tu lui chuchotes.", () -> new PlayerScreen(name))
			.hint("Ton message…").submit("Chuchoter", t -> "vc chuchoter " + name + " " + t)));
		y += ROW;
		if (canTalk(v)) {
			button(x, y, w, "Parler en privé", () -> {
				send("vc parler " + name);
				onClose();
			});
			y += ROW;
		}
		button(x, y, w, "Noter dans mon carnet", () -> minecraft.gui.setScreen(new NotebookScreen(name)));
	}

	@Override
	protected void drawHd(Hd hd) {
		JsonObject s = seat(view(), name);
		String state = s == null || ClientState.bool(s, "alive") ? "Vivant"
			: ClientState.bool(s, "ghostVote") ? "Mort, garde un dernier vote" : "Mort, a rendu son dernier vote";
		String trust = NotebookScreen.TRUST[NotebookScreen.page(name).trust];
		hd.textCentered(HdStyle.PETIT, "?".equals(trust) ? state : state + " · " + trust, hd.px(px + pw / 2), hd.px(py + 14), Hd.INK_SOFT);
	}
}
