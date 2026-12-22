package fr.valcombe.client.screen;

import com.google.gson.JsonObject;

import fr.valcombe.client.ClientState;
import fr.valcombe.client.hd.Hd;

import java.util.ArrayList;
import java.util.List;

/** Clic droit sur un joueur, de jour : ce que l'on sait de lui à gauche, ce que l'on peut faire à droite. */
public class PlayerScreen extends BookScreen {
	private record Gesture(String icon, String label, String hint, Runnable run) {
	}

	private final String name;

	public PlayerScreen(String name) {
		super(name);
		this.name = name;
	}

	/** De jour, entre deux joueurs assis à la même partie. */
	public static boolean offeredFor(String name) {
		JsonObject v = ClientState.view();
		return "DAY".equals(ClientState.phase()) && !ClientState.bool(v, "dayOver") && ClientState.num(v, "mySeat", -1) >= 0
			&& NotebookScreen.seat(name) != null;
	}

	/** Accuser ce joueur est possible maintenant. */
	private boolean canAccuse(JsonObject v) {
		JsonObject s = NotebookScreen.seat(name);
		return s != null && ClientState.bool(s, "alive") && ClientState.bool(v, "nominationsOpen")
			&& ClientState.bool(ClientState.obj(v, "today"), "canNominate") && ClientState.obj(v, "vote") == null;
	}

	private boolean canTalk(JsonObject v) {
		String with = ClientState.str(v, "talkingWith");
		return !name.equals(with) && !ClientState.bool(v, "inCouncil");
	}

	@Override
	protected Chapter chapter() {
		return null;
	}

	@Override
	protected int[] panelSize() {
		return new int[] {420, 190};
	}

	/** Une commande qui referme le livre : son effet se voit sur la place. */
	private Runnable command(String command) {
		return () -> {
			send(command);
			onClose();
		};
	}

	@Override
	protected void buildPages() {
		JsonObject v = view();
		List<Gesture> out = new ArrayList<>();
		boolean accuse = canAccuse(v);
		if (accuse) {
			out.add(new Gesture("e_epee", "Accuser", "Envoie-le devant le village.", command("vc nominer " + name)));
		}
		out.add(new Gesture("e_serpent", "Chuchoter", "Un mot à son oreille.", go(() -> new TextInputScreen("Chuchoter à " + name,
			"Seul " + name + " lit ton message ; le village voit que tu lui chuchotes.", () -> new PlayerScreen(name))
			.hint("Ton message…").submit("Chuchoter", t -> "vc chuchoter " + name + " " + t))));
		if (canTalk(v)) {
			out.add(new Gesture("commere", "Parler en privé", "Une conversation à l'écart.", command("vc parler " + name)));
		}
		out.add(new Gesture("e_plume", "Noter dans mon carnet", "Tes soupçons, son rôle, ses mots.", go(() -> new NotebookScreen(name))));
		int row = Math.min(34, (bottom - top) / out.size());
		int y = top + (bottom - top - row * out.size()) / 2;
		for (int i = 0; i < out.size(); i++) {
			Gesture g = out.get(i);
			var b = gesture(rx, y + i * row, row, g.icon(), g.label(), g.hint(), g.run());
			if (i == 0 && accuse) {
				b.primary();
			}
		}
	}

	@Override
	protected void drawHd(Hd hd) {
		Dossier.draw(hd, name, lx, top + 2, cw, bottom - top - 2);
	}
}
