package fr.valcombe.rules;

import java.util.Locale;

/**
 * Fiche d'un rôle créé dans l'Atelier, telle qu'elle est enregistrée (JSON) et partagée.
 * Les noms des champs sont ceux du fichier.
 */
public final class RoleDef {
	/** Identifiant court, unique (lettres, chiffres, tirets). */
	public String id = "";
	public String nom = "";
	/** CITADIN, ETRANGER, SBIRE ou DEMON. */
	public String camp = "CITADIN";
	public String texte = "";
	/** Ancien choix du jeton : un rôle intégré (« goule »), ou un pictogramme (« e_lune ») des versions d'avant, sans effet. */
	public String embleme = "e_etoile";
	/** Réveil la première nuit : « jamais », « debut », « fin », « avant:ROLE » ou « apres:ROLE ». */
	public String premiereNuit = "jamais";
	/** Réveil les autres nuits (mêmes valeurs). */
	public String autresNuits = "jamais";
	public Ability pouvoir = new Ability();
	/** Jetons de rappel proposés au Conteur pour ce rôle (« protégé », « a choisi »…). */
	public java.util.List<String> rappels = new java.util.ArrayList<>();
	/**
	 * Le rôle intégré dont il prend la statuette, le jeton et le costume (« goule »), ou vide pour celui qui va avec le
	 * pouvoir (voir {@link #look}). {@link #NO_COSTUME} : pas de costume, le joueur garde son apparence à la révélation.
	 */
	public String costume = "";
	/** Emplacement attribué (1 à 40), stable pour garder les sauvegardes lisibles. */
	public int emplacement;

	/** « Aucun costume » : le joueur garde son apparence à la révélation. */
	public static final String NO_COSTUME = "aucun";

	/** Le rôle intégré de ce nom (« goule »), ou null : un rôle créé n'a pas de costume à lui. */
	private static Role builtin(String name) {
		for (Role r : Role.values()) {
			if (!r.slot && r.name().equalsIgnoreCase(name)) {
				return r;
			}
		}
		return null;
	}

	/**
	 * Le rôle intégré auquel il ressemble (« goule ») : sa statuette, son jeton et son costume. Sans choix, ou avec un
	 * choix que cette version ne connaît pas : le rôle dont il a l'emblème, sinon celui dont il a le pouvoir, sinon un
	 * habitant de son camp. Un rôle du mal ne ressemble jamais d'office à un rôle du bien, ni l'inverse.
	 */
	public String look() {
		Role chosen = costume == null || costume.isBlank() ? null : builtin(costume);
		if (chosen == null) {
			boolean evil = type().evil();
			chosen = builtin(embleme);
			if (chosen == null || chosen.evil() != evil) {
				chosen = pouvoir == null ? null : pouvoir.lookalike();
			}
			if (chosen == null || chosen.evil() != evil) {
				chosen = switch (type()) {
					case CITADIN -> Role.VOYAGEUR;
					case ETRANGER -> Role.EXCOMMUNIE;
					case SBIRE -> Role.FAUSSAIRE;
					case DEMON -> Role.GOULE;
				};
			}
		}
		return chosen.name().toLowerCase(Locale.ROOT);
	}

	/** Le costume porté à la révélation finale, ou null si le joueur garde son apparence. */
	public String worn() {
		return NO_COSTUME.equals(costume) ? null : look();
	}

	public RoleType type() {
		try {
			return RoleType.valueOf(camp.toUpperCase(Locale.ROOT));
		} catch (IllegalArgumentException | NullPointerException e) {
			return RoleType.CITADIN;
		}
	}

	/** Clé de tri du réveil (0 = ne se réveille pas). */
	double wakeKey(String when, boolean first) {
		return wakeKey(when, first, 0);
	}

	private double wakeKey(String when, boolean first, int depth) {
		if (when == null || when.isBlank() || when.equals("jamais")) {
			return 0;
		}
		double tie = emplacement * 0.001;
		if (when.equals("debut")) {
			return 0.5 + tie;
		}
		if (when.equals("fin")) {
			return 90 + tie;
		}
		String[] p = when.split(":", 2);
		// Le repère peut être un autre rôle créé : on suit sa propre place dans la nuit (sans tourner en rond).
		RoleDef other = p.length == 2 ? Role.customDefs().stream().filter(x -> x != this && x.id.equalsIgnoreCase(p[1]))
			.findFirst().orElse(null) : null;
		if (other != null) {
			double base = depth >= 4 ? 0 : other.wakeKey(first ? other.premiereNuit : other.autresNuits, first, depth + 1);
			if (base <= 0) {
				return 90 + tie;
			}
			return (p[0].equals("avant") ? base - 0.05 : base + 0.05) + tie;
		}
		Role anchor = p.length == 2 ? Role.parse(p[1]) : null;
		if (anchor == null || anchor.slot) {
			return 90 + tie;
		}
		double rank = first ? anchor.firstNight : anchor.otherNights;
		if (rank <= 0) {
			return 90 + tie;
		}
		return (p[0].equals("avant") ? rank - 0.5 : rank + 0.5) + tie;
	}

	/** Problème de la fiche, ou null si elle est jouable. */
	public String problem() {
		if (id == null || !id.matches("[a-z0-9-]{2,30}")) {
			return "Identifiant : 2 à 30 lettres minuscules, chiffres ou tirets.";
		}
		if (nom == null || nom.isBlank() || nom.length() > 40) {
			return "Le nom est obligatoire (40 caractères au plus).";
		}
		Role same = Role.parse(id);
		if (same != null && !same.slot) {
			return "Cet identifiant est celui d'un rôle intégré.";
		}
		if (texte == null || texte.isBlank()) {
			return "Décrivez le pouvoir en une phrase : c'est ce que lira le joueur.";
		}
		Ability a = pouvoir == null ? new Ability() : pouvoir;
		String p = a.problem(type());
		if (p != null) {
			return p;
		}
		if (rappels != null) {
			if (rappels.size() > 6) {
				return "Six jetons de rappel au plus par rôle.";
			}
			for (String t : rappels) {
				if (t == null || t.isBlank() || t.length() > 40) {
					return "Un jeton de rappel tient en 40 caractères.";
				}
			}
		}
		if (a.wakes() && "jamais".equals(premiereNuit) && "jamais".equals(autresNuits)) {
			return "Ce pouvoir se joue la nuit : choisissez quand le rôle se réveille.";
		}
		return null;
	}
}
