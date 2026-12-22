package fr.valcombe.client.screen;

import com.google.gson.JsonObject;

import fr.valcombe.client.ClientState;
import fr.valcombe.client.hd.BookButton;
import fr.valcombe.client.hd.Hd;
import fr.valcombe.client.hd.HdFonts;
import fr.valcombe.client.hd.HdStyle;
import fr.valcombe.client.hd.HdText;
import fr.valcombe.client.hd.HdToken;
import fr.valcombe.rules.Role;
import fr.valcombe.rules.Team;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.network.chat.Component;

/**
 * Prêter un rôle à des joueurs : le Jongleur (cinq hypothèses, la deuxième nuit) et le Bavard (une hypothèse, après le
 * Conseil). Les joueurs sont à gauche ; on en ouvre un, et la page de droite montre les rôles à lui prêter.
 */
public class GuessScreen extends BookScreen {
	/** Hypothèses en cours : joueur → rôle (gardées tant que l'invite est la même). */
	private static final Map<String, String> picks = new LinkedHashMap<>();
	private static String pickingFor;
	private static String forTitle;
	private Role hovered;

	public GuessScreen() {
		super("Prêter un rôle");
		JsonObject p = prompt();
		String title = p == null ? null : ClientState.str(p, "title") + "|" + ClientState.num(p, "count", 1);
		if (title == null || !title.equals(forTitle)) {
			picks.clear();
			pickingFor = null;
			forTitle = title;
		}
	}

	private static JsonObject prompt() {
		return ClientState.obj(view(), "prompt");
	}

	@Override
	protected Chapter chapter() {
		return null;
	}

	private static List<Role> roles(JsonObject p) {
		List<Role> out = new ArrayList<>();
		for (String id : strings(p, "roles")) {
			Role r = NotebookScreen.roleOf(id);
			if (r != null) {
				out.add(r);
			}
		}
		out.sort((a, b) -> a.type != b.type ? a.type.compareTo(b.type) : a.displayName.compareTo(b.displayName));
		return out;
	}

	@Override
	protected void buildPages() {
		JsonObject p = prompt();
		if (p == null || !"guess".equals(ClientState.str(p, "type"))) {
			link(lx + cw / 2 - 40, bottom - 13, 80, "Fermer", this::onClose);
			return;
		}
		int count = ClientState.num(p, "count", 1);
		List<String> players = strings(p, "players");
		// Les joueurs, sous le titre de l'invite : une colonne, ou deux si la table est grande.
		int from = top + HEADING;
		int cols = players.size() * 14 > bottom - from ? 2 : 1;
		int rows = Math.max(1, (players.size() + cols - 1) / cols);
		int row = Math.min(22, (bottom + 2 - from) / rows);
		int w = (cw - (cols - 1) * 6) / cols;
		int scale = Hd.guiScale();
		for (int i = 0; i < players.size(); i++) {
			String name = players.get(i);
			Role r = NotebookScreen.roleOf(picks.get(name));
			String label = name + " : " + (r == null ? "?" : r.displayName);
			BookButton b = addRenderableWidget(BookButton.gesture(lx + i / rows * (w + 6), from + i % rows * row, w, row,
				r == null ? "e_masque" : r.icon, label, null, () -> {
					pickingFor = name.equals(pickingFor) ? null : name;
					rebuildSoon();
				}));
			b.key("hypothese." + name);
			b.tooltip(HdFonts.width(HdStyle.BOUTON, scale, label) > (w - row - 10) * scale ? label : null);
			b.chosen(name.equals(pickingFor));
			if (r == null && picks.size() >= count && count > 1) {
				b.disabled(); // déjà assez d'hypothèses : en retirer une d'abord
			}
		}
		if (pickingFor != null) {
			buildRoles(roles(p), count);
			return;
		}
		BookButton ok = gesture(rx, bottom - 26, 28, "e_plume", "Valider (" + picks.size() + "/" + count + ")",
			picks.size() == count ? "Tes hypothèses partent au Conteur." : "Clique un joueur, puis son rôle.", () -> {
				StringBuilder cmd = new StringBuilder("vc deviner");
				picks.forEach((k, v) -> cmd.append(' ').append(k).append('=').append(v));
				send(cmd.toString());
			});
		if (picks.size() == count) {
			ok.primary();
		} else {
			ok.disabled();
		}
	}

	/** Les rôles à prêter au joueur ouvert, en jetons, sur la page de droite. */
	private void buildRoles(List<Role> roles, int count) {
		int from = top + HEADING;
		int room = bottom - 36 - from;
		int step = 30;
		while (step > 14 && (roles.size() + cw / step - 1) / (cw / step) * step > room) {
			step--;
		}
		int per = cw / step;
		int pad = (cw - per * step) / 2;
		String mine = picks.get(pickingFor);
		for (int i = 0; i < roles.size(); i++) {
			Role r = roles.get(i);
			HdToken t = new HdToken(rx + pad + step / 2 + i % per * step, from + step / 2 + i / per * step, step - 3, "", r.name(),
				Team.of(r).name(), true, r.name().equals(mine), () -> {
					if (count == 1) {
						picks.clear();
					}
					picks.put(pickingFor, r.name());
					pickingFor = null;
					rebuildSoon();
				});
			t.setMessage(Component.literal(r.displayName));
			token(t);
		}
		int w = (cw - 6) / 2;
		link(rx, bottom - 13, w, "Aucun rôle", () -> {
			picks.remove(pickingFor);
			pickingFor = null;
			rebuildSoon();
		});
		link(rx + w + 6, bottom - 13, w, "Retour", () -> {
			pickingFor = null;
			rebuildSoon();
		});
	}

	@Override
	protected void drawHd(Hd hd) {
		JsonObject p = prompt();
		if (p == null) {
			return;
		}
		heading(hd, ClientState.str(p, "title"), lx);
		int cx = hd.px(rx) + hd.px(cw) / 2;
		if (pickingFor != null) {
			heading(hd, pickingFor + " serait…", rx);
			hovered = null;
			for (var child : children()) {
				if (child instanceof HdToken t && t.isHoveredOrFocused()) {
					hovered = roles(p).stream().filter(r -> r.displayName.equals(t.getMessage().getString())).findFirst().orElse(null);
				}
			}
			String what = hovered == null ? "Clique le rôle que tu lui prêtes." : hovered.displayName;
			hd.textCentered(hovered == null ? HdText.SERRE : HdStyle.FORT.size(12), what, cx, hd.px(bottom - 32), hovered == null ? Hd.INK_SOFT : Hd.WINE);
			return;
		}
		Role me = NotebookScreen.roleOf(ClientState.str(ClientState.obj(view(), "role"), "id"));
		int text = HdText.lines(hd, HdStyle.TEXTE, ClientState.str(p, "text"), hd.px(cw)) * (HdText.pas() + 2);
		int y = top + 4;
		if (me != null) {
			y = plate(hd, me, me.displayName, rx, top - 4, Math.max(44, Math.min(124, bottom - 30 - top - 26 - text))) + 6;
		}
		HdText.paragraph(hd, HdStyle.TEXTE, ClientState.str(p, "text"), hd.px(rx), hd.px(y), hd.px(cw), Hd.INK, hd.u(HdText.pas() + 2),
			hd.px(bottom - 30 - y));
	}
}
