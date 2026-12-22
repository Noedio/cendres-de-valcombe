package fr.valcombe.client.screen;

import fr.valcombe.client.ClientState;
import fr.valcombe.client.hd.Hd;
import fr.valcombe.client.hd.HdStyle;
import fr.valcombe.rules.Role;
import fr.valcombe.rules.RoleType;

import java.util.List;

/**
 * Choix d'un rôle pour un joueur. Pour le Somnambule, un second choix demande
 * le Citadin qu'il croira être (picked = SOMNAMBULE).
 */
public class RolePickerScreen extends RolePages {
	private final String name;
	private final Role picked;
	/** Ouvert depuis l'écran « Distribution » (on y revient), sinon depuis la fiche du joueur. */
	private final boolean fromDistribution;

	public RolePickerScreen(String name, Role picked) {
		this(name, picked, false);
	}

	public RolePickerScreen(String name, Role picked, boolean fromDistribution) {
		super(picked == null ? "Rôle de " + name : name + " croit être…");
		this.name = name;
		this.picked = picked;
		this.fromDistribution = fromDistribution;
	}

	private static boolean lobby() {
		return ClientState.phase().equals("LOBBY");
	}

	private BaseScreen back() {
		return fromDistribution ? new DistributionScreen() : new SeatScreen(name);
	}

	@Override
	protected Chapter chapter() {
		return null;
	}

	@Override
	protected Role chosen() {
		return null;
	}

	@Override
	protected List<Role> roles() {
		List<Role> roles = picked == null ? Role.all() : Role.ofType(RoleType.CITADIN);
		if (lobby()) {
			// Au salon, seuls les rôles du script peuvent être imposés.
			List<String> script = strings(ClientState.obj(view(), "script"), "roles");
			roles = roles.stream().filter(r -> picked != null || script.contains(r.name())).toList();
		}
		return roles;
	}

	@Override
	protected int reserved() {
		return 32;
	}

	@Override
	protected void buildPages() {
		super.buildPages();
		link(rx + cw / 2 - 40, bottom - 13, 80, "Retour", go(this::back));
	}

	@Override
	protected void pick(Role r) {
		if (picked == null && r == Role.SOMNAMBULE) {
			minecraft.gui.setScreen(new RolePickerScreen(name, Role.SOMNAMBULE, fromDistribution));
			return;
		}
		// Au salon : rôle imposé ; avant la première nuit : retouche de la distribution ; ensuite : changement en cours de partie.
		String verb = lobby() ? "vc imposer " : ClientState.phase().equals("READY") ? "vc attribuer " : "vc changer ";
		send(verb + name + (picked == null ? " " : " somnambule ") + r.name().toLowerCase());
		minecraft.gui.setScreen(back());
	}

	@Override
	protected void drawHd(Hd hd) {
		super.drawHd(hd);
		String what = picked != null ? "Le Somnambule croit être un Citadin absent." : "Clique le rôle de " + name + ".";
		hd.textCentered(HdStyle.PETIT, hd.ellipsize(HdStyle.PETIT, what, hd.px(cw)), hd.px(rx) + hd.px(cw) / 2, hd.px(bottom - 28), Hd.INK_SOFT);
	}
}
