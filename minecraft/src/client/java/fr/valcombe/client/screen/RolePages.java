package fr.valcombe.client.screen;

import fr.valcombe.client.hd.Hd;
import fr.valcombe.client.hd.HdStyle;
import fr.valcombe.client.hd.HdText;
import fr.valcombe.client.hd.HdToken;
import fr.valcombe.rules.Role;
import fr.valcombe.rules.RoleType;
import fr.valcombe.rules.Team;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.network.chat.Component;

/** Les rôles dans le livre : leurs jetons rangés par type à gauche, le portrait et le pouvoir de l'un d'eux à droite. */
public abstract class RolePages extends BookScreen {
	private record Head(String text, int y) {
	}

	private record Spot(Role role, HdToken token) {
	}

	private static final HdStyle HEAD = HdStyle.SECTION.size(9);
	private static final int HEAD_H = 13;
	private final List<Head> heads = new ArrayList<>();
	private final List<Spot> spots = new ArrayList<>();
	/** Le rôle dont la page de droite parle : le dernier survolé ou choisi. */
	protected Role shown;

	protected RolePages(String title) {
		super(title);
	}

	/** Les rôles proposés. */
	protected abstract List<Role> roles();

	/** Un clic sur un jeton. */
	protected abstract void pick(Role role);

	/** Le rôle marqué d'un anneau (celui que l'on a déjà choisi), ou null. */
	protected Role chosen() {
		return shown;
	}

	/** Place gardée en bas de la page de droite pour les boutons de l'écran, en unités. */
	protected int reserved() {
		return 0;
	}

	@Override
	protected void buildPages() {
		List<Role> roles = roles();
		if (shown == null) {
			shown = roles.isEmpty() ? null : roles.getFirst();
		}
		int step = 27;
		while (step > 12 && height(roles, step) > bottom - top) {
			step--;
		}
		heads.clear();
		spots.clear();
		int perRow = Math.max(1, cw / step);
		int y = top;
		for (RoleType type : RoleType.values()) {
			List<Role> of = roles.stream().filter(r -> r.type == type).toList();
			if (of.isEmpty()) {
				continue;
			}
			heads.add(new Head(type == RoleType.DEMON ? "Démon" : type.displayName + "s", y));
			y += HEAD_H;
			for (int i = 0; i < of.size(); i++) {
				Role r = of.get(i);
				HdToken t = new HdToken(lx + step / 2 + (i % perRow) * step, y + step / 2 + (i / perRow) * step, step - 3, "", r.name(),
					Team.of(r).name(), true, r == chosen(), () -> pick(r));
				t.setMessage(Component.literal(r.displayName));
				spots.add(new Spot(r, token(t)));
			}
			y += ((of.size() + perRow - 1) / perRow) * step;
		}
	}

	private int height(List<Role> roles, int step) {
		int perRow = Math.max(1, cw / step);
		int h = 0;
		for (RoleType type : RoleType.values()) {
			int n = (int) roles.stream().filter(r -> r.type == type).count();
			h += n == 0 ? 0 : HEAD_H + ((n + perRow - 1) / perRow) * step;
		}
		return h;
	}

	@Override
	protected void drawHd(Hd hd) {
		for (Spot s : spots) {
			if (s.token().isHoveredOrFocused()) {
				shown = s.role();
			}
		}
		for (Head h : heads) {
			int end = hd.text(HEAD, h.text(), hd.px(lx), hd.px(h.y()), Hd.WINE);
			int line = Math.max(1, hd.u(0.5));
			int y = hd.px(h.y()) + hd.lineHeight(HEAD) / 2;
			hd.fill(hd.px(lx) + end + hd.u(4), y, hd.px(lx + cw), y + line, 0x607A3E30);
		}
		if (shown == null) {
			HdText.paragraph(hd, HdStyle.TEXTE, "Aucun rôle dans le script pour l'instant.", hd.px(lx), hd.px(top), hd.px(cw), Hd.INK_SOFT, hd.u(14));
			return;
		}
		sheet(hd, shown);
	}

	/** La fiche d'un rôle sur la page de droite : portrait, nom, camp, pouvoir. */
	private void sheet(Hd hd, Role role) {
		int cx = hd.px(rx) + hd.px(cw) / 2;
		int end = bottom - reserved();
		int pitch = HdText.pas() + 1;
		int text = HdText.lines(hd, HdStyle.TEXTE, role.text, hd.px(cw)) * pitch;
		int size = Math.max(56, Math.min(130, end - top - 44 - text));
		portrait(hd, role, cx - hd.px(size) * 2 / 5, hd.px(top - 4), hd.px(size) * 4 / 5, hd.px(size));
		int y = top - 4 + size + 2;
		hd.textCentered(HdStyle.TITRE.size(13), role.displayName, cx, hd.px(y), Hd.INK);
		team(hd, role, cx, hd.px(y + 16));
		hd.separator(hd.px(rx + 14), hd.px(y + 32), hd.px(cw - 28));
		HdText.paragraph(hd, HdStyle.TEXTE, role.text, hd.px(rx), hd.px(y + 37), hd.px(cw), Hd.INK, hd.u(pitch), hd.px(end - (y + 37)));
	}
}
