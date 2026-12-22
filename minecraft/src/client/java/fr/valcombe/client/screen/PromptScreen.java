package fr.valcombe.client.screen;

import com.google.gson.JsonObject;

import fr.valcombe.client.ClientState;
import fr.valcombe.client.hd.BookButton;
import fr.valcombe.client.hd.Faces;
import fr.valcombe.client.hd.Hd;
import fr.valcombe.client.hd.HdFonts;
import fr.valcombe.client.hd.HdGlyphs;
import fr.valcombe.client.hd.HdStyle;
import fr.valcombe.client.hd.HdText;
import fr.valcombe.client.hd.HdToken;
import fr.valcombe.client.hd.RingLayout;
import fr.valcombe.client.ui.Theme;
import fr.valcombe.rules.Role;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.util.Util;

/**
 * L'invite en cours, dans le livre : choix de nuit, information, vote, relecture du Conteur, grimoire du Mouchard. Page de
 * gauche, qui l'on est et ce que l'on fait ; page de droite, le cercle, la réponse ou les choix.
 */
public class PromptScreen extends BookScreen {
	/** Lettres écrites par seconde quand une information s'encre sur la page. */
	private static final int INK_SPEED = 55;
	private static final HdStyle STRONG = HdStyle.FORT.size(12);
	/** L'information en train de s'écrire, et depuis quand : elle ne se réécrit pas à chaque vue du serveur. */
	private static String inked;
	private static long inkedAt;

	/** Cercle posé par buildPages() (choix de nuit, vote), repris par drawHd() pour l'aiguille. */
	private RingLayout.Result ring;
	private String titleText = "Valcombe";

	public PromptScreen() {
		super("Valcombe");
	}

	private static JsonObject prompt() {
		return ClientState.obj(view(), "prompt");
	}

	private static String type() {
		String t = ClientState.str(prompt(), "type");
		return t == null ? "" : t;
	}

	/** Le rôle dont on joue la nuit, ou null. */
	private static Role role() {
		return NotebookScreen.roleOf(ClientState.str(ClientState.obj(view(), "role"), "id"));
	}

	/** Appelé par le routeur quand l'invite change sans changer d'écran. */
	public void rebuild() {
		rebuildWidgets();
	}

	@Override
	protected Chapter chapter() {
		return null;
	}

	@Override
	protected void init() {
		String title = switch (type()) {
			case "choose", "info", "confirm", "decide" -> ClientState.str(prompt(), "title");
			case "vote" -> "Le village vote";
			case "grimoire" -> "Le grimoire";
			default -> "Valcombe";
		};
		titleText = title == null ? "Valcombe" : title;
		super.init();
	}

	@Override
	public net.minecraft.network.chat.Component getTitle() {
		return net.minecraft.network.chat.Component.literal(titleText);
	}

	/** Haut de la dernière rangée d'une page : l'action qui conclut l'invite. */
	private int lastRow() {
		return bottom - 26;
	}

	@Override
	protected void buildPages() {
		JsonObject p = prompt();
		ring = null;
		if (p == null) {
			return;
		}
		switch (type()) {
			case "choose" -> {
				List<JsonObject> opts = objects(p, "options");
				int count = ClientState.num(p, "count", 1);
				long chosen = opts.stream().filter(o -> ClientState.bool(o, "selected")).count();
				List<String> names = names(opts);
				ring = ring(names, top, bottom);
				for (int i = 0; i < opts.size(); i++) {
					JsonObject o = opts.get(i);
					String name = names.get(i);
					RingLayout.Seat seat = ring.seats().get(i);
					token(new HdToken(seat.cx(), seat.cy(), ring.size(), name, null, null, ClientState.bool(o, "alive"),
						ClientState.bool(o, "selected"), () -> send("vc choisir " + name)).seat(seat));
				}
				// Pouvoir à usage unique : valider sans personne le garde pour une autre nuit.
				boolean keep = ClientState.bool(p, "optional") && chosen == 0;
				String hint = chosen == count ? "Ton choix est fait." : keep ? "Sans personne : tu gardes ton pouvoir."
					: "Encore " + (count - chosen) + " à désigner.";
				BookButton ok = gesture(lx, lastRow(), 28, "e_lune", "Valider (" + chosen + "/" + count + ")", hint, () -> send("vc valider"));
				if (chosen == count) {
					ok.primary();
				} else if (!keep) {
					ok.disabled();
				}
			}
			case "info" -> {
				// Ce que l'on apprend la nuit est noté dans le carnet (onglet Indices).
				String phase = ClientState.phase().equals("NIGHT") ? "Nuit " + ClientState.num(view(), "night", 0) + " : " : "";
				NotebookScreen.addClue(phase + ClientState.str(p, "title") + " : " + ClientState.str(p, "text"));
				gesture(rx, lastRow(), 28, "e_lune", "Je me rendors", "C'est noté dans ton carnet.", () -> send("vc dormir")).primary();
			}
			case "grimoire" -> {
				// Le grimoire montré au Mouchard : mêmes jetons qu'au pupitre du Conteur (rôles, marqueurs, infobulles).
				for (HdToken t : Grimoire.hdTokens(rx - 2, top, cw + 4, bottom - top, 28, 10, null)) {
					token(t);
				}
				gesture(lx, lastRow(), 28, "e_lune", "Je me rendors", "Retiens bien qui est qui.", () -> send("vc dormir")).primary();
			}
			case "vote" -> {
				// Les mains déjà comptées par l'aiguille sont entourées d'or.
				JsonObject vote = ClientState.obj(view(), "vote");
				List<JsonObject> seats = objects(view(), "seats");
				List<String> locked = strings(vote, "locked");
				List<String> names = names(seats);
				ring = ring(names, top, bottom);
				for (int i = 0; i < seats.size(); i++) {
					RingLayout.Seat seat = ring.seats().get(i);
					token(new HdToken(seat.cx(), seat.cy(), ring.size(), names.get(i), null, null,
						ClientState.bool(seats.get(i), "alive"), locked.contains(String.valueOf(i)), null).seat(seat));
				}
				boolean up = ClientState.bool(vote, "myHand");
				String ghost = ClientState.bool(p, "ghost") ? " C'est ton dernier vote." : "";
				BookButton hand = gesture(lx, lastRow(), 28, "e_main", up ? "Baisser la main" : "Lever la main",
					(up ? "Ta main est levée." : "Ta main est baissée.") + ghost, () -> send(up ? "vc vote non" : "vc vote oui"));
				if (!up) {
					hand.primary();
				}
			}
			case "decide" -> {
				List<String> options = strings(p, "options");
				int cols = options.size() > 12 ? 2 : 1;
				int rows = Math.max(1, (options.size() + cols - 1) / cols);
				int row = Math.min(26, (bottom - top + 2) / rows);
				int w = (cw - (cols - 1) * 6) / cols;
				int from = top + Math.max(0, (bottom - top - rows * row) / 2);
				for (int i = 0; i < options.size(); i++) {
					int choice = i;
					String label = options.get(i);
					// Une option trop longue pour sa ligne se lit en entier dans l'infobulle.
					boolean cut = HdFonts.width(HdStyle.BOUTON, Hd.guiScale(), label) > (w - row - 10) * Hd.guiScale();
					addRenderableWidget(BookButton.gesture(rx + i / rows * (w + 6), from + i % rows * row, w, row, "e_plume", label, null,
						() -> send("vc decider " + choice))).tooltip(cut ? label : null);
				}
			}
			case "confirm" -> {
				String text = ClientState.str(p, "text");
				gesture(rx, lastRow() - 28, 28, "e_corbeau", "Envoyer", "Le joueur reçoit ce message tel quel.", () -> send("vc envoyer")).primary();
				gesture(rx, lastRow(), 28, "e_plume", "Modifier", "Écris autre chose à sa place.",
					go(() -> new TextInputScreen("Modifier le message", "Le texte que le joueur recevra à la place de celui proposé.", PromptScreen::new)
						.initial(text).submit("Envoyer", t -> "vc envoyer " + t)));
			}
			default -> {
			}
		}
	}

	// ------------------------------------------------------------------
	// Dessin
	// ------------------------------------------------------------------
	@Override
	protected void drawHd(Hd hd) {
		JsonObject p = prompt();
		if (p == null) {
			hd.text(HdStyle.TEXTE, "Rien ne t'attend pour l'instant.", hd.px(lx), hd.px(top + 4), Hd.INK);
			return;
		}
		switch (type()) {
			case "choose" -> drawChoose(hd, p);
			case "info" -> drawInfo(hd, p);
			case "grimoire" -> drawGrimoire(hd);
			case "vote" -> drawVote(hd, p);
			case "decide" -> {
				int y = me(hd, 60);
				HdText.paragraph(hd, HdStyle.TEXTE, ClientState.str(p, "question"), hd.px(lx), hd.px(y), hd.px(cw), Hd.INK, hd.u(HdText.pas() + 2),
					hd.px(bottom - y));
			}
			case "confirm" -> drawConfirm(hd, p);
			default -> {
			}
		}
	}

	/** Son portrait en haut de la page de gauche, en gardant keep unités dessous ; renvoie le haut du texte. */
	private int me(Hd hd, int keep) {
		Role role = role();
		if (role == null) {
			return top + 4;
		}
		int h = Math.max(48, Math.min(124, bottom - top - keep - 22));
		int y = plate(hd, role, role.displayName, lx, top - 4, h);
		hd.separator(hd.px(lx + 14), hd.px(y + 3), hd.px(cw - 28));
		return y + 9;
	}

	/** Combien désigner, et une ligne par joueur désigné, écrite dès qu'on clique son jeton. */
	private void drawChoose(Hd hd, JsonObject p) {
		int count = ClientState.num(p, "count", 1);
		int lines = Math.min(count, 4);
		int y = me(hd, 28 + 16 + lines * 17 + 10);
		hd.textCentered(STRONG, "Désigne " + count + " joueur" + (count > 1 ? "s" : ""), hd.px(lx) + hd.px(cw) / 2, hd.px(y), Hd.INK);
		y += 17;
		List<JsonObject> chosen = objects(p, "options").stream().filter(o -> ClientState.bool(o, "selected")).toList();
		int thin = Math.max(1, hd.u(0.5));
		for (int i = 0; i < lines && y + 15 <= lastRow(); i++) {
			hd.fill(hd.px(lx + 22), hd.px(y + 14), hd.px(lx + cw - 22), hd.px(y + 14) + thin, 0x907A3E30);
			if (i < chosen.size()) {
				String name = ClientState.str(chosen.get(i), "name");
				Faces.draw(hd, name, hd.px(lx + 24), hd.px(y + 1), hd.u(11), -1);
				hd.textMiddle(STRONG, hd.ellipsize(STRONG, name, hd.px(cw - 66)), hd.px(lx + 40), hd.px(y), hd.u(14), Hd.WINE);
			} else {
				hd.textMiddle(HdText.SERRE, "clique son jeton", hd.px(lx + 40), hd.px(y), hd.u(14), 0xFF9A8870);
			}
			y += 17;
		}
	}

	/** Ce que l'on apprend s'écrit sous les yeux du joueur, comme à la plume. */
	private void drawInfo(Hd hd, JsonObject p) {
		me(hd, 0);
		String text = String.valueOf(ClientState.str(p, "text"));
		if (!text.equals(inked)) {
			inked = text;
			inkedAt = Util.getMillis();
		}
		int y = heading(hd, ClientState.phase().equals("NIGHT") ? "Cette nuit" : "Une information", rx) + 6;
		HdStyle st = HdStyle.TEXTE.size(13);
		int pitch = hd.u(HdText.pas() + 5);
		List<String> lines = hd.wrap(st, text, hd.px(cw));
		int max = Math.max(1, (hd.px(lastRow() - 4) - hd.px(y)) / pitch);
		if (lines.size() > max) {
			// Un long texte se resserre plutôt que de se couper.
			st = HdText.SERRE;
			pitch = hd.u(HdText.pas());
			lines = hd.wrap(st, text, hd.px(cw));
		}
		long left = (Util.getMillis() - inkedAt) * INK_SPEED / 1000 + 4;
		int ty = hd.px(y);
		for (String l : lines) {
			if (left <= 0 || ty + pitch > hd.px(lastRow())) {
				break;
			}
			String shown = left >= l.length() ? l : l.substring(0, (int) left);
			HdGlyphs.text(hd, st, shown, hd.px(rx), ty, Hd.INK);
			if (left < l.length()) {
				// La plume suit la dernière lettre.
				int d = hd.u(13);
				hd.image(Theme.tex("roles/e_plume"), hd.px(rx) + hd.width(st, shown), ty - d / 3, d, d, 0xD0FFFFFF);
			}
			left -= l.length();
			ty += pitch;
		}
	}

	/** Le grimoire en toutes lettres : chaque joueur et son rôle, dans l'ordre des sièges. */
	private void drawGrimoire(Hd hd) {
		int y = heading(hd, "Qui est qui", lx);
		List<JsonObject> rows = objects(view(), "grimoire");
		int room = lastRow() - 2 - y;
		double step = Math.min(14, room / (double) Math.max(1, rows.size()));
		HdStyle st = step >= 11 ? HdText.SERRE : HdStyle.PETIT.size((float) Math.max(6, step * 0.9));
		for (int i = 0; i < rows.size(); i++) {
			JsonObject row = rows.get(i);
			JsonObject role = ClientState.obj(row, "role");
			int ty = hd.u(y + i * step);
			String name = hd.ellipsize(st, ClientState.str(row, "name"), hd.px(cw / 2 - 4));
			boolean alive = ClientState.bool(row, "alive") || !row.has("alive");
			int w = hd.text(st, name, hd.px(lx), ty, alive ? Hd.INK : 0xFF85786E);
			if (!alive) {
				hd.fill(hd.px(lx), ty + hd.lineHeight(st) / 2, hd.px(lx) + w, ty + hd.lineHeight(st) / 2 + Math.max(1, hd.u(0.5)), 0xFF85786E);
			}
			hd.textRight(st, hd.ellipsize(st, ClientState.str(role, "name"), hd.px(cw / 2 - 2)), hd.px(lx + cw), ty,
				"EVIL".equals(ClientState.str(role, "team")) ? Theme.EVIL : Theme.GOOD);
		}
	}

	private void drawConfirm(Hd hd, JsonObject p) {
		String to = ClientState.str(p, "to");
		int y = heading(hd, "Pour " + to, lx) + 2;
		HdText.paragraph(hd, HdStyle.TEXTE.size(12), "« " + ClientState.str(p, "text") + " »", hd.px(lx), hd.px(y), hd.px(cw), Hd.INK,
			hd.u(HdText.pas() + 4), hd.px(bottom - y));
		String truth = ClientState.str(p, "truth");
		if (truth != null) {
			int ty = heading(hd, "La vérité", rx) + 2;
			HdText.paragraph(hd, HdStyle.TEXTE, truth, hd.px(rx), hd.px(ty), hd.px(cw), Theme.BLOOD, hd.u(HdText.pas() + 2),
				hd.px(lastRow() - 32 - ty));
		}
	}

	/** L'accusé et le décompte à gauche ; à droite, l'aiguille qui passe de siège en siège. */
	private void drawVote(Hd hd, JsonObject p) {
		JsonObject vote = ClientState.obj(view(), "vote");
		String nominee = String.valueOf(ClientState.str(p, "nominee"));
		int cx = hd.px(lx) + hd.px(cw) / 2;
		int face = Math.max(30, Math.min(58, (lastRow() - top) / 3));
		Faces.framed(hd, nominee, cx - hd.px(face) / 2, hd.px(top + 2), hd.px(face), true);
		int y = top + face + 8;
		HdStyle big = HdStyle.TITRE.size(13);
		hd.textCentered(big, hd.ellipsize(big, "Exécuter " + nominee + " ?", hd.px(cw)), cx, hd.px(y), Hd.WINE);
		y += 19;
		// Une main par voix nécessaire : encrée quand elle est comptée.
		int count = ClientState.num(vote, "count", 0);
		int need = ClientState.num(vote, "threshold", 0);
		int hands = Math.max(need, count);
		if (hands > 0) {
			int d = Math.min(hd.u(18), (hd.px(cw) - hd.u(4)) / hands);
			int x = cx - d * hands / 2;
			for (int i = 0; i < hands; i++) {
				hd.image(Theme.tex("roles/e_main"), x + i * d + d / 10, hd.px(y), d * 8 / 10, d * 8 / 10, i < count ? -1 : 0x38FFFFFF);
			}
			y += (int) Math.ceil(d / (double) hd.scale()) + 2;
		}
		hd.textCentered(HdText.SERRE, count + " voix sur " + need + " nécessaires", cx, hd.px(y), count >= need && need > 0 ? Theme.BLOOD : Hd.INK_SOFT);
		if (ring != null) {
			needle(hd, ClientState.num(vote, "clockSeat", -1));
		}
	}

	/** L'aiguille : un trait du centre vers le jeton du siège en cours, doré à la pointe, arrêté avant le jeton. */
	private void needle(Hd hd, int seat) {
		int cx = hd.u(ring.cx());
		int cy = hd.u(ring.cy());
		if (seat >= 0 && seat < ring.seats().size()) {
			RingLayout.Seat at = ring.seats().get(seat);
			double dx = at.cx() - ring.cx();
			double dy = at.cy() - ring.cy();
			double len = Math.hypot(dx, dy);
			if (len > ring.size()) {
				double c = dx / len;
				double s = dy / len;
				int t = Math.max(2, hd.u(1.8));
				double tip = hd.u(len - ring.size() / 2.0 - 4);
				double mid = hd.u(Math.max(6, len - ring.size() / 2.0 - 16));
				HdGlyphs.line(hd, cx + c * hd.u(5), cy + s * hd.u(5), cx + c * mid, cy + s * mid, t, Theme.WINE);
				HdGlyphs.line(hd, cx + c * mid, cy + s * mid, cx + c * tip, cy + s * tip, t, Theme.GOLD);
			}
		}
		hd.disc(cx, cy, hd.u(5), 0xFF4A2A1A);
		hd.disc(cx, cy, hd.u(3.8), Theme.BRONZE);
	}
}
