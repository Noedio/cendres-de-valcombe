package fr.valcombe.client.screen;

import com.google.gson.JsonObject;

import fr.valcombe.client.ClientState;
import fr.valcombe.client.hd.BookButton;
import fr.valcombe.client.hd.Hd;
import fr.valcombe.client.hd.HdButton;
import fr.valcombe.client.hd.HdFonts;
import fr.valcombe.client.hd.HdStyle;
import fr.valcombe.client.hd.HdText;
import fr.valcombe.client.hd.HdToken;
import fr.valcombe.client.hd.HdTokenArt;
import fr.valcombe.client.hd.RingLayout;
import fr.valcombe.client.hd.SeatRing;
import fr.valcombe.client.ui.Theme;
import fr.valcombe.rules.Role;
import fr.valcombe.rules.Team;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import net.minecraft.client.gui.screens.Screen;

/**
 * Menu J, premier chapitre du livre.
 *
 * <p>Page de gauche : la phase, le portrait et le pouvoir de son rôle, puis trois gestes au plus, ceux du moment de la
 * partie (chuchoter le jour, accuser au Conseil, lever la main au vote). Page de droite : le cercle des joueurs, la
 * dernière annonce et les outils de ceux qui mènent. Le carnet, les rôles et le récit sont les autres chapitres ; « Autres
 * gestes » range ce qui n'est pas du moment.
 */
public class MainScreen extends BookScreen {
	private static final int BIG_COUNT = 3;
	/** Hauteur d'un geste : la plus petite, et celle où son explication tient dessous. */
	private static final int ROW_MIN = 22;
	private static final int ROW_MAX = 30;
	/** Hauteur gardée au-dessus des gestes : phase, portrait et pouvoir. */
	private static final int CARD_MIN = 104;
	private static final HdStyle DENSE = HdText.SERRE;
	/** Le chapitre « Autres gestes » : tout ce qui n'est pas du moment. */
	private final boolean more;
	private int gesturesTop;
	private int toolsTop;
	private int settingsFrom;

	public MainScreen() {
		this(false);
	}

	MainScreen(boolean more) {
		super("Les Cendres de Valcombe");
		this.more = more;
	}

	@Override
	protected Chapter chapter() {
		return more ? Chapter.AUTRES : Chapter.PARTIE;
	}

	private record Action(String label, Runnable run, boolean urgent) {
	}

	@Override
	protected void buildPages() {
		JsonObject v = view();
		if (more) {
			List<Action> left = others(v);
			List<Action> right = settings(v);
			// Rien d'autre à faire en ce moment : les réglages passent à gauche.
			settingsFrom = left.isEmpty() ? lx : rx;
			if (!left.isEmpty()) {
				gestures(left, lx, top + HEADING, bottom - top - HEADING);
			}
			gestures(right, settingsFrom, top + HEADING, bottom - top - HEADING);
			return;
		}
		List<Action> big = big(v);
		int row = Math.max(ROW_MIN, Math.min(ROW_MAX, (bottom - top - CARD_MIN) / Math.max(1, big.size())));
		gesturesTop = bottom + 2 - row * big.size();
		gestures(big, lx, gesturesTop, row * big.size());
		tools(tools(v));
		if (inGameView()) {
			placeCircle(v, ClientState.obj(v, "role"));
		} else if (lobbyRing(v)) {
			placeLobby(strings(v, "lobby"));
		}
	}

	/** Une colonne de gestes, dans la hauteur donnée. */
	private void gestures(List<Action> actions, int x, int y, int room) {
		int row = Math.max(14, Math.min(ROW_MAX, room / Math.max(1, actions.size())));
		for (int i = 0; i < actions.size(); i++) {
			Action a = actions.get(i);
			String[] look = look(a.label());
			HdButton b = addRenderableWidget(BookButton.gesture(x, y + i * row, cw, row, look[0], a.label(), look[1], a.run()));
			if (HdFonts.width(HdStyle.BOUTON, Hd.guiScale(), a.label()) > (cw - row - 10) * Hd.guiScale()) {
				b.tooltip(a.label());
			}
			if (i == 0 && a.urgent()) {
				b.primary();
			}
		}
	}

	/** Les outils de ceux qui mènent, en petit au bas de la page de droite. */
	private void tools(List<Action> tools) {
		int gap = 4;
		List<List<Action>> rows = new ArrayList<>();
		int left = 0;
		for (Action a : tools) {
			int w = toolWidth(a);
			if (rows.isEmpty() || left < w) {
				rows.add(new ArrayList<>());
				left = cw;
			}
			rows.getLast().add(a);
			left -= w + gap;
		}
		if (rows.size() > 1 && rows.getLast().size() == 1 && rows.get(rows.size() - 2).size() > 1) {
			// Pas de bouton seul sur la dernière rangée : il partage celle de son voisin du dessus.
			Action a = rows.get(rows.size() - 2).removeLast();
			rows.getLast().addFirst(a);
		}
		toolsTop = bottom + 2 - rows.size() * 17;
		for (int r = 0; r < rows.size(); r++) {
			// Chaque bouton a la largeur de son libellé ; ce qui reste de la rangée se partage.
			List<Action> row = rows.get(r);
			int spare = cw - (row.size() - 1) * gap - row.stream().mapToInt(MainScreen::toolWidth).sum();
			int x = rx;
			for (Action a : row) {
				int w = Math.min(cw, toolWidth(a) + Math.max(0, spare) / row.size());
				link(x, toolsTop + r * 17, w, a.label(), a.run());
				x += w + gap;
			}
		}
	}

	private static int toolWidth(Action a) {
		return HdFonts.width(HdStyle.FORT.size(9.5f), Hd.guiScale(), a.label()) / Hd.guiScale() + 12;
	}

	/** L'emblème et l'explication d'un geste. */
	private static String[] look(String label) {
		if (label.startsWith("Parler avec")) {
			return new String[] {"commere", "On t'invite à l'écart : accepte."};
		}
		if (label.startsWith("Voix")) {
			return new String[] {"e_cloche", "Clique pour changer sa portée."};
		}
		return switch (label) {
			case "» Action en attente" -> new String[] {"e_lune", "Ton pouvoir t'attend."};
			case "S'inscrire" -> new String[] {"e_plume", "Prends place dans le cercle."};
			case "Se désinscrire" -> new String[] {"e_plume", "Laisse ta place à un autre."};
			case "S'entraîner" -> new String[] {"e_epee", "Seul, contre des villageois fictifs."};
			case "Parties" -> new String[] {"e_couronne", "Rejoins une partie, ou regarde-la."};
			case "Regarder" -> new String[] {"e_oeil", "Suis la partie depuis les gradins."};
			case "Quitter les gradins", "Arrêter de regarder" -> new String[] {"e_oeil", "Reviens parmi les joueurs."};
			case "Veillée" -> new String[] {"e_etoile", "Revis la dernière partie, moment par moment."};
			case "J'ai fini" -> new String[] {"e_soleil", readyHint(view())};
			case "Pas encore fini" -> new String[] {"e_soleil", readyHint(view())};
			case "Lever la main" -> new String[] {"e_main", "Vote pour l'exécution."};
			case "Baisser la main" -> new String[] {"e_main", "Retire ta voix."};
			case "Accuser" -> new String[] {"e_epee", "Envoie quelqu'un devant le village."};
			case "Chuchoter" -> new String[] {"e_serpent", "Un mot à l'oreille d'un seul joueur."};
			case "Parler en privé" -> new String[] {"commere", "Une conversation à l'écart."};
			case "Revenir au village" -> new String[] {"commere", "Termine la conversation à l'écart."};
			case "Annoncer un rôle" -> new String[] {"e_masque", "Dis qui tu es. Vrai ou faux."};
			case "Demander la parole", "Rendre la parole" -> new String[] {"e_cloche", "La parole tourne au Conseil."};
			case "Tirer" -> new String[] {"arbaletrier", "Le carreau de l'Arbalétrier. Une seule fois."};
			case "Rejoindre en voyageur" -> new String[] {"voyageur", "Entre dans la partie en cours."};
			case "Quitter Valcombe" -> new String[] {"voyageur", "Reprends la route."};
			case "Mon carnet" -> new String[] {"e_plume", "Tes soupçons et tes indices."};
			case "Fiches des rôles" -> new String[] {"e_livre", "Le pouvoir de chacun."};
			case "Relire le jour" -> new String[] {"e_soleil", "Les accusations et les annonces."};
			case "Chronique" -> new String[] {"e_livre", "Le récit de la dernière partie."};
			case "Donner la parole…" -> new String[] {"e_coeur", "Rends sa voix à un mort."};
			case "Écrire au Conteur" -> new String[] {"e_corbeau", "Lui seul te lira."};
			case "Historique" -> new String[] {"e_livre", "Tes parties passées."};
			case "Préférences et touches" -> new String[] {"e_cle", "Taille du texte, couleurs, son, clavier."};
			default -> new String[] {"e_etoile", null};
		};
	}

	/** Ce que fait « J'ai fini » en ce moment, et combien l'ont déjà dit. */
	private static String readyHint(JsonObject v) {
		String count = ClientState.str(ClientState.obj(v, "ready"), "count");
		return count == null || count.isEmpty() ? "Ta défense s'arrête là : place au vote." : "On passe à la suite quand tous l'ont dit : " + count + ".";
	}

	/** Au salon, les inscrits forment déjà le cercle ; au-delà de vingt, une liste se lit mieux. */
	private static boolean lobbyRing(JsonObject v) {
		int n = strings(v, "lobby").size();
		return n > 0 && n <= 20;
	}

	private void placeLobby(List<String> names) {
		RingLayout.Result ring = SeatRing.layout(names, ringSpec());
		for (int i = 0; i < names.size(); i++) {
			RingLayout.Seat seat = ring.seats().get(i);
			token(new HdToken(seat.cx(), seat.cy(), ring.size(), names.get(i), null, null, true, false, null).seat(seat));
		}
		measureCenter(ring);
	}

	/** Largeur libre au milieu du cercle, entre les jetons qui bordent le texte du centre, en unités. */
	private int centerRoom;

	private void measureCenter(RingLayout.Result ring) {
		double cx = rx + cw / 2.0;
		double cy = centerY();
		double half = cw / 2.0;
		for (RingLayout.Seat s : ring.seats()) {
			if (Math.abs(s.cy() - cy) < 18 + ring.size() / 2.0) {
				half = Math.min(half, Math.abs(s.cx() - cx) - ring.size() / 2.0 - 3);
			}
		}
		centerRoom = (int) Math.max(0, 2 * half);
	}

	private int centerY() {
		return top + 2 + (feedTop() - 6 - top) / 2;
	}

	/** Le grand chiffre du centre, son nom et une précision, chacun seulement s'il tient entre les jetons. */
	private void center(Hd hd, String number, String what, String detail, String shorter) {
		int cx = hd.px(rx) + hd.px(cw) / 2;
		int cy = hd.px(centerY());
		int room = hd.px(centerRoom);
		HdStyle big = HdStyle.TITRE.size(15);
		if (hd.width(big, number) > room || hd.width(HdStyle.PETIT, what) > room) {
			return;
		}
		String last = detail != null && hd.width(HdStyle.PETIT, detail) > room ? shorter : detail;
		if (last != null && hd.width(HdStyle.PETIT, last) > room) {
			last = null;
		}
		hd.textCentered(big, number, cx, cy - hd.u(last == null ? 13 : 18), Hd.WINE);
		hd.textCentered(HdStyle.PETIT, what, cx, cy + hd.u(last == null ? 3 : -2), Hd.INK_SOFT);
		if (last != null) {
			hd.textCentered(HdStyle.PETIT, last, cx, cy + hd.u(8), Hd.BRONZE_INK);
		}
	}

	/** La place du cercle sur la page de droite, au-dessus de la dernière annonce et des outils. */
	private RingLayout.Spec ringSpec() {
		int y = top + 2;
		return SeatRing.spec(rx - 2, y, cw + 4, feedTop() - 4 - y).tokens(24, 10).aspect(1.5, 1.4);
	}

	private int feedTop() {
		return toolsTop - 4 - 2 * HdText.pas();
	}

	private Action open(String label, Supplier<Screen> screen) {
		return new Action(label, () -> minecraft.gui.setScreen(screen.get()), false);
	}

	/** Une commande qui referme le menu : son effet se voit sur la place. */
	private Action command(String label, String command, boolean urgent) {
		return new Action(label, () -> {
			send(command);
			onClose();
		}, urgent);
	}

	/** Les gestes mis en avant : les premiers de la liste du moment. */
	private List<Action> big(JsonObject v) {
		List<Action> all = gestures(v);
		return all.subList(0, Math.min(BIG_COUNT, all.size()));
	}

	/** « Autres gestes » : ceux qui ne sont pas du moment et qui n'ont ni signet ni bouton ailleurs dans le livre. */
	private List<Action> others(JsonObject v) {
		List<Action> all = gestures(v);
		List<Action> out = new ArrayList<>(all.subList(Math.min(BIG_COUNT, all.size()), all.size()));
		List<String> here = new ArrayList<>(List.of("Mon carnet", "Fiches des rôles", "Relire le jour", "Chronique"));
		tools(v).forEach(a -> here.add(a.label()));
		out.removeIf(a -> here.contains(a.label()));
		return out;
	}

	/** Tous les gestes possibles, du plus utile en ce moment au moins utile. */
	private List<Action> gestures(JsonObject v) {
		List<Action> out = new ArrayList<>();
		JsonObject prompt = ClientState.obj(v, "prompt");
		JsonObject vote = ClientState.obj(v, "vote");
		if (prompt != null && !"vote".equals(ClientState.str(prompt, "type"))) {
			out.add(new Action("» Action en attente", () -> fr.valcombe.client.ScreenRouter.open("prompt"), true));
		}
		if (ClientState.phase().equals("LOBBY")) {
			lobbyGestures(v, out);
			return out;
		}
		if (vote != null && ClientState.bool(vote, "canVote")) {
			boolean up = ClientState.bool(vote, "myHand");
			out.add(command(up ? "Baisser la main" : "Lever la main", up ? "vc vote non" : "vc vote oui", true));
		}
		boolean seated = ClientState.obj(v, "role") != null;
		if (seated && ClientState.phase().equals("DAY") && !ClientState.bool(v, "dayOver")) {
			dayGestures(v, out);
		}
		if (ClientState.bool(v, "spectator")) {
			out.add(new Action("Quitter les gradins", () -> send("vc spectateur"), false));
		}
		if (ClientState.bool(ClientState.obj(v, "partie"), "regarde")) {
			// Dans les gradins d'une partie : en sortir, retour au hub.
			out.add(command("Arrêter de regarder", "vc partie sortir", false));
		}
		if (ClientState.bool(v, "canTravel")) {
			out.add(command("Rejoindre en voyageur", "vc voyager", false));
		}
		// La nuit, ou sans place au village : relire ses notes et les rôles.
		out.add(open("Mon carnet", NotebookScreen::new));
		out.add(open("Fiches des rôles", SheetsScreen::new));
		out.add(open("Relire le jour", DayScreen::new));
		if (seated && !ClientState.phase().equals("DAY")) {
			out.add(open("Annoncer un rôle", ClaimScreen::new));
		}
		return out;
	}

	private void lobbyGestures(JsonObject v, List<Action> out) {
		boolean inLobby = ClientState.bool(v, "inLobby");
		boolean spectator = ClientState.bool(v, "spectator");
		if (!spectator) {
			out.add(new Action(inLobby ? "Se désinscrire" : "S'inscrire", () -> send(inLobby ? "vc quitter" : "vc rejoindre"), !inLobby));
		}
		if (ClientState.obj(v, "parties") != null) {
			// Au hub (hors des mondes de partie) : le tableau des parties, pour en rejoindre ou en regarder une.
			out.add(open("Parties", PartiesScreen::new));
		}
		if (!spectator) {
			out.add(command("S'entraîner", "vc entrainement", false));
		}
		if (!inLobby) {
			out.add(new Action(spectator ? "Quitter les gradins" : "Regarder", () -> send("vc spectateur"), false));
		}
		if (VigilScreen.available(v)) {
			out.add(open("Veillée", VigilScreen::new));
		}
		if (v.has("chronicle")) {
			out.add(open("Chronique", ChronicleScreen::new));
		}
	}

	private void dayGestures(JsonObject v, List<Action> out) {
		String invite = ClientState.str(v, "talkInvite");
		if (invite != null && !invite.isEmpty()) {
			out.add(command("Parler avec " + invite, "vc parler accepter", true));
		}
		String with = ClientState.str(v, "talkingWith");
		Action talk = with != null && !with.isEmpty() ? command("Revenir au village", "vc parler fin", false)
			: open("Parler en privé", () -> new PickerScreen("Parler en privé avec qui ?", "vc parler "));
		Action accuse = open("Accuser", () -> new PickerScreen("Accuser qui ?", "vc nominer "));
		JsonObject speech = ClientState.obj(v, "speech");
		Action floor = command(speech != null && ClientState.bool(speech, "mine") ? "Rendre la parole" : "Demander la parole",
			"vc parole", false);
		Action shoot = open("Tirer", () -> new PickerScreen("Tirer sur qui ?", "vc tirer "));
		Action whisper = open("Chuchoter", () -> new PickerScreen("Chuchoter à qui ?", "vc chuchoter "));
		Action claim = open("Annoncer un rôle", ClaimScreen::new);
		boolean archer = "ARBALETRIER".equals(ClientState.str(ClientState.obj(v, "role"), "id"));
		boolean canAccuse = ClientState.bool(v, "nominationsOpen") && ClientState.obj(v, "vote") == null
			&& ClientState.bool(ClientState.obj(v, "today"), "canNominate");
		if (canAccuse) {
			out.add(new Action(accuse.label(), accuse.run(), true));
		}
		JsonObject ready = ClientState.obj(v, "ready");
		if (ready != null) {
			boolean done = ClientState.bool(ready, "done");
			out.add(command(done ? "Pas encore fini" : "J'ai fini", "vc fini", ClientState.obj(v, "vote") != null));
		}
		if (ClientState.bool(v, "inCouncil")) {
			out.add(floor);
			out.add(archer ? shoot : claim);
			out.add(whisper);
			out.add(talk);
			out.add(archer ? claim : shoot);
		} else {
			out.add(whisper);
			out.add(talk);
			out.add(archer ? shoot : claim);
			out.add(floor);
			out.add(archer ? claim : shoot);
		}
		if (!canAccuse) {
			out.add(accuse);
		}
	}

	/** Les outils du moment, en bas de la page de droite : ce qui n'est pas déjà en grand à gauche. */
	private List<Action> tools(JsonObject v) {
		List<Action> out = new ArrayList<>();
		if (ClientState.bool(v, "leader")) {
			out.add(open("Panneau du Conteur", StorytellerScreen::new));
		} else if (ClientState.obj(v, "role") != null && ClientState.bool(v, "hasStoryteller") && !ClientState.bool(v, "isStoryteller")) {
			out.add(command("Appeler le Conteur", "vc appeler", false));
		}
		if (ClientState.bool(ClientState.obj(v, "partie"), "regarde")) {
			out.add(command("Arrêter de regarder", "vc partie sortir", false));
		}
		if (ClientState.obj(v, "parties") != null) {
			out.add(open("Parties", PartiesScreen::new));
		}
		JsonObject worlds = ClientState.obj(v, "mondes");
		if (worlds != null && ClientState.str(worlds, "bloque") == null) {
			// Le hub, le village de la partie et les autres mondes de partie (tous les mondes pour un opérateur) ; pas pendant sa partie.
			out.add(open("Mondes", WorldsScreen::new));
		}
		if (ClientState.obj(v, "atelier") != null) {
			// Opérateur : cartes, structures, parties, rôles et scénarios, sans passer par le navigateur.
			out.add(open("Atelier", fr.valcombe.client.screen.atelier.AtelierPage::open));
		}
		List<String> shown = new ArrayList<>();
		big(v).forEach(a -> shown.add(a.label()));
		out.removeIf(a -> shown.contains(a.label()));
		return out;
	}

	private List<Action> settings(JsonObject v) {
		List<Action> out = new ArrayList<>();
		if (inGameView() && ClientState.num(v, "mySeat", -1) >= 0) {
			String voice = ClientState.str(v, "voice");
			String label = "chuchoter".equals(voice) ? "Chuchoter" : "crier".equals(voice) ? "Crier" : "Parler";
			out.add(new Action("Voix : " + label + " (" + fr.valcombe.client.ValcombeClient.keyName("voice") + ")",
				() -> send("vc voix suivant"), false));
			if (ClientState.bool(v, "inCouncil")) {
				out.add(open("Donner la parole…",
					() -> new PickerScreen("Donner (ou reprendre) la parole à quel mort ?", "vc donnerparole ")));
			}
		}
		if (ClientState.bool(v, "traveller")) {
			out.add(command("Quitter Valcombe", "vc voyageur partir", false));
		}
		out.add(open("Écrire au Conteur", () -> new TextInputScreen("Écrire au Conteur",
			"Ton message part au Conteur seul : personne d'autre ne le lit.", MainScreen::new).hint("Ton message…")
			.submit("Envoyer", t -> "vc mp " + t)));
		out.add(command("Historique", "vc historique", false));
		out.add(open("Préférences et touches", PrefsScreen::new));
		return out;
	}

	/**
	 * Cercle des joueurs (jetons fermés : on ne voit pas les rôles des autres, sauf le sien), sur la page de
	 * droite.
	 */
	private void placeCircle(JsonObject v, JsonObject role) {
		List<JsonObject> seats = objects(v, "seats");
		if (seats.isEmpty()) {
			return;
		}
		List<String> names = new ArrayList<>();
		for (JsonObject s : seats) {
			String name = ClientState.str(s, "name");
			names.add(name == null ? "" : name);
		}
		int me = ClientState.num(v, "mySeat", -1);
		RingLayout.Result ring = SeatRing.layout(names, ringSpec());
		measureCenter(ring);
		for (int i = 0; i < seats.size(); i++) {
			JsonObject s = seats.get(i);
			RingLayout.Seat seat = ring.seats().get(i);
			boolean mine = i == me && role != null;
			HdToken t = new HdToken(seat.cx(), seat.cy(), ring.size(), names.get(i), mine ? ClientState.str(role, "id") : null,
				mine ? ClientState.str(role, "team") : null, ClientState.bool(s, "alive"), false, null).seat(seat);
			if (!ClientState.bool(s, "alive") && ClientState.bool(s, "ghostVote")) {
				t.marker("ghost");
			}
			token(t);
		}
	}

	private static boolean inGameView() {
		return !ClientState.phase().equals("LOBBY");
	}

	@Override
	protected void drawHd(Hd hd) {
		JsonObject v = view();
		if (more) {
			if (settingsFrom != lx) {
				heading(hd, "Autres gestes", lx);
			}
			heading(hd, "Réglages", settingsFrom);
			if (settingsFrom == lx) {
				Role r = roleOfTheMoment();
				int h = Math.min(150, bottom - top - 40);
				portrait(hd, r, hd.px(rx) + hd.px(cw) / 2 - hd.px(h) * 2 / 5, hd.px(top + 4), hd.px(h) * 4 / 5, hd.px(h));
				hd.textCentered(HdStyle.SECTION, r.displayName, hd.px(rx) + hd.px(cw) / 2, hd.px(top + 8 + h), Hd.WINE);
			}
			return;
		}
		boolean game = inGameView();
		// En-tête : lune ou soleil et le nom de la phase, au-dessus d'un filet.
		boolean night = ClientState.phase().equals("NIGHT");
		String title = game ? phaseLabel() : "Le salon";
		HdStyle st = HdStyle.TITRE.size(12);
		int tw = Math.min(hd.px(cw - 20), hd.width(st, title));
		int x = hd.px(lx) + (hd.px(cw) - tw - hd.u(17)) / 2;
		hd.image(Theme.tex(night ? "moon" : "sun"), x, hd.px(top - 1), hd.u(14), hd.u(14), -1);
		hd.textMiddle(st, hd.ellipsize(st, title, tw), x + hd.u(17), hd.px(top - 1), hd.u(14), Hd.WINE);
		hd.separator(hd.px(lx + 10), hd.px(top + 18), hd.px(cw - 20));
		if (game) {
			drawRole(hd, v);
			drawCenter(hd, v);
		} else {
			drawLobby(hd, v);
		}
		drawFeed(hd, strings(v, "feed"));
	}

	/** Portrait à gauche, nom, camp et pouvoir à droite. */
	private void drawRole(Hd hd, JsonObject v) {
		int y = top + 22;
		int room = gesturesTop - 3 - y;
		JsonObject role = ClientState.obj(v, "role");
		if (role == null) {
			String st = ClientState.str(v, "storyteller");
			card(hd, roleOfTheMoment(), "Tu observes la partie", "Conteur : " + (st == null ? "automatique" : st), Hd.INK_SOFT,
				"Suis le cercle, les accusations et les votes. Les morts et les spectateurs voient tout, et n'en disent rien.", y, room);
			return;
		}
		boolean evil = "EVIL".equals(ClientState.str(role, "team"));
		card(hd, NotebookScreen.roleOf(ClientState.str(role, "id")), ClientState.str(role, "name"), evil ? "Camp du mal" : "Camp du bien",
			evil ? Theme.EVIL : Theme.GOOD, ClientState.str(role, "text"), y, room);
	}

	/** Une carte : portrait, nom, sous-titre, texte qui coule à côté du portrait. */
	private void card(Hd hd, Role role, String name, String sub, int subColor, String text, int y, int room) {
		int h = Math.min(120, room);
		int w = Math.min(h * 4 / 5, cw * 2 / 5);
		h = w * 5 / 4;
		portrait(hd, role, hd.px(lx) - hd.u(3), hd.px(y) + (hd.px(room) - hd.px(h)) / 2, hd.px(w), hd.px(h));
		int tx = lx + w + 2;
		int tw = cw - w - 2;
		HdStyle strong = HdStyle.FORT.size(12);
		int lines = HdText.lines(hd, DENSE, text, hd.px(tw));
		int pitch = HdText.pas();
		int max = Math.max(1, (room - 28) / pitch);
		int ty = y + Math.max(0, (room - 28 - Math.min(lines, max) * pitch) / 2);
		hd.text(strong, hd.ellipsize(strong, name, hd.px(tw)), hd.px(tx), hd.px(ty), Hd.INK);
		HdText.line(hd, DENSE, sub, hd.px(tx), hd.px(ty + 13), hd.px(tw), subColor);
		HdText.paragraph(hd, DENSE, text, hd.px(tx), hd.px(ty + 26), hd.px(tw), Hd.INK, hd.u(pitch), hd.px(max * pitch));
		if (role != null && lines > max && hd.hovered(hd.px(lx), hd.px(y), hd.px(cw), hd.px(room))) {
			// Le pouvoir ne tient pas en entier : il se lit au survol de la carte.
			overflow = text;
		}
	}

	private String overflow;

	@Override
	public void extractRenderState(net.minecraft.client.gui.GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		overflow = null;
		super.extractRenderState(g, mouseX, mouseY, partialTick);
		if (overflow != null) {
			g.nextStratum();
			try (Hd hd = Hd.begin(g)) {
				hd.tooltip(overflow, hd.mouseX(), hd.mouseY());
			}
		}
	}

	/** Au milieu du cercle : combien de vivants, et combien de voix pour une exécution. */
	private void drawCenter(Hd hd, JsonObject v) {
		List<JsonObject> seats = objects(v, "seats");
		if (seats.isEmpty()) {
			return;
		}
		long alive = seats.stream().filter(s -> ClientState.bool(s, "alive")).count();
		int need = ClientState.num(ClientState.obj(v, "today"), "threshold", 0);
		center(hd, alive + " / " + seats.size(), alive > 1 ? "vivants" : "vivant", need > 0 ? "exécution à " + need + " voix" : null,
			"seuil : " + need);
	}

	/** La dernière annonce, sous le cercle. */
	private void drawFeed(Hd hd, List<String> feed) {
		if (feed.isEmpty()) {
			return;
		}
		List<String> lines = hd.wrap(DENSE, feed.getLast(), hd.px(cw));
		int y = hd.px(feedTop());
		for (int i = 0; i < Math.min(2, lines.size()); i++) {
			String line = i == 1 && lines.size() > 2 ? hd.ellipsize(DENSE, lines.get(i) + "…", hd.px(cw)) : lines.get(i);
			hd.textCentered(DENSE, line, hd.px(rx) + hd.px(cw) / 2, y + i * hd.u(HdText.pas()), Hd.INK_SOFT);
		}
	}

	/** Un rôle à découvrir, qui change toutes les quinze secondes. */
	private static Role roleOfTheMoment() {
		List<Role> all = Role.all().stream().filter(r -> !r.slot).toList();
		return all.get((int) (System.currentTimeMillis() / 15000 % all.size()));
	}

	/** Au salon : un rôle à découvrir à gauche ; à droite, le cercle des inscrits (ou leur liste au-delà de vingt). */
	private void drawLobby(Hd hd, JsonObject v) {
		Role r = roleOfTheMoment();
		int y = top + 22;
		card(hd, r, r.displayName, r.type.displayName + ", " + Team.of(r).displayName, r.evil() ? Theme.EVIL : Theme.GOOD,
			r.text, y, gesturesTop - 3 - y);
		List<String> lobby = strings(v, "lobby");
		int cx = hd.px(rx) + hd.px(cw) / 2;
		if (lobby.isEmpty()) {
			int d = hd.u(44);
			HdTokenArt.draw(hd, cx - d / 2, hd.px(top + 24), d, null, null, true, false, false);
			hd.textCentered(HdStyle.SECTION, "Le cercle est vide", cx, hd.px(top + 76), Hd.WINE);
			hd.textCentered(DENSE, "Prends la première place.", cx, hd.px(top + 90), Hd.INK_SOFT);
			return;
		}
		String st = ClientState.str(v, "storyteller");
		String teller = "Conteur : " + (st == null ? "automatique" : st);
		if (lobbyRing(v)) {
			center(hd, String.valueOf(lobby.size()), lobby.size() > 1 ? "inscrits" : "inscrit", teller, st);
			return;
		}
		int ly = heading(hd, lobby.size() + " inscrits", rx);
		HdStyle names = HdStyle.TEXTE.size(9.5f);
		int cols = 2;
		int rows = Math.max(1, (feedTop() - 4 - ly) / 11);
		int capacity = rows * cols;
		for (int i = 0; i < Math.min(lobby.size(), capacity); i++) {
			boolean last = i == capacity - 1 && lobby.size() > capacity;
			String text = last ? "et " + (lobby.size() - capacity + 1) + " autres" : lobby.get(i);
			HdText.line(hd, names, "• " + text, hd.px(rx + (i / rows) * (cw / cols)), hd.px(ly + (i % rows) * 11), hd.px(cw / cols - 4),
				last ? Hd.INK_SOFT : Hd.INK);
		}
	}
}
