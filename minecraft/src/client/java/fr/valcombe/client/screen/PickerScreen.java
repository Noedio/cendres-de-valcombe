package fr.valcombe.client.screen;

import com.google.gson.JsonObject;

import fr.valcombe.client.ClientState;
import fr.valcombe.client.hd.Hd;
import fr.valcombe.client.hd.HdStyle;
import fr.valcombe.client.hd.HdText;
import fr.valcombe.client.hd.HdToken;
import fr.valcombe.client.hd.RingLayout;
import fr.valcombe.client.ui.Theme;

import java.util.List;

/**
 * Choisir un joueur vivant du cercle (accuser, chuchoter, parler, tirer). Page de droite, le cercle ; page de gauche, ce
 * que l'on sait de celui que l'on vise, ou ce que fait le geste tant qu'on ne vise personne.
 */
public class PickerScreen extends BookScreen {
	private final String commandPrefix;
	/** Le dernier joueur visé : sa page reste ouverte quand la souris le quitte. */
	private String aimed;

	public PickerScreen(String title, String commandPrefix) {
		super(title);
		this.commandPrefix = commandPrefix;
	}

	@Override
	protected Chapter chapter() {
		return Chapter.PARTIE;
	}

	/** L'emblème du geste, et ce qu'il fait. */
	private String[] purpose() {
		int defense = ClientState.num(ClientState.obj(view(), "settings"), "defenseSeconds", 0);
		int need = ClientState.num(ClientState.obj(view(), "today"), "threshold", 0);
		return switch (commandPrefix.strip()) {
			case "vc nominer" -> new String[] {"e_epee", "Tu l'envoies devant le village. " + (defense > 0 ? "Il se défend, puis tout" : "Tout")
				+ " le monde vote"
				+ (need > 0 ? " : il faut " + need + " voix pour l'exécuter." : ".") + " Tu n'accuses qu'une fois par jour."};
			case "vc chuchoter" -> new String[] {"e_serpent", "Lui seul lit ton message. Le village voit pourtant que vous chuchotez."};
			case "vc parler" -> new String[] {"commere", "Vous partez discuter à l'écart du village, s'il accepte."};
			case "vc tirer" -> new String[] {"arbaletrier", "Un seul carreau pour toute la partie. S'il touche le Démon, le Démon meurt."};
			case "vc donnerparole" -> new String[] {"e_coeur", "Un mort retrouve sa voix au Conseil, ou la perd de nouveau."};
			default -> new String[] {"e_etoile", "Clique un joueur du cercle."};
		};
	}

	@Override
	protected void buildPages() {
		List<JsonObject> seats = objects(view(), "seats");
		List<String> names = names(seats);
		// Rendre la parole vise un mort ; tout le reste, un vivant.
		boolean dead = commandPrefix.startsWith("vc donnerparole");
		RingLayout.Result ring = ring(names, top, bottom);
		for (int i = 0; i < seats.size(); i++) {
			String name = names.get(i);
			boolean alive = ClientState.bool(seats.get(i), "alive");
			RingLayout.Seat seat = ring.seats().get(i);
			token(new HdToken(seat.cx(), seat.cy(), ring.size(), name, null, null, alive, false, alive || dead ? () -> pick(name) : null)
				.seat(seat));
		}
		link(lx + cw / 2 - 40, bottom - 13, 80, "Retour", go(MainScreen::new));
	}

	private void pick(String name) {
		if (commandPrefix.startsWith("vc chuchoter")) {
			// Le message s'écrit dans une boîte de saisie, adressé au joueur choisi.
			minecraft.gui.setScreen(new TextInputScreen("Chuchoter à " + name,
				"Seul " + name + " lit ton message ; le village voit que tu lui chuchotes.",
				() -> new PickerScreen(getTitle().getString(), commandPrefix))
				.hint("Ton message…").submit("Chuchoter", t -> commandPrefix + name + " " + t));
			return;
		}
		send(commandPrefix + name);
		onClose();
	}

	@Override
	protected void drawHd(Hd hd) {
		for (var child : children()) {
			if (child instanceof HdToken t && t.isHoveredOrFocused()) {
				aimed = t.getMessage().getString();
			}
		}
		int y = heading(hd, getTitle().getString(), lx) + 4;
		if (aimed != null && NotebookScreen.seat(aimed) != null) {
			Dossier.draw(hd, aimed, lx, y, cw, bottom - 18 - y);
			return;
		}
		String[] purpose = purpose();
		int d = hd.px(Math.min(64, (bottom - y) / 3));
		int cx = hd.px(lx) + hd.px(cw) / 2;
		hd.image(Theme.tex("token_neutral"), cx - d / 2, hd.px(y + 4), d, d, -1);
		int s = d * 22 / 32;
		hd.image(Theme.tex("roles/" + purpose[0]), cx - s / 2, hd.px(y + 4) + (d - s) / 2, s, s, -1);
		int ty = hd.px(y + 12) + d;
		for (String l : hd.wrap(HdStyle.TEXTE, purpose[1], hd.px(cw - 8))) {
			hd.textCentered(HdStyle.TEXTE, l, cx, ty, Hd.INK);
			ty += hd.u(HdText.pas() + 2);
		}
	}
}
