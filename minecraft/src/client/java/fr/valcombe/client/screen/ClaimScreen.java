package fr.valcombe.client.screen;

import com.google.gson.JsonObject;

import fr.valcombe.client.ClientState;
import fr.valcombe.client.hd.Hd;
import fr.valcombe.client.hd.HdStyle;
import fr.valcombe.rules.Role;

import java.util.ArrayList;
import java.util.List;

/**
 * Annoncer publiquement un rôle (le sien, ou un bluff) : il s'affiche sous le nom du joueur, au-dessus de son trône, pour
 * que tout le cercle s'en souvienne. On choisit d'abord, on relit le pouvoir que l'on prétend avoir, puis on annonce.
 */
public class ClaimScreen extends RolePages {
	private Role chosen;

	public ClaimScreen() {
		super("Annoncer un rôle");
		chosen = NotebookScreen.roleOf(ClientState.str(ClientState.obj(view(), "role"), "id"));
		shown = chosen;
	}

	@Override
	protected Chapter chapter() {
		return Chapter.PARTIE;
	}

	@Override
	protected List<Role> roles() {
		List<Role> out = new ArrayList<>();
		JsonObject script = ClientState.obj(view(), "script");
		for (String id : strings(script, "roles")) {
			Role r = NotebookScreen.roleOf(id);
			if (r != null && r.active) {
				out.add(r);
			}
		}
		return out;
	}

	@Override
	protected Role chosen() {
		return chosen;
	}

	@Override
	protected int reserved() {
		return 58;
	}

	@Override
	protected void buildPages() {
		super.buildPages();
		if (chosen != null) {
			String id = chosen.name().toLowerCase();
			gesture(rx, bottom - 46, 28, "e_masque", "Je suis " + chosen.displayName, "Tout le monde le verra. Bluffer est permis.",
				() -> claim(id)).primary();
		}
		int w = (cw - 6) / 2;
		link(rx, bottom - 13, w, "Ne rien annoncer", () -> claim("aucun"));
		link(rx + w + 6, bottom - 13, w, "Retour", go(MainScreen::new));
	}

	private void claim(String id) {
		send("vc annoncer " + id);
		onClose();
	}

	@Override
	protected void pick(Role role) {
		chosen = role;
		shown = role;
		rebuildSoon();
	}

	@Override
	protected void drawHd(Hd hd) {
		super.drawHd(hd);
		if (chosen == null) {
			hd.textCentered(HdStyle.PETIT, "Clique le rôle que tu veux annoncer.", hd.px(rx) + hd.px(cw) / 2, hd.px(bottom - 30), Hd.INK_SOFT);
		}
	}
}
