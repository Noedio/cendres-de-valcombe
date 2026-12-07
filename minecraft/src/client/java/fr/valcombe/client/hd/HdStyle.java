package fr.valcombe.client.hd;

/**
 * Un style de texte : une face et une taille en unités d'interface (la taille réelle en pixels vaut
 * taille x échelle d'interface). Les styles courants sont nommés ici pour que tous les écrans se ressemblent.
 */
public record HdStyle(FontLadder.Face face, float size) {
	/** Bandeau de titre d'un écran. */
	public static final HdStyle TITRE = new HdStyle(FontLadder.Face.TITRE, 13);
	/** Grand titre (écran d'accueil, annonce). */
	public static final HdStyle GRAND_TITRE = new HdStyle(FontLadder.Face.TITRE, 20);
	/** Intertitre d'une section dans un panneau. */
	public static final HdStyle SECTION = new HdStyle(FontLadder.Face.TITRE, 10);
	/** Texte courant. */
	public static final HdStyle TEXTE = new HdStyle(FontLadder.Face.TEXTE, 11);
	/** Texte appuyé (libellés, noms). */
	public static final HdStyle FORT = new HdStyle(FontLadder.Face.FORT, 11);
	/** Libellé de bouton. */
	public static final HdStyle BOUTON = new HdStyle(FontLadder.Face.FORT, 11);
	/** Petites mentions : légendes, noms sous les jetons, aides. */
	public static final HdStyle PETIT = new HdStyle(FontLadder.Face.TEXTE, 9);

	/**
	 * La taille vraiment dessinée, selon la taille du texte choisie dans les Préférences : normale (telle quelle),
	 * grande (un dixième de plus, 10 unités au moins) ou très grande (un cinquième de plus, 11 au moins). Les
	 * petites mentions gagnent le plus : ce sont elles qui se lisaient mal.
	 */
	public float shown() {
		return switch (fr.valcombe.client.ClientConfig.get().tailleTexte) {
			case 1 -> Math.max(size * 1.1f, Math.min(size + 2, 10));
			case 2 -> Math.max(size * 1.2f, Math.min(size + 3, 11));
			default -> size;
		};
	}

	/** Le même style à une autre taille. */
	public HdStyle size(float newSize) {
		return new HdStyle(face, newSize);
	}
}
