package fr.valcombe.client;

import fr.valcombe.client.hd.Hd;
import fr.valcombe.client.hd.HdStyle;

import java.util.List;

/**
 * Le bandeau des grandes annonces (« Jour 2 », « Victoire du bien », « Le Conteur te montre ») : une bande sombre à
 * filets d'or au tiers de l'écran, le titre en capitales gravées et sa précision dessous, qui apparaît et s'efface en
 * douceur. Il remplace le grand titre pixelisé de Minecraft chez les joueurs qui ont le mod.
 */
public final class Banner {
	private static final long FADE_IN = 350;
	private static final long FADE_OUT = 700;
	private static String title = "";
	private static String subtitle = "";
	private static long shownAt = -1;
	private static long stay;

	private Banner() {
	}

	/** Une nouvelle annonce remplace celle en cours. */
	public static void show(String t, String sub) {
		title = t == null ? "" : t;
		subtitle = sub == null ? "" : sub;
		shownAt = net.minecraft.util.Util.getMillis();
		// Le temps de lire : un peu plus long quand la précision l'est.
		stay = Math.min(7000, 2800 + 45L * subtitle.length());
	}

	/** Le titre et la précision affichés en ce moment, vide si aucune annonce n'est à l'écran (tests en jeu). */
	public static String current() {
		boolean on = shownAt >= 0 && net.minecraft.util.Util.getMillis() - shownAt < FADE_IN + stay + FADE_OUT;
		return on ? title + " " + subtitle : "";
	}

	/** Oublie l'annonce (déconnexion). */
	public static void clear() {
		shownAt = -1;
	}

	/**
	 * under : bas du tableau des accusations, que la bande ne recouvre pas (0 : pas de tableau). low : la révélation se
	 * joue sur la place, la bande descend pour laisser voir les personnages.
	 */
	static void draw(Hd hd, int guiWidth, int guiHeight, int under, boolean low) {
		if (shownAt < 0) {
			return;
		}
		long t = net.minecraft.util.Util.getMillis() - shownAt;
		long total = FADE_IN + stay + FADE_OUT;
		if (t >= total) {
			shownAt = -1;
			return;
		}
		float a = t < FADE_IN ? t / (float) FADE_IN : t > FADE_IN + stay ? (total - t) / (float) FADE_OUT : 1f;
		a = a * a * (3 - 2 * a); // entrée et sortie adoucies
		int w = hd.px(guiWidth);
		HdStyle big = title.length() <= 14 ? HdStyle.GRAND_TITRE.size(26) : HdStyle.GRAND_TITRE;
		HdStyle small = HdStyle.TEXTE.size(12);
		int maxText = Math.min(w - hd.u(40), hd.u(420));
		List<String> lines = subtitle.isEmpty() ? List.of() : hd.wrap(small, subtitle, maxText);
		if (lines.size() > 3) {
			lines = List.of(lines.get(0), lines.get(1), hd.ellipsize(small, lines.get(2) + " …", maxText));
		}
		int titleH = title.isEmpty() ? 0 : hd.lineHeight(big);
		int bandH = hd.u(14) + titleH + (lines.isEmpty() ? 0 : hd.u(4) + lines.size() * hd.lineHeight(small)) + hd.u(14);
		int height = hd.px(guiHeight);
		int top = low ? height * 7 / 10 - bandH / 2 : height / 3 - bandH / 2;
		if (under > 0) {
			top = Math.min(Math.max(top, under + hd.u(8)), height * 6 / 10);
		}
		// La bande glisse un peu vers le bas en entrant.
		top += (int) ((1 - a) * -hd.u(6));
		int shade = (int) (a * 200);
		int mid = w / 2;
		int half = Math.min(w / 2, maxText / 2 + hd.u(60));
		// Bande sombre qui s'estompe vers les bords
		hd.gradient(mid - half, top, mid + half, top + bandH, color(shade, 0x140A0C), color(shade, 0x0A0508));
		for (int i = 0; i < 12; i++) {
			int fade = shade * i / 12;
			hd.fill(mid - half - hd.u(60) + i * hd.u(5), top, mid - half - hd.u(60) + (i + 1) * hd.u(5), top + bandH, color(fade, 0x140A0C));
			hd.fill(mid + half + hd.u(60) - (i + 1) * hd.u(5), top, mid + half + hd.u(60) - i * hd.u(5), top + bandH, color(fade, 0x140A0C));
		}
		int gold = (int) (a * 255);
		int line = Math.max(1, hd.u(0.75));
		hd.fill(mid - half, top, mid + half, top + line, color(gold, 0xD9B45A));
		hd.fill(mid - half, top + bandH - line, mid + half, top + bandH, color(gold, 0xD9B45A));
		int y = top + hd.u(14);
		if (!title.isEmpty()) {
			hd.textShadow(big, title, mid - hd.width(big, title) / 2, y, color(gold, 0xE8C66A), color(gold * 3 / 4, 0x05030A));
			y += titleH + hd.u(4);
		}
		for (String l : lines) {
			hd.textShadow(small, l, mid - hd.width(small, l) / 2, y, color(gold, 0xF2E6C9), color(gold * 3 / 4, 0x05030A));
			y += hd.lineHeight(small);
		}
	}

	private static int color(int alpha, int rgb) {
		return Math.max(0, Math.min(255, alpha)) << 24 | rgb & 0xFFFFFF;
	}
}
