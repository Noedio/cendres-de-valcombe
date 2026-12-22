package fr.valcombe.client.screen;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import fr.valcombe.client.ClientState;
import fr.valcombe.client.hd.Hd;
import fr.valcombe.client.hd.BookButton;
import fr.valcombe.client.hd.HdStyle;
import fr.valcombe.client.hd.HdToken;
import fr.valcombe.client.hd.RingLayout;
import fr.valcombe.rules.Role;

import java.util.ArrayList;
import java.util.List;

/**
 * La veillée : la partie finie se rejoue sur le cercle, temps par temps. Celui qui agit porte un anneau doré, un trait
 * va vers ceux qu'il vise, les morts tombent quand ils sont tombés. Page de gauche, le récit, les moments clés à un clic
 * et les commandes ; page de droite, le cercle.
 */
public class VigilScreen extends BookScreen {
	/** Le temps laissé pour lire une ligne : un socle, plus un peu par lettre. */
	private static final int READ_BASE = 26;
	private static final double READ_LETTER = 0.75;

	private int beat;
	private boolean playing = true;
	private int left;
	private RingLayout.Result ring;

	public VigilScreen() {
		super("La veillée");
	}

	/** Y a-t-il une partie finie à rejouer ? */
	public static boolean available(JsonObject view) {
		JsonObject v = ClientState.obj(view, "veillee");
		return v != null && ClientState.obj(view, "lastGame") != null && !objects(v, "temps").isEmpty();
	}

	private static List<JsonObject> beats() {
		JsonObject v = ClientState.obj(view(), "veillee");
		return v == null ? List.of() : objects(v, "temps");
	}

	private static List<Integer> seats(JsonObject beat, String key) {
		List<Integer> out = new ArrayList<>();
		if (beat != null && beat.has(key)) {
			for (JsonElement e : beat.getAsJsonArray(key)) {
				out.add(e.getAsInt());
			}
		}
		return out;
	}

	private JsonObject current() {
		List<JsonObject> all = beats();
		return all.isEmpty() ? null : all.get(Math.clamp(beat, 0, all.size() - 1));
	}

	private static String line(JsonObject beat) {
		List<String> log = strings(view(), "chronicle");
		int i = beat == null ? -1 : (int) ClientState.num(beat, "l", -1);
		return i < 0 || i >= log.size() ? "" : log.get(i);
	}

	private static boolean heading(String line) {
		return line.startsWith("La nuit ") && line.endsWith(" tombe.") || line.startsWith("Le jour ") && line.endsWith(" se lève.");
	}

	/** La nuit ou le jour où l'on en est : « Nuit 2 », « Jour 3 ». */
	private static String chapter(int beat) {
		List<JsonObject> all = beats();
		for (int i = Math.min(beat, all.size() - 1); i >= 0; i--) {
			String l = line(all.get(i));
			if (heading(l)) {
				String s = l.substring(3).replace(" tombe.", "").replace(" se lève.", "");
				return Character.toUpperCase(s.charAt(0)) + s.substring(1);
			}
		}
		return "Avant la première nuit";
	}

	@Override
	protected Chapter chapter() {
		return null;
	}

	/** Haut des moments clés, en unités : le récit s'arrête au-dessus. */
	private int keysTop;

	@Override
	protected void buildPages() {
		if (left <= 0) {
			left = reading();
		}
		JsonObject g = ClientState.obj(view(), "lastGame");
		JsonObject lies = ClientState.obj(ClientState.obj(view(), "veillee"), "mensonges");
		JsonObject now = current();
		int actor = now == null ? -1 : (int) ClientState.num(now, "a", -1);
		List<Integer> dead = seats(now, "m");
		List<JsonObject> players = g == null ? List.of() : objects(g, "players");
		List<String> names = players.stream().map(p -> String.valueOf(ClientState.str(p, "name"))).toList();
		ring = null;
		if (!names.isEmpty()) {
			ring = ring(names, top, bottom - 8);
			for (int i = 0; i < players.size(); i++) {
				JsonObject p = players.get(i);
				String claimed = lies == null ? null : ClientState.str(lies, names.get(i));
				String believed = ClientState.str(p, "believed");
				RingLayout.Seat s = ring.seats().get(i);
				token(new HdToken(s.cx(), s.cy(), ring.size(), names.get(i), ClientState.str(p, "role"), ClientState.str(p, "team"),
					!dead.contains(i), i == actor, null).seat(s)
					.tooltip(names.get(i) + " : " + ClientState.str(p, "roleName")
						+ (believed != null ? " (se croyait " + believed + ")" : "")
						+ (claimed != null ? ". A menti : se disait " + claimed : "")));
			}
		}
		// Les commandes, au bas du récit : d'une nuit à l'autre, d'un temps à l'autre, et la lecture au milieu.
		int by = bottom - 32;
		int mid = lx + cw / 2;
		link(lx, by, 24, "«", () -> go(nightFrom(-1), playing)).style(HdStyle.FORT.size(14)).tooltip("Nuit d'avant");
		link(lx + 28, by, 24, "‹", () -> go(beat - 1, false)).style(HdStyle.FORT.size(16)).tooltip("Un temps en arrière");
		button(mid - (cw - 112) / 2, by - 2, cw - 112, playing ? "Pause" : beat >= beats().size() - 1 ? "Revoir" : "Lecture", this::toggle).primary();
		link(lx + cw - 52, by, 24, "›", () -> go(beat + 1, false)).style(HdStyle.FORT.size(16)).tooltip("Un temps en avant");
		link(lx + cw - 24, by, 24, "»", () -> go(nightFrom(1), playing)).style(HdStyle.FORT.size(14)).tooltip("Nuit d'après");
		int half = (cw - 6) / 2;
		link(lx, bottom - 13, half, "Chronique", go(ChronicleScreen::new));
		link(lx + half + 6, bottom - 13, half, "Fermer", this::onClose);
		// Les moments clés, au-dessus des commandes : chacun mène droit à son temps.
		List<JsonObject> keys = objects(ClientState.obj(view(), "veillee"), "cles");
		int n = Math.min(Math.min(4, keys.size()), Math.max(0, (by - top - 90) / 18));
		keysTop = by - 8 - n * 18;
		for (int i = 0; i < n; i++) {
			JsonObject k = keys.get(i);
			int target = beatOf(ClientState.num(k, "l", -1));
			BookButton b = gesture(lx, keysTop + i * 18, 18, "e_etoile", ClientState.str(k, "pourquoi"), null, () -> go(target, false));
			b.chosen(target == beat);
		}
	}

	/** Le rôle de celui qui agit à ce temps, ou null. */
	private static Role acting(JsonObject beat) {
		int actor = ClientState.num(beat, "a", -1);
		List<JsonObject> players = objects(ClientState.obj(view(), "lastGame"), "players");
		return actor < 0 || actor >= players.size() ? null : NotebookScreen.roleOf(ClientState.str(players.get(actor), "role"));
	}

	private static int beatOf(int line) {
		List<JsonObject> all = beats();
		for (int i = 0; i < all.size(); i++) {
			if ((int) ClientState.num(all.get(i), "l", -1) >= line) {
				return i;
			}
		}
		return all.size() - 1;
	}

	/** Le premier temps de la nuit d'avant (-1) ou d'après (1) ; sans autre nuit, le début ou la fin. */
	private int nightFrom(int way) {
		List<JsonObject> all = beats();
		for (int i = beat + way; i >= 0 && i < all.size(); i += way) {
			if (line(all.get(i)).startsWith("La nuit ")) {
				return i;
			}
		}
		return way < 0 ? 0 : all.size() - 1;
	}

	private int reading() {
		return READ_BASE + (int) (line(current()).length() * READ_LETTER);
	}

	private void go(int to, boolean keepPlaying) {
		beat = Math.clamp(to, 0, Math.max(0, beats().size() - 1));
		playing = keepPlaying;
		left = reading();
		rebuildSoon();
	}

	private void toggle() {
		if (!playing && beat >= beats().size() - 1) {
			go(0, true);
			return;
		}
		playing = !playing;
		left = reading();
		rebuildSoon();
	}

	@Override
	public void tick() {
		super.tick();
		if (playing && --left <= 0) {
			int last = beats().size() - 1;
			go(beat + 1, beat + 1 < last);
		}
	}

	@Override
	protected void drawHd(Hd hd) {
		JsonObject now = current();
		int mid = hd.px(lx) + hd.px(cw) / 2;
		if (now == null) {
			hd.textCentered(HdStyle.TEXTE, "Aucune partie à rejouer.", mid, hd.px(top + 6), Hd.INK);
			return;
		}
		int y = heading(hd, chapter(beat), lx) + 2;
		String text = line(now);
		if (!heading(text)) {
			// « Nuit 2, La Goule : Léa → Hugo » : la nuit est déjà en titre.
			text = text.replaceFirst("^Nuit \\d+, ", "");
			HdStyle st = HdStyle.TEXTE.size(13);
			List<String> lines = hd.wrap(st, text, hd.px(cw));
			int pitch = hd.u(fr.valcombe.client.hd.HdText.pas() + 4);
			int textH = Math.min(lines.size(), 5) * pitch;
			Role role = acting(now);
			int h = Math.min(110, (hd.px(keysTop - y - 6) - textH) / hd.scale());
			if (role != null && h >= 34) {
				portrait(hd, role, mid - hd.px(h) * 2 / 5, hd.px(y), hd.px(h) * 4 / 5, hd.px(h));
				y += h + 3;
			}
			int ty = hd.px(y);
			for (String l : lines) {
				if (ty + pitch > hd.px(keysTop)) {
					break;
				}
				hd.textCentered(st, l, mid, ty, Hd.INK);
				ty += pitch;
			}
		} else {
			// Une nuit tombe ou un jour se lève : l'astre, en grand.
			int d = hd.px(Math.min(90, keysTop - y - 10));
			hd.image(fr.valcombe.client.ui.Theme.tex(text.startsWith("La nuit") ? "moon" : "sun"), mid - d / 2, hd.px(y) + (hd.px(keysTop - y) - d) / 2, d, d, -1);
		}
		int actor = (int) ClientState.num(now, "a", -1);
		if (ring != null) {
			for (int t : seats(now, "c")) {
				if (t < ring.seats().size()) {
					trail(hd, actor, ring.seats().get(t));
				}
			}
		}
		// Où l'on en est dans la partie.
		int x0 = hd.px(rx);
		int x1 = hd.px(rx + cw);
		int by = hd.px(bottom + 1);
		hd.fill(x0, by - hd.u(1.5), x1, by, 0x406E4F22);
		hd.fill(x0, by - hd.u(1.5), x0 + (int) ((x1 - x0) * (beat + 1L) / Math.max(1, beats().size())), by, Hd.WINE);
	}

	/** Un pointillé de celui qui agit (ou du milieu du cercle) vers celui qu'il vise, terminé par un point plein. */
	private void trail(Hd hd, int actor, RingLayout.Seat to) {
		double x0 = ring.cx();
		double y0 = ring.cy();
		double start = 0;
		if (actor >= 0 && actor < ring.seats().size()) {
			x0 = ring.seats().get(actor).cx();
			y0 = ring.seats().get(actor).cy();
			start = ring.size() / 2.0 + 3;
		}
		double dx = to.cx() - x0;
		double dy = to.cy() - y0;
		double length = Math.hypot(dx, dy);
		double end = length - ring.size() / 2.0 - 4;
		for (double d = start; d < end - 3; d += 5) {
			hd.disc(hd.u(x0 + dx / length * d), hd.u(y0 + dy / length * d), Math.max(1, hd.u(0.9)), Hd.WINE);
		}
		if (end > start) {
			hd.disc(hd.u(x0 + dx / length * end), hd.u(y0 + dy / length * end), hd.u(2.4), Hd.WINE);
		}
	}
}
