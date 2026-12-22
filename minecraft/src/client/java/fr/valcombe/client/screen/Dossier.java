package fr.valcombe.client.screen;

import com.google.gson.JsonObject;

import fr.valcombe.client.ClientState;
import fr.valcombe.client.hd.Faces;
import fr.valcombe.client.hd.Hd;
import fr.valcombe.client.hd.HdStyle;
import fr.valcombe.client.hd.HdText;
import fr.valcombe.client.hd.HdTokenArt;
import fr.valcombe.rules.Role;
import fr.valcombe.rules.Team;

import java.util.ArrayList;
import java.util.List;

/**
 * Tout ce que l'on sait d'un joueur, sur une page : son visage, s'il vit, ce qu'il a annoncé, et ce que le carnet en dit
 * (confiance, rôle prêté, note), puis ses accusations du jour. On le lit au moment de choisir quelqu'un, sans avoir à rouvrir le carnet.
 */
final class Dossier {
	private Dossier() {
	}

	/** Dessine le dossier dans la zone donnée, en unités. */
	static void draw(Hd hd, String name, int x, int y, int w, int h) {
		JsonObject seat = NotebookScreen.seat(name);
		boolean alive = seat == null || ClientState.bool(seat, "alive");
		int face = Math.max(24, Math.min(44, h / 4));
		Faces.framed(hd, name, hd.px(x + 3), hd.px(y + 3), hd.px(face), alive);
		int tx = x + face + 12;
		int tw = w - face - 12;
		HdStyle big = HdStyle.FORT.size(14);
		int ty = y + Math.max(0, (face - 36) / 2);
		hd.text(big, hd.ellipsize(big, name, hd.px(tw)), hd.px(tx), hd.px(ty), Hd.INK);
		String state = alive ? "En vie" : ClientState.bool(seat, "ghostVote") ? "Mort, garde un dernier vote" : "Mort, a rendu son dernier vote";
		HdText.line(hd, HdText.SERRE, state, hd.px(tx), hd.px(ty + 17), hd.px(tw), alive ? 0xFF3B6B35 : 0xFF8A2A2A);
		String claim = NotebookScreen.claimOf(name);
		HdText.line(hd, HdText.SERRE, claim.isEmpty() ? "N'a rien annoncé" : "Se dit « " + claim + " »", hd.px(tx), hd.px(ty + 28), hd.px(tw), Hd.INK_SOFT);
		int row = y + face + 12;
		hd.separator(hd.px(x + 10), hd.px(row), hd.px(w - 20));
		row += 7;
		NotebookScreen.Page page = NotebookScreen.page(name);
		int d = hd.u(12);
		NotebookScreen.sign(hd, page.trust, hd.px(x + 2), hd.px(row), d, true);
		hd.textMiddle(HdText.SERRE, page.trust == 0 ? "Tu n'as pas encore d'avis" : "Dans ton carnet : " + NotebookScreen.TRUST[page.trust].toLowerCase(),
			hd.px(x + 18), hd.px(row), d, Hd.INK);
		row += 16;
		Role guess = NotebookScreen.roleOf(page.guess);
		if (guess != null) {
			HdTokenArt.draw(hd, hd.px(x + 1), hd.px(row), hd.u(14), guess.name(), Team.of(guess).name(), true, false, false);
			hd.textMiddle(HdText.SERRE, "Tu penses : " + guess.displayName, hd.px(x + 18), hd.px(row), hd.u(14), Hd.INK);
			row += 18;
		}
		if (page.note != null && !page.note.isBlank()) {
			int used = HdText.paragraph(hd, HdText.SERRE, "« " + page.note.strip() + " »", hd.px(x + 2), hd.px(row), hd.px(w - 4), Hd.INK_SOFT,
				hd.u(HdText.pas()), hd.px(Math.min(3 * HdText.pas() + 2, y + h - row)));
			row += used / hd.scale() + 4;
		}
		today(hd, name, x, row, w, y + h);
	}

	/** Ce qu'il a fait et subi depuis ce matin : les accusations et leurs voix. */
	private static void today(Hd hd, String name, int x, int y, int w, int end) {
		List<String> lines = new ArrayList<>();
		for (JsonObject n : BaseScreen.objects(ClientState.obj(ClientState.view(), "today"), "nominations")) {
			String by = ClientState.str(n, "by");
			String target = ClientState.str(n, "target");
			int votes = ClientState.num(n, "votes", -1);
			String count = votes < 0 ? "" : ", " + votes + " voix";
			if (name.equals(by)) {
				lines.add("A accusé " + target + count);
			}
			if (name.equals(target)) {
				lines.add("Accusé par " + by + count);
			}
		}
		if (y + 14 + HdText.pas() > end) {
			return;
		}
		HdStyle head = HdStyle.SECTION.size(9);
		hd.text(head, "Aujourd'hui", hd.px(x + 2), hd.px(y + 2), Hd.WINE);
		y += 15;
		if (lines.isEmpty()) {
			lines.add("Ni accusateur, ni accusé.");
		}
		for (String l : lines) {
			if (y + HdText.pas() > end) {
				break;
			}
			HdText.line(hd, HdText.SERRE, l, hd.px(x + 2), hd.px(y), hd.px(w - 4), Hd.INK);
			y += HdText.pas();
		}
	}
}
