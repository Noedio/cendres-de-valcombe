package fr.valcombe.client.screen;

import com.google.gson.JsonObject;

import fr.valcombe.client.ClientState;
import fr.valcombe.client.hd.Hd;
import fr.valcombe.client.hd.HdButton;
import fr.valcombe.client.hd.HdFonts;
import fr.valcombe.client.hd.HdGlyphs;
import fr.valcombe.client.hd.HdScreen;
import fr.valcombe.client.hd.HdStyle;
import fr.valcombe.client.hd.HdText;
import fr.valcombe.client.hd.HdToken;
import fr.valcombe.client.hd.RingLayout;
import fr.valcombe.client.hd.SeatRing;
import fr.valcombe.client.ui.Theme;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import net.minecraft.client.gui.screens.Screen;

/**
 * Menu principal : salon, carte de rôle, cercle, gestes du moment, journal.
 *
 * <p>Trois gestes au plus sont mis en avant, ceux du moment de la partie (chuchoter le jour, accuser au Conseil, lever la
 * main au vote, son carnet la nuit). Une petite rangée garde les outils à portée ; « Plus… » ouvre le reste.
 *
 * <p>En partie, le panneau se partage en trois : la carte de rôle et la dernière annonce dans une colonne à gauche,
 * le cercle des joueurs à droite (RingLayout : aucun nom n'en chevauche un autre, de 5 à 20 joueurs), les gestes et les
 * outils en bas. Une action dont le libellé ne tient pas dans sa case en prend deux plutôt que d'être coupée.
 */
public class MainScreen extends HdScreen {
	/** Largeur de la colonne de gauche en partie (carte de rôle, annonce), en unités. */
	private static final int LEFT_W = 140;
	/** Hauteur d'un bouton d'action et pas d'une rangée à l'autre. */
	private static final int ROW = 22;
	/** Hauteur d'un geste du moment, et nombre de gestes mis en avant. */
	private static final int BIG = 26;
	private static final int BIG_COUNT = 3;
	private static final HdStyle TOOL = HdStyle.BOUTON.size(10.5f);
	private int buttonsTop;
	/** La page « Plus… » : tout ce qui n'est pas du moment. */
	private final boolean more;

	public MainScreen() {
		this(false);
	}

	private MainScreen(boolean more) {
		super(more ? "Plus d'actions" : "Les Cendres de Valcombe");
		this.more = more;
	}

	@Override
	protected int[] panelSize() {
		if (more) {
			return new int[] {380, 62 + rows(flow(others(view()), 3, HdStyle.BOUTON, 380)) * ROW};
		}
		// En partie, le cercle prend la droite du panneau : il est plus large.
		return inGameView() ? new int[] {460, 300} : new int[] {380, 260};
	}

	private record Action(String label, Runnable run, boolean urgent) {
	}

	/** Une action placée : colonne, rangée et nombre de cases. */
	private record Cell(Action action, int col, int row, int span) {
	}

	@Override
	protected void build() {
		JsonObject v = view();
		if (more) {
			place(flow(others(v), 3, HdStyle.BOUTON, pw), 3, HdStyle.BOUTON, py + 28);
			button(px + pw / 2 - 50, py + ph - 26, 100, "Retour", () -> minecraft.gui.setScreen(new MainScreen()));
			return;
		}
		JsonObject role = ClientState.obj(v, "role");
		List<Action> big = big(v);
		List<Action> small = tools(v);
		List<Cell> tools = flow(small, 4, TOOL, pw);
		int toolsTop = py + ph - 28 - (rows(tools) - 1) * ROW;
		if (rows(tools) == 1) {
			// Une seule rangée : elle se centre sous les gestes.
			int w = tools.stream().mapToInt(Cell::span).sum() == small.size() ? 98 : 0;
			if (w > 0) {
				int x = px + (pw - small.size() * w - (small.size() - 1) * 6) / 2;
				for (Action a : small) {
					button(x, toolsTop, w, a.label(), a.run()).style(TOOL).tooltip(tooLong(a.label(), TOOL, w) ? a.label() : null);
					x += w + 6;
				}
			} else {
				place(tools, 4, TOOL, toolsTop);
			}
		} else {
			place(tools, 4, TOOL, toolsTop);
		}
		buttonsTop = toolsTop - BIG - 6;
		int w = (pw - 24 - (big.size() - 1) * 6) / big.size();
		for (int i = 0; i < big.size(); i++) {
			Action a = big.get(i);
			HdButton b = addRenderableWidget(new HdButton(px + 12 + i * (w + 6), buttonsTop, w, BIG, a.label(), a.run()));
			b.tooltip(tooLong(a.label(), HdStyle.BOUTON, w) ? a.label() : null);
			if (i == 0 && a.urgent()) {
				b.primary();
			}
		}
		if (inGameView()) {
			// Carte de rôle : le jeton porte le texte du rôle en infobulle (la colonne est étroite pour le lire en entier).
			if (role != null) {
				HdToken card = new HdToken(px + 14 + 16, py + 32 + 16, 32, "", ClientState.str(role, "id"), ClientState.str(role, "team"),
					true, false, null);
				card.setMessage(net.minecraft.network.chat.Component.literal(String.valueOf(ClientState.str(role, "name"))));
				token(card.tooltip(ClientState.str(role, "name") + "\n" + ClientState.str(role, "text")));
			}
			placeCircle(v, role);
		} else if (lobbyRing(v)) {
			placeLobby(strings(v, "lobby"));
		}
	}

	/** Au salon, les inscrits forment déjà le cercle ; au-delà de vingt, une liste se lit mieux. */
	private static boolean lobbyRing(JsonObject v) {
		int n = strings(v, "lobby").size();
		return n > 0 && n <= 20;
	}

	private void placeLobby(List<String> names) {
		int y = py + 26;
		RingLayout.Result ring = SeatRing.layout(names,
			SeatRing.spec(px + 14, y, pw - 28, buttonsTop - feedHeight() - 4 - y).tokens(22, 10).aspect(2.6, 1.25));
		for (int i = 0; i < names.size(); i++) {
			RingLayout.Seat seat = ring.seats().get(i);
			token(new HdToken(seat.cx(), seat.cy(), ring.size(), names.get(i), null, null, true, false, null).seat(seat));
		}
	}

	/** Pose une grille d'actions à partir de top. */
	private void place(List<Cell> cells, int cols, HdStyle style, int top) {
		int margin = cols == 4 ? 10 : 12;
		int gap = cols == 4 ? 4 : 6;
		int cw = (pw - 2 * margin - (cols - 1) * gap) / cols;
		for (Cell c : cells) {
			int w = c.span() * cw + (c.span() - 1) * gap;
			String label = c.action().label();
			// Un libellé raccourci (« … ») sur le bouton se lit en entier dans son infobulle.
			button(px + margin + c.col() * (cw + gap), top + c.row() * ROW, w, label, c.action().run()).style(style)
				.tooltip(tooLong(label, style, w) ? label : null);
		}
	}

	private static boolean tooLong(String label, HdStyle style, int w) {
		return HdFonts.width(style, Hd.guiScale(), label) > (w - 10) * Hd.guiScale();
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

	/** La page « Plus… » : les gestes qui ne sont pas du moment, puis les réglages. */
	private List<Action> others(JsonObject v) {
		List<Action> all = gestures(v);
		List<Action> out = new ArrayList<>(all.subList(Math.min(BIG_COUNT, all.size()), all.size()));
		List<String> here = new ArrayList<>();
		tools(v).forEach(a -> here.add(a.label()));
		out.removeIf(a -> here.contains(a.label()));
		out.addAll(settings(v));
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

	/** La petite rangée d'outils, toujours au même endroit : ce qui n'y est pas déjà en grand au-dessus. */
	private List<Action> tools(JsonObject v) {
		List<Action> out = new ArrayList<>();
		out.add(open("Mon carnet", NotebookScreen::new));
		out.add(open("Fiches des rôles", SheetsScreen::new));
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
		out.add(open("Plus…", () -> new MainScreen(true)));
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
		out.add(open("Préférences…", PrefsScreen::new));
		out.add(open("Touches", KeysScreen::new));
		return out;
	}

	/**
	 * Range les actions dans une grille de cols colonnes, dans l'ordre : une action dont le libellé ne tient pas dans
	 * une case en prend deux (elle passe à la rangée suivante s'il ne reste qu'une case).
	 */
	private static List<Cell> flow(List<Action> actions, int cols, HdStyle style, int panel) {
		int margin = cols == 4 ? 10 : 12;
		int gap = cols == 4 ? 4 : 6;
		int cw = (panel - 2 * margin - (cols - 1) * gap) / cols;
		List<Cell> out = new ArrayList<>();
		int col = 0;
		int row = 0;
		for (Action a : actions) {
			int span = tooLong(a.label(), style, cw) ? 2 : 1;
			if (col + span > cols) {
				col = 0;
				row++;
			}
			out.add(new Cell(a, col, row, span));
			col += span;
			if (col >= cols) {
				col = 0;
				row++;
			}
		}
		return out;
	}

	private static int rows(List<Cell> cells) {
		return cells.isEmpty() ? 1 : cells.getLast().row() + 1;
	}

	/**
	 * Cercle des joueurs (jetons fermés : on ne voit pas les rôles des autres, sauf le sien), à droite de la colonne
	 * de gauche, entre le bandeau du titre et les actions.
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
		int x = px + 14 + LEFT_W + 10;
		int y = py + 12;
		RingLayout.Result ring = SeatRing.layout(names,
			SeatRing.spec(x, y, px + pw - 10 - x, buttonsTop - 4 - y).tokens(22, 10).aspect(2.6, 1.25));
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

	/** Lignes de journal affichées au salon : une seule si la fenêtre est basse. */
	private int feedLines() {
		return ph < 230 ? 1 : 2;
	}

	private int feedHeight() {
		return feedLines() * HdText.pas() + 4;
	}

	@Override
	protected void drawHd(Hd hd) {
		if (more) {
			return;
		}
		JsonObject v = view();
		String phase = ClientState.phase();
		boolean night = phase.equals("NIGHT");
		HdStyle dense = HdText.SERRE;
		int pitch = hd.u(HdText.pas());
		// Phase : lune ou soleil, puis son nom, en intertitre.
		hd.image(Theme.tex(night ? "moon" : "sun"), hd.px(px + 12), hd.px(py + 11), hd.u(13), hd.u(13), -1);
		hd.textMiddle(HdStyle.SECTION, hd.ellipsize(HdStyle.SECTION, phaseLabel(), hd.px(LEFT_W - 18)), hd.px(px + 29), hd.px(py + 11),
			hd.u(13), Hd.WINE);
		if (inGameView()) {
			drawGameColumn(hd, v, dense, pitch);
		} else {
			drawLobby(hd, v, dense);
		}
	}

	/** En partie : carte de rôle, texte du rôle s'il a la place, puis la dernière annonce, dans la colonne de gauche. */
	private void drawGameColumn(Hd hd, JsonObject v, HdStyle dense, int pitch) {
		JsonObject role = ClientState.obj(v, "role");
		int x = px + 14;
		int y = py + 32;
		int bottom = buttonsTop - 4;
		// La dernière annonce, en bas de la colonne : deux lignes, trois si la place le permet.
		List<String> feed = strings(v, "feed");
		int feedLines = feed.isEmpty() ? 0 : bottom - y > 120 ? 3 : 2;
		int feedTop = bottom - feedLines * HdText.pas();
		if (!feed.isEmpty()) {
			HdText.paragraph(hd, dense, feed.get(feed.size() - 1), hd.px(x), hd.px(feedTop), hd.px(LEFT_W), Hd.INK_SOFT, pitch,
				feedLines * pitch);
		}
		if (role != null) {
			// Le jeton (avec le texte du rôle en infobulle) est un widget ; ici, le nom et le camp à sa droite.
			int tx = x + 38;
			int nameW = LEFT_W - 38;
			hd.text(HdStyle.FORT, hd.ellipsize(HdStyle.FORT, ClientState.str(role, "name"), hd.px(nameW)), hd.px(tx), hd.px(y + 3), Hd.INK);
			boolean evil = "EVIL".equals(ClientState.str(role, "team"));
			hd.text(dense, evil ? "Camp du mal" : "Camp du bien", hd.px(tx), hd.px(y + 18), evil ? Theme.EVIL : Theme.GOOD);
			// Le texte du rôle, s'il tient sur deux lignes au moins entre la carte et l'annonce (sinon : infobulle du jeton).
			int textTop = y + 38;
			int room = feedTop - 4 - textTop;
			if (room >= 2 * HdText.pas()) {
				HdText.paragraph(hd, dense, ClientState.str(role, "text"), hd.px(x), hd.px(textTop), hd.px(LEFT_W), Hd.INK, pitch,
					hd.px(room));
			}
		} else {
			hd.paragraph(HdStyle.FORT, "Tu observes la partie.", hd.px(x), hd.px(y - 2), hd.px(LEFT_W), Hd.INK);
			String st = ClientState.str(v, "storyteller");
			HdText.line(hd, dense, "Conteur : " + (st == null ? "automatique" : st), hd.px(x), hd.px(y + 14), hd.px(LEFT_W), Hd.INK_SOFT);
		}
	}

	/** Au salon : les inscrits, le Conteur, puis le journal au-dessus des actions. */
	private void drawLobby(Hd hd, JsonObject v, HdStyle dense) {
		int x = px + 14;
		int y = py + 32;
		List<String> lobby = strings(v, "lobby");
		if (lobby.isEmpty()) {
			hd.paragraph(HdStyle.FORT, "Personne n'est encore inscrit. Prends la première place du cercle.", hd.px(x), hd.px(y + 14),
				hd.px(pw - 28), Hd.INK);
		} else if (!lobbyRing(v)) {
			hd.text(HdStyle.FORT, lobby.size() + " inscrits", hd.px(x), hd.px(y - 2), Hd.INK);
		}
		HdStyle names = HdStyle.TEXTE.size(9.5f);
		// Les inscrits en colonnes de six, autant de colonnes que la largeur en laisse ; le dernier dit combien il en reste.
		int rows = 6;
		int colW = 86;
		int cols = Math.max(1, (pw - 28) / colW);
		int capacity = rows * cols;
		for (int i = 0; !lobbyRing(v) && i < Math.min(lobby.size(), capacity); i++) {
			boolean last = i == capacity - 1 && lobby.size() > capacity;
			String text = last ? "et " + (lobby.size() - capacity + 1) + " autres" : lobby.get(i);
			int lx = hd.px(x + 4 + (i / rows) * colW);
			int ly = hd.px(y + 12 + (i % rows) * 10);
			HdGlyphs.text(hd, names, "• " + hd.ellipsize(names, text, hd.u(colW - 10)), lx, ly, last ? Hd.INK_SOFT : Hd.WINE);
		}
		String st = ClientState.str(v, "storyteller");
		// Sur la ligne du haut : le journal, qui remonte quand les actions prennent quatre rangées, ne le recouvre pas.
		hd.textRight(dense, "Conteur : " + (st == null ? "automatique" : st), hd.px(px + pw - 14), hd.px(py + 13), Hd.INK_SOFT);
		List<String> feed = strings(v, "feed");
		int fy = buttonsTop - feedHeight();
		for (int i = Math.max(0, feed.size() - feedLines()); i < feed.size(); i++) {
			HdText.line(hd, dense, feed.get(i), hd.px(px + 14), hd.px(fy), hd.px(pw - 30), Hd.INK_SOFT);
			fy += HdText.pas();
		}
	}
}
