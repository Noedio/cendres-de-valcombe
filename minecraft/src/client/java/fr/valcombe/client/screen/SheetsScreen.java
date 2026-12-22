package fr.valcombe.client.screen;

import fr.valcombe.rules.Role;
import fr.valcombe.rules.RoleType;

import java.util.ArrayList;
import java.util.List;

/** Les fiches de tous les rôles : survoler un jeton ouvre sa page. */
public class SheetsScreen extends RolePages {
	public SheetsScreen() {
		super("Les rôles de Valcombe");
	}

	@Override
	protected Chapter chapter() {
		return Chapter.ROLES;
	}

	@Override
	protected List<Role> roles() {
		List<Role> out = new ArrayList<>();
		for (RoleType type : RoleType.values()) {
			out.addAll(Role.ofType(type));
		}
		return out;
	}

	@Override
	protected Role chosen() {
		return null;
	}

	@Override
	protected void pick(Role role) {
		shown = role;
	}
}
