package fr.valcombe.client.hd;

import fr.valcombe.client.ClientConfig;
import fr.valcombe.client.ui.Theme;
import fr.valcombe.rules.Role;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.network.chat.Component;

/**
 * Jeton d'un joueur du cercle, en haute résolution : ombre portée, disque du camp, pictogramme du rôle, linceul
 * s'il est mort, anneau doré s'il est choisi, nom sur une plaque d'encre, marqueurs. Même usage que TokenWidget
 * (centre et taille en unités d'interface) ; les images viennent des textures du jeu, à n'importe quelle définition.
 */
public class HdToken extends AbstractButton implements HdTooltipped {
	/**
	 * Le nom est écrit à l'encre sur une étiquette de papier clair, bordée de bronze ; celui d'un mort est grisé et barré.
	 */
	static final int DEAD_LABEL = 0xFF6B5D58;
	private static final int LABEL_PAPER = 0xF0F8F0DA;
	private static final int LABEL_RIM = 0xA08A6A3C;
	/** Décalage (degrés) de chaque marqueur le long du bord, depuis le haut à droite. */
	private static final int[] MARKER_STEPS = {0, 32, -32, 64, -64, 96};

	/** Taille d'un marqueur (unités) sur un jeton de cette taille. */
	static double markerSize(int tokenSize) {
		return Math.max(5.5, Math.min(10, tokenSize * 0.42));
	}

	private final String name;
	private final String roleId;
	private final String team;
	private final boolean alive;
	private final boolean selected;
	private final Runnable action;
	private final List<String> markers = new ArrayList<>();
	private String caption;
	private String tooltip;
	/** Où mettre le nom : 0 dessous, 1 dessus, 2 à gauche, 3 à droite. */
	private int labelSide;
	/** Plaque du nom posée par le cercle (RingLayout), en unités ; null : nom placé par labelSide. */
	private RingLayout.Box plate;
	/** Nom montré sur la plaque posée (raccourci, ou vide s'il est caché) et nom entier. */
	private String plateText;
	private boolean ringPlaced;
	private boolean plateCut;

	public HdToken(int cx, int cy, int size, String name, String roleId, String team, boolean alive, boolean selected,
			Runnable action) {
		super(cx - size / 2, cy - size / 2, size, size, Component.literal(name));
		this.name = name;
		this.roleId = roleId;
		this.team = team;
		this.alive = alive;
		this.selected = selected;
		this.action = action;
	}

	public HdToken marker(String m) {
		markers.add(m);
		return this;
	}

	public HdToken labelSide(int side) {
		this.labelSide = side;
		return this;
	}

	/** Côté du nom selon la place sur le cercle (angle en radians, 0 = à droite, sens horaire à l'écran). */
	public HdToken labelOutward(double angle) {
		double c = Math.cos(angle);
		double sn = Math.sin(angle);
		return labelSide(Math.abs(c) > 0.8 ? (c < 0 ? 2 : 3) : sn < 0 ? 1 : 0);
	}

	/**
	 * Le nom tel que le cercle l'a posé (RingLayout) : sur sa plaque, raccourci par « … » s'il le faut, ou caché.
	 * Survoler ou cliquer la plaque revient à survoler ou cliquer le jeton ; un nom raccourci se lit en entier dans
	 * l'infobulle.
	 */
	public HdToken seat(RingLayout.Seat seat) {
		this.ringPlaced = true;
		this.plate = seat.plate();
		this.plateText = seat.shown();
		this.plateCut = seat.cut();
		return this;
	}

	/** Plaque du nom posée par le cercle, en unités (null : aucune, ou nom placé à l'ancienne). */
	public RingLayout.Box plateBounds() {
		return plate;
	}

	/** Le jeton a-t-il été posé par un cercle (RingLayout) ? */
	public boolean onRing() {
		return ringPlaced;
	}

	/** Le nom montré sous le jeton (celui de la plaque s'il a été posé par le cercle). */
	public String shownName() {
		return ringPlaced ? plateText : name;
	}

	public HdToken caption(String c) {
		this.caption = c;
		return this;
	}

	public HdToken tooltip(String text) {
		this.tooltip = text;
		return this;
	}

	@Override
	public String hdTooltip() {
		// Un nom raccourci ou caché se lit en entier au survol.
		return tooltip != null ? tooltip : plateCut ? name : null;
	}

	@Override
	public boolean isMouseOver(double mouseX, double mouseY) {
		if (!isActive() || !visible) {
			return false;
		}
		// Le jeton est rond : sur un cercle serré, les carrés de deux voisins se croisent en biais, et un clic dans le coin
		// du carré de l'un tomberait sur le disque de l'autre. Seuls le disque et la plaque du nom comptent.
		double r = getWidth() / 2.0;
		double dx = mouseX - (getX() + r);
		double dy = mouseY - (getY() + r);
		return dx * dx + dy * dy <= r * r || plate != null && plate.contains(mouseX, mouseY);
	}

	/** Lance l'action du jeton, comme un clic. */
	public void press() {
		if (action != null) {
			action.run();
		}
	}

	@Override
	public void onPress(InputWithModifiers input) {
		press();
	}

	@Override
	protected void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		if (plate != null && !isHovered) {
			// La plaque du nom fait partie du jeton : la survoler montre l'anneau et l'infobulle.
			isHovered = plate.contains(mouseX, mouseY);
		}
		try (Hd hd = Hd.begin(g)) {
			int x = hd.px(getX());
			int y = hd.px(getY());
			int size = hd.px(getWidth());
			int cx = x + size / 2;
			int cy = y + size / 2;
			boolean hover = action != null && isHoveredOrFocused();
			// ombre portée, un peu plus large que le jeton et décalée vers le bas
			int sh = Math.round(size * 1.4f);
			hd.image(HdSprites.OMBRE_RONDE, cx - sh / 2, cy - sh / 2 + hd.u(1), sh, sh, 0xB0FFFFFF);
			String disc = team == null ? "token_neutral" : team.equals("EVIL") ? "token_evil" : "token_good";
			hd.image(Theme.tex(disc), x, y, size, size, -1);
			if (roleId != null) {
				// Le buste occupe tout le jeton : coupé en bas par le cadre, il passe devant en haut (chapeau, cornes).
				Role r = Role.parse(roleId);
				String icon = r != null ? r.icon : roleId.toLowerCase(Locale.ROOT);
				hd.image(Theme.tex("roles/" + icon), x, y, size, size, -1);
			}
			if (roleId == null && team == null && !name.isEmpty()) {
				// Un joueur dont on ne voit pas le rôle : son visage, au milieu du jeton.
				int f = size * 9 / 16;
				int rim = Math.max(1, hd.u(0.5));
				hd.fill(cx - f / 2 - rim, cy - f / 2 - rim, cx - f / 2 + f + rim, cy - f / 2 + f + rim, 0xFF4A3220);
				Faces.draw(hd, name, cx - f / 2, cy - f / 2, f, alive ? -1 : 0xFF6E6A6E);
			}
			if (!alive) {
				// Sur un visage, le linceul laisse deviner qui c'était.
				hd.image(Theme.tex("token_dead"), x, y, size, size, roleId == null && !name.isEmpty() ? 0x9CFFFFFF : -1);
			}
			if (team != null && ClientConfig.get().daltonien && getWidth() >= 16) {
				// Mode daltonien : un triangle pour le mal, un rond pour le bien, en plus de la couleur.
				int b = hd.u(9);
				int bx = x + size - b;
				hd.disc(bx + b / 2, y + b / 2, b / 2, 0xE01B1214);
				if (team.equals("EVIL")) {
					hd.triangle(bx + b / 2, y + hd.u(2), hd.u(6), hd.u(5), 0xFFFF8080);
				} else {
					hd.disc(bx + b / 2, y + b / 2, hd.u(2.5), 0xFFA0C8FF);
				}
			}
			int m = Math.max(hd.u(1), size / 10);
			if (selected) {
				hd.image(HdSprites.ANNEAU_CHOISI, x - m, y - m, size + 2 * m, size + 2 * m);
			} else if (hover) {
				hd.image(HdSprites.ANNEAU_SURVOL, x - m, y - m, size + 2 * m, size + 2 * m);
			}
			drawLabel(hd, x, y, size, cx, cy);
			// Marqueurs posés sur le bord du jeton, en haut à droite puis de part et d'autre : ils ne dépassent du disque
			// que d'une unité et demie au plus, et ne mordent donc jamais sur la plaque d'un voisin.
			double msU = markerSize(getWidth());
			int ms = hd.u(msU);
			double reach = getWidth() / 2.0 - msU * 0.35;
			for (int i = 0; i < markers.size(); i++) {
				double a = Math.toRadians(-45 + MARKER_STEPS[i % MARKER_STEPS.length]);
				int mx = cx + hd.u(reach * Math.cos(a));
				int my = cy + hd.u(reach * Math.sin(a));
				hd.image(Theme.tex("marker_" + markers.get(i)), mx - ms / 2, my - ms / 2, ms, ms, -1);
			}
		}
	}

	private void drawLabel(Hd hd, int x, int y, int size, int cx, int cy) {
		if (ringPlaced) {
			drawPlate(hd);
			return;
		}
		if (name.isEmpty()) {
			return;
		}
		HdStyle st = HdStyle.PETIT;
		String label = hd.ellipsize(st, name, hd.u(70));
		int tw = hd.width(st, label);
		int lh = hd.lineHeight(st);
		int padX = hd.u(3);
		int lx = switch (labelSide) {
			case 2 -> x - hd.u(3) - tw / 2 - padX;
			case 3 -> x + size + hd.u(3) + tw / 2 + padX;
			default -> cx;
		};
		int ly = switch (labelSide) {
			case 1 -> y - lh - hd.u(1);
			case 2, 3 -> cy - lh / 2;
			default -> y + size + hd.u(1);
		};
		drawName(hd, st, label, lx - tw / 2 - padX, ly, tw + 2 * padX, lh, false);
		if (caption != null) {
			hd.textCentered(st, caption, cx, y + size + lh + hd.u(2), Hd.BRONZE_INK);
		}
	}

	/** Une étiquette de papier et son nom, centré ; barré d'un trait pour un mort. */
	private void drawName(Hd hd, HdStyle st, String label, int x, int y, int w, int h, boolean hover) {
		int line = Math.max(1, hd.u(0.5));
		hd.fill(x, y, x + w, y + h, hover ? 0xFFFFF8E2 : LABEL_PAPER);
		hd.frame(x, y, w, h, line, hover ? Hd.WINE : LABEL_RIM);
		int tw = hd.width(st, label);
		int tx = x + (w - tw) / 2;
		hd.text(st, label, tx, y + (h - hd.lineHeight(st)) / 2, alive ? Hd.INK : DEAD_LABEL);
		if (!alive) {
			hd.fill(tx - hd.u(1), y + h / 2, tx + tw + hd.u(1), y + h / 2 + line, DEAD_LABEL);
		}
	}

	/** L'étiquette posée par le cercle : cernée de lie-de-vin quand le jeton est survolé. */
	private void drawPlate(Hd hd) {
		if (plate == null || plateText.isEmpty()) {
			return;
		}
		HdStyle st = SeatRing.LABEL;
		int x0 = hd.u(plate.x());
		int y0 = hd.u(plate.y());
		int x1 = hd.u(plate.right());
		int y1 = hd.u(plate.bottom());
		drawName(hd, st, plateText, x0, y0, x1 - x0, y1 - y0, isHovered());
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput output) {
		defaultButtonNarrationText(output);
	}
}
