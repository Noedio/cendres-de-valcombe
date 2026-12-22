package fr.valcombe.client.screen;

import com.google.gson.JsonObject;

import fr.valcombe.client.ClientState;
import fr.valcombe.client.hd.Hd;
import fr.valcombe.client.hd.HdStyle;
import fr.valcombe.client.hd.HdText;
import fr.valcombe.rules.Role;

import java.util.ArrayList;
import java.util.List;

/** Carnet : choisir le rôle que l'on prête à un joueur, parmi les rôles du script en cours. */
public class NotebookGuessScreen extends RolePages {
	private final String name;

	public NotebookGuessScreen(String name) {
		super("Rôle prêté à " + name);
		this.name = name;
		this.shown = chosen();
	}

	@Override
	protected Chapter chapter() {
		return Chapter.CARNET;
	}

	@Override
	protected Role chosen() {
		return NotebookScreen.roleOf(NotebookScreen.page(name).guess);
	}

	@Override
	protected List<Role> roles() {
		List<Role> out = new ArrayList<>();
		JsonObject script = ClientState.obj(view(), "script");
		for (String id : strings(script, "roles")) {
			Role r = NotebookScreen.roleOf(id);
			if (r != null) {
				out.add(r);
			}
		}
		out.sort((a, b) -> a.type != b.type ? a.type.compareTo(b.type) : a.displayName.compareTo(b.displayName));
		return out;
	}

	@Override
	protected int reserved() {
		return 32;
	}

	@Override
	protected void buildPages() {
		super.buildPages();
		int w = (cw - 6) / 2;
		link(rx, bottom - 13, w, "Je ne sais pas", () -> set(null));
		link(rx + w + 6, bottom - 13, w, "Retour", go(() -> new NotebookScreen(name)));
	}

	@Override
	protected void pick(Role role) {
		set(role.name());
	}

	private void set(String role) {
		NotebookScreen.page(name).guess = role;
		NotebookScreen.save();
		minecraft.gui.setScreen(new NotebookScreen(name));
	}

	@Override
	protected void drawHd(Hd hd) {
		super.drawHd(hd);
		hd.textCentered(HdStyle.PETIT, hd.ellipsize(HdStyle.PETIT, "Clique le rôle que tu prêtes à " + name + ".", hd.px(cw)),
			hd.px(rx) + hd.px(cw) / 2, hd.px(bottom - 28), Hd.INK_SOFT);
	}
}
