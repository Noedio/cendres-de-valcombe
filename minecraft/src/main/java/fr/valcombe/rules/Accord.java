package fr.valcombe.rules;

/** Accords du français pour les textes affichés : « 1 joueur », « 3 joueurs » (zéro et un au singulier). */
public final class Accord {
	private Accord() {
	}

	/** Le nombre suivi de la forme qui convient : n(2, "joueur", "joueurs") donne « 2 joueurs ». */
	public static String n(long n, String one, String many) {
		return n + " " + pl(n, one, many);
	}

	/** La forme seule, au singulier pour 0 et 1. */
	public static String pl(long n, String one, String many) {
		return Math.abs(n) > 1 ? many : one;
	}
}
