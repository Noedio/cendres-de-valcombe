package fr.valcombe.client.screen;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import fr.valcombe.client.ClientState;
import fr.valcombe.client.hd.BookButton;
import fr.valcombe.client.hd.Hd;
import fr.valcombe.client.hd.HdButton;
import fr.valcombe.client.hd.HdFonts;
import fr.valcombe.client.hd.HdGlyphs;
import fr.valcombe.client.hd.HdNote;
import fr.valcombe.client.hd.HdSprites;
import fr.valcombe.client.hd.HdStyle;
import fr.valcombe.client.hd.HdText;
import fr.valcombe.client.hd.HdTextField;
import fr.valcombe.client.hd.HdTokenArt;
import fr.valcombe.rules.Role;
import fr.valcombe.rules.Team;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * Carnet du joueur, gardé seulement sur ce PC : un chapitre du livre. À gauche, un joueur par ligne : ta confiance, ce
 * qu'il annonce, le rôle que tu lui prêtes. Un clic ouvre sa fiche à droite, où l'on range sa confiance, lui prête un
 * rôle et écrit une note. Sans fiche ouverte, la page de droite montre les indices : ce que tu as appris la nuit (noté
 * tout seul) et ce que tu ajoutes.
 */
public class NotebookScreen extends BookScreen {
	private static final Gson GSON = new Gson();
	static final String[] TRUST = {"?", "Confiance", "Doute", "Suspect"};
	private static final int[] TRUST_COLORS = {0xFF85745F, 0xFF3B7A3B, 0xFFB07A14, 0xFFA02626};
	private static final char[] TRUST_SIGNS = {'?', '✔', '•', '✘'};
	/** Clés des champs : la saisie en cours et le focus survivent aux reconstructions (une vue du serveur arrive souvent). */
	private static final String NOTE_KEY = "carnet.note.";
	private static final String CLUE_KEY = "carnet.indice";

	/** Ce que le carnet sait d'un joueur. */
	static final class Page {
		String note = "";
		/** Rôle prêté (nom du rôle), ou null. */
		String guess;
		/** Indice dans TRUST. */
		int trust;
	}

	private static final class Data {
		Map<String, Page> joueurs = new LinkedHashMap<>();
		List<String> indices = new ArrayList<>();
	}

	private static Data data;
	/** Le joueur dont la fiche est ouverte, ou null : les indices. Gardé d'une ouverture à l'autre. */
	private static String open;
	private int scroll;
	private int clueScroll;
	private int rowH;
	/** « Tout effacer » demande un second clic. */
	private boolean sure;
	private final List<int[]> clueRows = new ArrayList<>();

	public NotebookScreen() {
		super("Mon carnet");
	}

	/** Le carnet ouvert à la fiche d'un joueur. */
	public NotebookScreen(String player) {
		this();
		open = player;
	}

	@Override
	protected Chapter chapter() {
		return Chapter.CARNET;
	}

	private static Path file() {
		return Minecraft.getInstance().gameDirectory.toPath().resolve("config").resolve("valcombe-carnet.json");
	}

	static Data data() {
		if (data == null) {
			data = new Data();
			try {
				if (Files.exists(file())) {
					JsonElement root = JsonParser.parseString(Files.readString(file()));
					if (root.isJsonObject() && root.getAsJsonObject().has("joueurs")) {
						Data read = GSON.fromJson(root, Data.class);
						if (read != null) {
							data = read;
						}
					} else if (root.isJsonObject()) {
						// Ancien carnet : une ligne de texte par joueur.
						for (var e : root.getAsJsonObject().entrySet()) {
							Page p = new Page();
							p.note = e.getValue().isJsonPrimitive() ? e.getValue().getAsString() : "";
							data.joueurs.put(e.getKey(), p);
						}
					}
				}
			} catch (IOException | RuntimeException e) {
				// carnet illisible : on repart d'un carnet vide
			}
			if (data.joueurs == null) {
				data.joueurs = new LinkedHashMap<>();
			}
			if (data.indices == null) {
				data.indices = new ArrayList<>();
			}
		}
		return data;
	}

	static Page page(String name) {
		return data().joueurs.computeIfAbsent(name, k -> new Page());
	}

	static void save() {
		try {
			Files.createDirectories(file().getParent());
			Files.writeString(file(), GSON.toJson(data()));
		} catch (IOException e) {
			// tant pis : les notes restent en mémoire pour cette session
		}
	}

	/** Note un indice (une information reçue la nuit), sans doublon. */
	public static void addClue(String text) {
		if (text == null || text.isBlank() || data().indices.contains(text)) {
			return;
		}
		data().indices.add(text);
		save();
	}

	private static List<String> players() {
		List<String> out = new ArrayList<>();
		for (JsonObject s : objects(view(), "seats")) {
			out.add(ClientState.str(s, "name"));
		}
		if (out.isEmpty()) {
			out.addAll(strings(view(), "lobby"));
		}
		out.remove(ClientState.str(view(), "me"));
		return out;
	}

	private static String claimOf(String name) {
		for (JsonObject s : objects(view(), "seats")) {
			if (name.equals(ClientState.str(s, "name"))) {
				Role r = roleOf(ClientState.str(s, "claim"));
				return r == null ? "" : r.displayName;
			}
		}
		return "";
	}

	static Role roleOf(String id) {
		if (id == null || id.isEmpty()) {
			return null;
		}
		try {
			return Role.valueOf(id);
		} catch (IllegalArgumentException e) {
			return null;
		}
	}

	/** Option du Conteur : le carnet ne s'ouvre que la nuit (temps de réflexion). */
	private static boolean lockedByDay() {
		JsonObject v = view();
		return ClientState.bool(ClientState.obj(v, "settings"), "notebookNightOnly") && "DAY".equals(ClientState.phase())
			&& ClientState.num(v, "mySeat", -1) >= 0;
	}

	private static JsonObject seat(String name) {
		for (JsonObject s : objects(view(), "seats")) {
			if (name.equals(ClientState.str(s, "name"))) {
				return s;
			}
		}
		return null;
	}

	private int visible() {
		return Math.max(1, (bottom - 17 - top - HEADING) / rowH);
	}

	@Override
	protected void buildPages() {
		if (lockedByDay()) {
			return;
		}
		List<String> names = players();
		if (open != null && !names.contains(open)) {
			open = null;
		}
		rowH = Math.max(12, Math.min(21, (bottom - 17 - top - HEADING) / Math.max(1, names.size())));
		scroll = Math.max(0, Math.min(scroll, names.size() - visible()));
		for (int i = scroll; i < names.size() && i < scroll + visible(); i++) {
			addRenderableWidget(new PlayerRow(lx - 3, top + HEADING + (i - scroll) * rowH, cw + 6, rowH, names.get(i)));
		}
		if (!data().joueurs.isEmpty()) {
			link(lx, bottom - 13, sure ? 120 : 76, sure ? "Oui, tout effacer" : "Tout effacer", () -> {
				if (sure) {
					for (String name : data().joueurs.keySet()) {
						HdTextField.forget(NOTE_KEY + name);
					}
					data().joueurs.clear();
					save();
				}
				sure = !sure;
				rebuildSoon();
			});
		}
		if (open != null) {
			buildSheet(open);
		} else {
			buildClues();
		}
	}

	/** Une ligne de la page de gauche. */
	private final class PlayerRow extends HdButton {
		private final String name;

		PlayerRow(int x, int y, int w, int h, String name) {
			super(x, y, w, h, name, () -> {
				open = name.equals(open) ? null : name;
				rebuildSoon();
			});
			this.name = name;
			key("carnet.joueur." + name);
		}

		@Override
		protected void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
			try (Hd hd = Hd.begin(g)) {
				int x = hd.px(getX());
				int y = hd.px(getY());
				int w = hd.px(getWidth());
				int h = hd.px(getHeight());
				Page p = data().joueurs.getOrDefault(name, new Page());
				boolean mine = name.equals(open);
				if (mine || isHoveredOrFocused()) {
					hd.sprite(HdSprites.LAVIS, x, y, w, h - hd.u(0.5), mine ? 0x66B07C2C : 0x387A3E30);
				} else {
					hd.fill(x + hd.u(4), y + h - Math.max(1, hd.u(0.4)), x + w - hd.u(4), y + h, 0x407A3E30);
				}
				int d = hd.u(10);
				sign(hd, p.trust, x + hd.u(4), y + (h - d) / 2, d, true);
				int right = x + w - hd.u(5);
				Role guess = roleOf(p.guess);
				if (guess != null) {
					int t = Math.min(h - hd.u(2), hd.u(15));
					HdTokenArt.draw(hd, right - t, y + (h - t) / 2, t, guess.name(), Team.of(guess).name(), true, false, false);
					right -= t + hd.u(3);
				}
				if (p.note != null && !p.note.isBlank()) {
					// Une note existe : trois traits de plume.
					for (int i = 0; i < 3; i++) {
						hd.fill(right - hd.u(8), y + h / 2 - hd.u(3) + i * hd.u(2.5), right - (i == 2 ? hd.u(3) : 0),
							y + h / 2 - hd.u(3) + i * hd.u(2.5) + Math.max(1, hd.u(0.7)), 0xFF7A5A3C);
					}
					right -= hd.u(12);
				}
				boolean dead = seat(name) != null && !ClientState.bool(seat(name), "alive");
				HdStyle st = HdStyle.FORT.size(10.5f);
				int tx = x + hd.u(18);
				String claim = claimOf(name);
				int room = right - tx;
				String shown = hd.ellipsize(st, name, claim.isEmpty() ? room : room * 3 / 5);
				int nw = hd.width(st, shown);
				hd.textMiddle(st, shown, tx, y, h, dead ? 0xFF85786E : Hd.INK);
				if (dead) {
					hd.fill(tx - hd.u(1), y + h / 2, tx + nw + hd.u(1), y + h / 2 + Math.max(1, hd.u(0.6)), 0xFF85786E);
				}
				if (!claim.isEmpty()) {
					HdStyle small = HdStyle.PETIT;
					hd.textMiddle(small, hd.ellipsize(small, "« " + claim + " »", room - nw - hd.u(5)), tx + nw + hd.u(5), y, h, Hd.INK_SOFT);
				}
			}
		}
	}

	/** La pastille de confiance : un cachet de couleur et son signe (le signe se lit aussi sans les couleurs). */
	private static void sign(Hd hd, int trust, int x, int y, int d, boolean full) {
		int c = TRUST_COLORS[trust];
		hd.disc(x + d / 2, y + d / 2, d / 2, full ? c : 0x50000000 | c & 0xFFFFFF);
		HdStyle st = HdStyle.FORT.size(9f * d / hd.u(10));
		String s = String.valueOf(TRUST_SIGNS[trust]);
		int w = HdGlyphs.width(hd, st, s);
		HdGlyphs.text(hd, st, s, x + d / 2 - w / 2, y + d / 2 - hd.lineHeight(st) / 2, full ? 0xFFFFF6DC : 0xC0FFF6DC);
	}

	/** Un des quatre cachets de confiance de la fiche. */
	private static final class Stamp extends HdButton {
		private final int trust;
		private final boolean on;

		Stamp(int x, int y, int w, int h, int trust, boolean on, Runnable action) {
			super(x, y, w, h, trust == 0 ? "Sans avis" : TRUST[trust], action);
			this.trust = trust;
			this.on = on;
			key("carnet.confiance." + trust);
		}

		@Override
		protected void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
			try (Hd hd = Hd.begin(g)) {
				int x = hd.px(getX());
				int y = hd.px(getY());
				int w = hd.px(getWidth());
				boolean over = isHoveredOrFocused();
				int d = hd.u(on ? 17 : 14);
				if (on) {
					hd.disc(x + w / 2, y + hd.u(9), d / 2 + hd.u(1.5), 0xFFE0BE72);
				}
				sign(hd, trust, x + (w - d) / 2, y + hd.u(9) - d / 2, d, on || over);
				String label = getMessage().getString();
				hd.textCentered(HdStyle.PETIT, label, x + w / 2, y + hd.u(18), on ? TRUST_COLORS[trust] : over ? Hd.INK : Hd.INK_SOFT);
			}
		}
	}

	/** Haut de chaque partie de la fiche d'un joueur, en unités. */
	private int guessTop() {
		return top + 66;
	}

	private int noteTop() {
		return guessTop() + 48;
	}

	private void buildSheet(String name) {
		Page p = page(name);
		int w = cw / TRUST.length;
		for (int i = 0; i < TRUST.length; i++) {
			int t = i;
			addRenderableWidget(new Stamp(rx + i * w, top + 34, w, 30, i, p.trust == i, () -> {
				p.trust = t;
				save();
				rebuildSoon();
			}));
		}
		Role guess = roleOf(p.guess);
		addRenderableWidget(BookButton.gesture(rx, guessTop() + 12, cw, 28, guess == null ? "e_masque" : guess.icon,
			guess == null ? "Prêter un rôle" : guess.displayName, guess == null ? "Qui est " + name + ", à ton avis ?" : "Clique pour en changer.",
			go(() -> new NotebookGuessScreen(name)))).key("carnet.role");
		// La note, enregistrée à chaque frappe ; la clé garde le curseur et le focus quand l'écran se reconstruit.
		HdNote note = new HdNote(rx, noteTop() + 12, cw, Math.max(13, bottom - 17 - noteTop() - 12), "Note sur " + name);
		note.maxLength(400).value(p.note == null ? "" : p.note).hint("Ses mots, ses silences, tes doutes…").key(NOTE_KEY + name)
			.responder(text -> {
				p.note = text;
				save();
			});
		addRenderableWidget(note);
		link(rx + cw - 76, bottom - 13, 76, "Mes indices", () -> {
			open = null;
			rebuildSoon();
		});
	}

	private void buildClues() {
		List<String> clues = data().indices;
		int scale = Hd.guiScale();
		int row = HdText.pas();
		int from = top + HEADING;
		int end = bottom - 36;
		clueScroll = Math.max(0, Math.min(clueScroll, clues.size() - 1));
		clueRows.clear();
		int y = from;
		// Les plus récents d'abord, en entier : autant qu'il en tient ; la molette passe aux suivants.
		for (int i = clues.size() - 1 - clueScroll; i >= 0; i--) {
			int index = i;
			int h = HdFonts.wrap(HdText.SERRE, scale, clues.get(i), (cw - 26) * scale).size() * row + 4;
			if (y + h > end && y > from) {
				break;
			}
			clueRows.add(new int[] {i, y});
			addRenderableWidget(BookButton.link(rx + cw - 14, y - 1, 14, 13, "×", () -> {
				clues.remove(index);
				save();
				rebuildSoon();
			})).key("carnet.effacer." + i).tooltip("Effacer cet indice");
			y += h;
		}
		HdNote add = new HdNote(rx, bottom - 32, cw - 50, 15, "Nouvel indice");
		add.maxLength(200).hint("Un indice à noter…").key(CLUE_KEY);
		addRenderableWidget(add);
		Runnable note = () -> {
			String text = add.value().trim();
			if (!text.isEmpty()) {
				String night = ClientState.phase().equals("LOBBY") ? "" : "Jour " + ClientState.num(view(), "day", 0) + " : ";
				addClue(night + text);
				HdTextField.forget(CLUE_KEY);
				clueScroll = 0;
				rebuildSoon();
			}
		};
		add.onEnter(note);
		link(rx + cw - 44, bottom - 32, 44, "Noter", note);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double dx, double dy) {
		int step = -(int) Math.signum(dy);
		if (mouseX < px + pw / 2.0) {
			scroll += step;
		} else if (open == null) {
			clueScroll += step;
		} else {
			return true;
		}
		rebuildWidgets();
		return true;
	}

	@Override
	protected void drawHd(Hd hd) {
		heading(hd, "Mon carnet", lx);
		int pitch = hd.u(HdText.pas() + 1);
		if (lockedByDay()) {
			HdText.paragraph(hd, HdStyle.TEXTE, "Le carnet ne s'ouvre que la nuit : c'est le moment de réfléchir à ce que tu as entendu "
				+ "pendant la journée.", hd.px(lx), hd.px(top + HEADING + 4), hd.px(cw), Hd.INK, pitch);
			return;
		}
		List<String> names = players();
		if (names.isEmpty()) {
			HdText.paragraph(hd, HdStyle.TEXTE, "Une ligne par joueur s'ajoutera ici dès que le cercle se remplira.", hd.px(lx),
				hd.px(top + HEADING + 4), hd.px(cw), Hd.INK_SOFT, pitch);
		} else if (names.size() > visible()) {
			hd.textRight(HdStyle.PETIT, "Molette : la suite", hd.px(lx + cw), hd.px(bottom - 11), Hd.INK_SOFT);
		}
		if (open != null) {
			drawSheet(hd, open);
			return;
		}
		List<String> clues = data().indices;
		heading(hd, "Mes indices", rx);
		if (clues.isEmpty()) {
			HdText.paragraph(hd, HdStyle.TEXTE, "Ce que tu apprends la nuit s'écrit ici tout seul. Clique un joueur à gauche pour ouvrir sa fiche.",
				hd.px(rx), hd.px(top + HEADING + 4), hd.px(cw), Hd.INK_SOFT, pitch);
			return;
		}
		for (int[] r : clueRows) {
			if (r[0] >= clues.size()) {
				continue;
			}
			hd.disc(hd.px(rx) + hd.u(2), hd.px(r[1]) + hd.lineHeight(HdText.SERRE) / 2, Math.max(1, hd.u(1.2)), Hd.WINE);
			HdText.paragraph(hd, HdText.SERRE, clues.get(r[0]), hd.px(rx + 7), hd.px(r[1]), hd.px(cw - 26), Hd.INK, hd.u(HdText.pas()),
				hd.px(bottom - 36 - r[1]));
		}
		if (clueRows.size() < clues.size()) {
			hd.textCentered(HdStyle.PETIT, clues.size() + " indices, molette pour lire la suite", hd.px(rx) + hd.px(cw) / 2, hd.px(bottom - 11),
				Hd.INK_SOFT);
		}
	}

	private void drawSheet(Hd hd, String name) {
		int cx = hd.px(rx) + hd.px(cw) / 2;
		HdStyle big = HdStyle.TITRE.size(14);
		hd.textCentered(big, hd.ellipsize(big, name, hd.px(cw)), cx, hd.px(top - 3), Hd.INK);
		String claim = claimOf(name);
		boolean dead = seat(name) != null && !ClientState.bool(seat(name), "alive");
		String state = (dead ? "Mort. " : "") + (claim.isEmpty() ? "N'a rien annoncé." : "Se dit « " + claim + " ».");
		hd.textCentered(HdText.SERRE, hd.ellipsize(HdText.SERRE, state, hd.px(cw)), cx, hd.px(top + 14), Hd.INK_SOFT);
		hd.separator(hd.px(rx + 14), hd.px(top + 29), hd.px(cw - 28));
		label(hd, "Je pense que c'est", guessTop());
		label(hd, "Mes notes", noteTop());
	}

	private void label(Hd hd, String text, int y) {
		hd.text(HdStyle.SECTION.size(9), text, hd.px(rx), hd.px(y), Hd.WINE);
	}
}
