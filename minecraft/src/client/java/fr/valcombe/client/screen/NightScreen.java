package fr.valcombe.client.screen;

import com.google.gson.JsonObject;

import fr.valcombe.client.ClientState;
import fr.valcombe.client.hd.Hd;
import fr.valcombe.client.hd.HdStyle;
import fr.valcombe.client.hd.HdText;
import fr.valcombe.client.ui.Theme;

import java.util.List;


/**
 * Nuit pas à pas : l'ordre de la nuit à gauche, la carte de l'étape en cours à droite
 * (qui se réveille, ce qu'il faut faire et dire, les mises en garde), et les actions à la main.
 */
public class NightScreen extends BookScreen {
	/** Texte de l'ordre de la nuit : une ligne toutes les 10 unités, comme avant. */
	private static final HdStyle ORDER = HdStyle.TEXTE.size(9.5f);
	private static final int ORDER_PITCH = 10;

	public NightScreen() {
		super("Nuit pas à pas");
	}

	@Override
	protected Chapter chapter() {
		return null;
	}

	private static String stepPlayer() {
		JsonObject ns = ClientState.obj(view(), "nightStep");
		String who = ns == null ? null : ClientState.str(ns, "player");
		return who == null || who.isEmpty() ? null : who;
	}

	/** Haut des boutons d'action (unités) : la carte de l'étape s'arrête au-dessus. */
	private int actionsTop;

	@Override
	protected void buildPages() {
		String who = stepPlayer();
		boolean night = ClientState.phase().equals("NIGHT");
		// Trois colonnes de boutons, de même largeur, sous la carte de l'étape, posées au plus bas : « Retour » prend la
		// case libre de la dernière rangée, et ce qu'il faut faire et dire garde toute la place au-dessus.
		int x = rx;
		int bw = (cw - 8) / 3;
		int rows = night && who != null ? 3 : 2;
		int y = bottom + 2 - rows * 20;
		actionsTop = y;
		if (night && who != null) {
			small(x + 2 * (bw + 4), y + 40, bw, "Retour", go(StorytellerScreen::new));
		} else {
			small(x + 2 * (bw + 4), y + 20, bw, "Retour", go(StorytellerScreen::new));
		}
		if (!night) {
			return; // le jour s'est levé : il ne reste que le retour au pupitre
		}
		boolean paused = ClientState.bool(view(), "paused");
		small(x, y, bw, "Précédente", () -> send("vc precedent"));
		small(x + bw + 4, y, bw, "Suivante", () -> send("vc suivant"));
		small(x + 2 * (bw + 4), y, bw, paused ? "Reprendre" : "Pause", () -> send("vc pause"));
		y += 20;
		if (who != null) {
			boolean awake = strings(view(), "awake").contains(who);
			small(x, y, bw, awake ? "Rendormir" : "Réveiller", () -> send((awake ? "vc rendormir " : "vc reveiller ") + who));
			small(x + bw + 4, y, bw, "Demander", () -> send("vc demander " + who + " 1"));
			small(x + 2 * (bw + 4), y, bw, "Montrer…",
				() -> minecraft.gui.setScreen(TextInputScreen.show(who, NightScreen::new)));
			y += 20;
			small(x, y, bw, "Rappels…", () -> minecraft.gui.setScreen(new TokenScreen(who, true)));
			small(x + bw + 4, y, bw, "Sa fiche", () -> minecraft.gui.setScreen(new SeatScreen(who)));
		}
	}

	/** Trois boutons par rangée sur une page : leur libellé est un peu plus petit, pour se lire en entier. */
	private void small(int x, int y, int w, String label, Runnable action) {
		button(x, y, w, label, action).style(HdStyle.BOUTON.size(9));
	}

	@Override
	protected void drawHd(Hd hd) {
		JsonObject v = view();
		if (!ClientState.phase().equals("NIGHT")) {
			hd.text(HdStyle.SECTION, "Le jour s'est levé.", hd.px(lx), hd.px(top), Hd.WINE);
			return;
		}
		HdStyle dense = HdText.SERRE;
		int pitch = hd.u(HdText.pas());
		// Ordre de la nuit
		int x = lx + 2;
		int y = heading(hd, "Nuit " + ClientState.num(v, "night", 0), lx) + 1;
		List<JsonObject> order = objects(v, "nightOrder");
		int max = Math.max(1, (bottom - y) / ORDER_PITCH);
		int current = 0;
		for (int i = 0; i < order.size(); i++) {
			if (ClientState.num(order.get(i), "state", 1) == 0) {
				current = i;
			}
		}
		int from = Math.max(0, Math.min(order.size() - max, current - max / 2));
		for (int i = from; i < order.size() && i < from + max; i++) {
			JsonObject e = order.get(i);
			int state = ClientState.num(e, "state", 1);
			String who = ClientState.str(e, "player");
			// En cours : flèche et surlignage ; fait : coche (dessinée) ; à venir : point.
			String line = (state == 0 ? "▶ " : state < 0 ? "✔ " : "· ") + ClientState.str(e, "title")
				+ (who == null || who.isEmpty() ? "" : " · " + who);
			int ly = hd.px(y) - hd.u(1.5);
			if (state == 0) {
				hd.fill(hd.px(x - 2), ly, hd.px(lx + cw), ly + hd.u(ORDER_PITCH), 0x30B08D57);
			}
			HdText.line(hd, ORDER, line, hd.px(x), ly + (hd.u(ORDER_PITCH) - hd.lineHeight(ORDER)) / 2, hd.px(cw - 4),
				state == 0 ? Theme.WINE : state < 0 ? Theme.ASH : Theme.INK);
			y += ORDER_PITCH;
		}
		if (order.isEmpty()) {
			hd.text(dense, "Plus aucun réveil.", hd.px(x), hd.px(y), Hd.INK_SOFT);
		}

		// L'étape en cours, sur la page de droite
		int cy = hd.px(top - 1);
		JsonObject ns = ClientState.obj(v, "nightStep");
		int px0 = hd.px(rx);
		int pwPx = hd.px(cw);
		if (ns == null) {
			HdText.paragraph(hd, dense, "Aucune étape en cours : la nuit s'achève, ou le prochain réveil arrive.", px0, cy, pwPx,
				Hd.INK_SOFT, pitch);
			return;
		}
		String who = ClientState.str(ns, "player");
		HdText.line(hd, HdStyle.FORT, ClientState.str(ns, "title") + (who == null || who.isEmpty() ? "" : " · " + who), px0, cy, pwPx,
			Hd.WINE);
		cy += hd.u(14);
		String wait = ClientState.str(ns, "waiting");
		boolean waiting = wait != null && !wait.isEmpty();
		boolean paused = ClientState.bool(v, "paused");
		if (waiting || paused) {
			// Une seule ligne pour les deux : ce qu'il faut faire et dire a besoin de la place.
			HdText.line(hd, dense, (paused ? "En pause. " : "") + (waiting ? "On attend : " + wait : ""), px0, cy, pwPx,
				paused ? Theme.BLOOD : Hd.BRONZE_INK);
			cy += pitch + hd.u(1);
		}
		int limit = hd.px(actionsTop - 4);
		for (String a : strings(ns, "alerts")) {
			cy += HdText.paragraph(hd, dense, "⚠ " + a, px0, cy, pwPx, Theme.BLOOD, pitch, Math.max(pitch, limit - cy)) + hd.u(2);
		}
		cy += hd.u(2);
		int needed = HdText.lines(hd, dense, ClientState.str(ns, "todo"), pwPx) * pitch;
		if (cy + hd.u(13) + needed <= limit + pitch - hd.lineHeight(dense)) {
			hd.text(HdStyle.FORT.size(10), "À faire et à dire", px0, cy, Hd.INK);
			cy += hd.u(13);
		} // sinon, le titre laisse sa ligne à la consigne
		HdText.paragraph(hd, dense, ClientState.str(ns, "todo"), px0, cy, pwPx, Hd.INK, pitch, Math.max(hd.lineHeight(dense), limit - cy));
	}
}
