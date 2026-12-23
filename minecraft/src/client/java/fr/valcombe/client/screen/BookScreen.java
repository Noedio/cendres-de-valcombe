package fr.valcombe.client.screen;

import com.google.gson.JsonObject;
import com.mojang.blaze3d.platform.InputConstants;

import fr.valcombe.client.Ambience;
import fr.valcombe.client.ClientState;
import fr.valcombe.client.hd.BookButton;
import fr.valcombe.client.hd.Hd;
import fr.valcombe.client.hd.HdScreen;
import fr.valcombe.client.hd.HdSprites;
import fr.valcombe.client.hd.HdStyle;
import fr.valcombe.client.hd.HdText;
import fr.valcombe.client.hd.HdTokenArt;
import fr.valcombe.client.hd.RingLayout;
import fr.valcombe.client.hd.SeatRing;
import fr.valcombe.client.ui.Theme;
import fr.valcombe.rules.Role;
import fr.valcombe.rules.Team;

import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.util.Util;

/**
 * Le livre du joueur : un livre relié de cuir, ouvert sur deux pages, avec un signet par chapitre (la partie, le carnet,
 * les rôles, le récit, le reste). On passe d'un chapitre à l'autre par les signets ou par Page précédente et Page
 * suivante, et la page se tourne.
 *
 * <p>Un écran du livre place ses éléments dans deux colonnes, en unités d'interface : la page de gauche commence en
 * (lx, top), celle de droite en (rx, top), toutes deux larges de cw et finissant à bottom.
 */
public abstract class BookScreen extends HdScreen {
	/** Les chapitres, dans l'ordre des signets, avec la couleur de leur tissu. */
	protected enum Chapter {
		PARTIE("La partie", 0xFFA8323A), CARNET("Mon carnet", 0xFF3E6A9C), ROLES("Les rôles", 0xFF4E7D46),
		RECIT("Le récit", 0xFFB07C2C), AUTRES("Autres gestes", 0xFF76568C);

		final String label;
		final int tint;

		Chapter(String label, int tint) {
			this.label = label;
			this.tint = tint;
		}

		Screen open() {
			return switch (this) {
				case PARTIE -> new MainScreen();
				case CARNET -> new NotebookScreen();
				case ROLES -> new SheetsScreen();
				// En partie : ce qui s'est dit ; sinon la chronique de la dernière partie.
				case RECIT -> ClientState.phase().equals("LOBBY") || ClientState.phase().equals("ENDED") ? new ChronicleScreen()
					: new DayScreen();
				case AUTRES -> new MainScreen(true);
			};
		}
	}

	/** Durée d'une page qui se tourne, en millisecondes. */
	private static final long TURN = 260;
	private static long turnedAt;
	private static boolean forward;

	/** Page de gauche, page de droite, largeur d'une colonne, haut et bas du texte, en unités. */
	protected int lx;
	protected int rx;
	protected int cw;
	protected int top;
	protected int bottom;

	protected BookScreen(String title) {
		super(title);
		if (!(net.minecraft.client.Minecraft.getInstance().gui.screen() instanceof HdScreen)) {
			turn(true); // on ouvre le livre
		}
	}

	/** Le chapitre de cet écran, ou null pour un livre sans signets (le journal du Conteur). */
	protected abstract Chapter chapter();

	/** Le titre est-il écrit sur un bandeau au-dessus du livre ? Sinon, les signets en tiennent lieu. */
	protected boolean titled() {
		return chapter() == null;
	}

	/** Place les éléments des deux pages. */
	protected abstract void buildPages();

	@Override
	protected int[] panelSize() {
		return new int[] {470, 290};
	}

	@Override
	protected final void build() {
		lx = px + 6 + 13;
		rx = px + pw / 2 + 11;
		cw = pw / 2 - 6 - 13 - 11;
		top = py + 5 + 10;
		bottom = py + ph - 5 - 12;
		if (chapter() != null) {
			Chapter[] all = Chapter.values();
			int gap = 3;
			int x = px + 20;
			int w = Math.min(84, (pw - 40 - (all.length - 1) * gap) / all.length);
			for (Chapter c : all) {
				addRenderableWidget(BookButton.ribbon(x, py - 12, w, 17, c.label, c.tint, c == chapter(), () -> turnTo(c)));
				x += w + gap;
			}
		}
		buildPages();
	}

	/** Tourne le livre jusqu'à un chapitre. */
	private void turnTo(Chapter c) {
		if (c == chapter() && getClass() == c.open().getClass()) {
			return;
		}
		turn(c.ordinal() >= chapter().ordinal());
		minecraft.gui.setScreen(c.open());
	}

	/** Lance l'animation et le bruit d'une page qui se tourne. */
	protected static void turn(boolean toNext) {
		turnedAt = Util.getMillis();
		forward = toNext;
		Ambience.play("parchemin", 0.35f, toNext ? 1.15f : 1.05f);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		int code = event.input();
		if (chapter() != null && (code == InputConstants.KEY_PAGEUP || code == InputConstants.KEY_PAGEDOWN)) {
			int to = chapter().ordinal() + (code == InputConstants.KEY_PAGEUP ? -1 : 1);
			if (to >= 0 && to < Chapter.values().length) {
				turnTo(Chapter.values()[to]);
			}
			return true;
		}
		return super.keyPressed(event);
	}

	// ------------------------------------------------------------------
	// Dessin du livre
	// ------------------------------------------------------------------
	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		try (Hd hd = Hd.begin(g)) {
			hd.shade();
			int x = hd.px(px);
			int y = hd.px(py);
			int w = hd.px(pw);
			int h = hd.px(ph);
			for (int i = 4; i >= 1; i--) {
				hd.fill(x + hd.u(i), y + h - hd.u(2), x + w - hd.u(i), y + h + hd.u(i), 0x28000000);
			}
			hd.sprite(HdSprites.LIVRE_COUVERTURE, x, y, w, h);
			page(hd, false, 1);
			page(hd, true, 1);
			candle(hd);
			if (titled()) {
				hd.banner(getTitle().getString(), hd.px(px + pw / 2), hd.px(py) - hd.u(9));
			}
			drawHd(hd);
		}
	}

	/** La nuit, le livre se lit à la bougie : les pages s'assombrissent sur les bords et la lueur vacille au milieu. */
	private void candle(Hd hd) {
		if (!ClientState.phase().equals("NIGHT")) {
			return;
		}
		int x = hd.px(px + 6);
		int y = hd.px(py + 5);
		int w = hd.px(pw - 12);
		int h = hd.px(ph - 10);
		hd.fill(x, y, x + w, y + h, 0x42281608);
		double t = Util.getMillis() / 1000.0;
		double flicker = 0.88 + 0.07 * Math.sin(t * 5.3) + 0.05 * Math.sin(t * 13.1 + 1.7);
		hd.clip(x, y, x + w, y + h);
		int gw = w * 13 / 10;
		int gh = h * 15 / 10;
		hd.image(HdSprites.LUEUR, x + (w - gw) / 2, y + (h - gh) / 2, gw, gh, (int) (0x66 * flicker) << 24 | 0xFFC46A);
		hd.unclip();
	}

	/** Une page blanche ; k : sa largeur visible, de 1 (à plat) à 0 (sur la tranche), pour la page qui se tourne. */
	private void page(Hd hd, boolean right, double k) {
		int mid = hd.px(px + pw / 2);
		int full = hd.px(pw / 2 - 6);
		int w = (int) Math.round(full * k);
		int y = hd.px(py + 5);
		int h = hd.px(ph - 10);
		int x = right ? mid : mid - w;
		int e = hd.u(1);
		hd.tile(HdSprites.PARCHEMIN, right ? x : x + e, y + e, w - e, h - 2 * e);
		hd.sprite(right ? HdSprites.LIVRE_PAGE_DROITE : HdSprites.LIVRE_PAGE_GAUCHE, x, y, w, h);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		super.extractRenderState(g, mouseX, mouseY, partialTick);
		long t = Util.getMillis() - turnedAt;
		if (t < 0 || t >= TURN) {
			return;
		}
		// Première moitié : la page se lève d'un côté, l'autre est encore blanche ; seconde moitié : elle se pose.
		double p = t / (double) TURN;
		g.nextStratum();
		try (Hd hd = Hd.begin(g)) {
			boolean far = !forward;
			if (p < 0.5) {
				page(hd, far, 1);
				page(hd, !far, Math.cos(p * Math.PI));
			} else {
				page(hd, far, Math.sin((p - 0.5) * Math.PI));
			}
		}
	}

	// ------------------------------------------------------------------
	// Outils des pages
	// ------------------------------------------------------------------
	/** Titre d'une page, centré dans sa colonne, avec son ornement ; renvoie le haut du contenu, en unités. */
	protected int heading(Hd hd, String text, int x) {
		hd.textCentered(HdStyle.TITRE.size(12), hd.ellipsize(HdStyle.TITRE.size(12), text, hd.px(cw)), hd.px(x) + hd.px(cw) / 2, hd.px(top - 1), Hd.WINE);
		hd.separator(hd.px(x + 10), hd.px(top + 18), hd.px(cw - 20));
		return top + HEADING;
	}

	/** Hauteur d'un titre de page et de son ornement. */
	protected static final int HEADING = 24;

	/** Petit bouton d'encre. */
	protected BookButton link(int x, int y, int w, String label, Runnable action) {
		return addRenderableWidget(BookButton.link(x, y, w, 15, label, action));
	}

	/** Un geste sur toute la largeur d'une page : emblème, libellé, explication. */
	protected BookButton gesture(int x, int y, int h, String icon, String label, String hint, Runnable action) {
		return addRenderableWidget(BookButton.gesture(x, y, cw, h, icon, label, hint, action));
	}

	/** Le cercle des joueurs sur la page de droite, entre deux hauteurs. */
	protected RingLayout.Result ring(List<String> names, int from, int to) {
		return SeatRing.layout(names, SeatRing.spec(rx - 2, from, cw + 4, to - from).tokens(28, 10).aspect(1.5, 1.4));
	}

	/** Le nom de chacun, dans l'ordre des sièges (ou d'une liste de choix). */
	protected static List<String> names(List<JsonObject> seats) {
		return seats.stream().map(s -> ClientState.str(s, "name")).map(n -> n == null ? "" : n).toList();
	}

	/** Portrait d'un rôle au milieu d'une page, son nom dessous ; renvoie le haut de ce qui suit, en unités. */
	protected int plate(Hd hd, Role role, String name, int x, int y, int h) {
		int ph = hd.px(h);
		portrait(hd, role, hd.px(x) + (hd.px(cw) - ph * 4 / 5) / 2, hd.px(y), ph * 4 / 5, ph);
		HdStyle st = HdStyle.TITRE.size(12);
		hd.textCentered(st, hd.ellipsize(st, name, hd.px(cw)), hd.px(x) + hd.px(cw) / 2, hd.px(y + h + 1), Hd.WINE);
		return y + h + 18;
	}

	/** Ouvre un écran sans tourner la page. */
	protected Runnable go(Supplier<Screen> screen) {
		return () -> minecraft.gui.setScreen(screen.get());
	}

	/** Le portrait d'un rôle, sa statuette (4 de large pour 5 de haut) ; un rôle créé, sans portrait, montre son jeton. */
	protected static void portrait(Hd hd, Role role, int x, int y, int w, int h) {
		if (role == null) {
			return;
		}
		if (role.slot) {
			int d = Math.min(w, h) * 3 / 4;
			HdTokenArt.draw(hd, x + (w - d) / 2, y + (h - d) / 2, d, role.name(), Team.of(role).name(), true, false, false);
			return;
		}
		hd.image(Theme.tex("livre/" + role.name().toLowerCase(Locale.ROOT)), x, y, w, h, -1);
	}

	/** Type et camp d'un rôle, dans la couleur de son camp. */
	protected static void team(Hd hd, Role role, int cx, int y) {
		hd.textCentered(HdText.SERRE, role.type.displayName + ", " + Team.of(role).displayName, cx, y, role.evil() ? Theme.EVIL : Theme.GOOD);
	}
}
