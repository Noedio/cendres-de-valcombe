package fr.valcombe.session;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

/** La veillée rejouée sur le cercle : qui agit, sur qui, qui est mort, et les moments clés. */
class VeilleeTest {
	private static final List<String> NAMES = List.of("Léa", "Léanne", "Hugo", "Inès");
	private static final List<String> LOG = List.of(
		"Mise en place : Léa (La Veilleuse), Léanne (La Goule), Hugo (Le Templier), Inès (Le Martyr)",
		"La nuit 1 tombe.",
		"Nuit 1, La Veilleuse : Léa → Hugo → Inès « Léanne n'est pas le Démon »",
		"Nuit 1, Les Serviteurs :",
		"Le jour 1 se lève.",
		"Hugo nomine Léa.",
		"Vote sur Léa : 1 voix (seuil 2).",
		"La nuit 2 tombe.",
		"Nuit 2, La Goule : Léanne → Hugo",
		"Hugo meurt (attaque du Démon).",
		"Le jour 2 se lève.",
		"Léa nomine Léanne.",
		"Vote sur Léanne : 3 voix (seuil 2).",
		"Léanne est exécuté (vote).",
		"Léanne meurt (exécution).",
		"Victoire du bien : le Démon est mort.");

	@Test
	void chaqueTempsDitQuiAgitEtSurQui() {
		List<Veillee.Beat> beats = Veillee.beats(LOG, NAMES);
		assertEquals(new Veillee.Beat(1, -1, List.of(), List.of()), beats.get(0), "la mise en place n'est pas un temps");
		assertEquals(new Veillee.Beat(2, 0, List.of(2, 3), List.of()), beats.get(1), "l'information citée ne vise personne");
		assertEquals(4, beats.get(2).line(), "une étape sans joueur est passée");
		assertEquals(new Veillee.Beat(5, 2, List.of(0), List.of()), beats.get(3));
		assertEquals(new Veillee.Beat(6, -1, List.of(0), List.of()), beats.get(4), "un vote vise, personne n'agit");
	}

	@Test
	void lesMortsSAccumulentAuBonMoment() {
		List<Veillee.Beat> beats = Veillee.beats(LOG, NAMES);
		for (Veillee.Beat b : beats) {
			assertEquals(b.line() < 9 ? List.of() : b.line() < 14 ? List.of(2) : List.of(2, 1), b.dead(), "ligne " + b.line());
		}
		assertEquals(LOG.size() - 1, beats.get(beats.size() - 1).line(), "la victoire clôt la veillée");
	}

	@Test
	void unNomContenuDansUnAutreNeSeConfondPas() {
		Veillee.Beat b = Veillee.beats(List.of("Léanne nomine Hugo."), NAMES).get(0);
		assertEquals(1, b.actor());
		assertEquals(List.of(2), b.targets());
	}

	@Test
	void lesMomentsClesDansLOrdre() {
		assertEquals(List.of(new Veillee.Key(6, "À une voix près"), new Veillee.Key(9, "Le premier mort"),
			new Veillee.Key(14, "Le coup de grâce")), Veillee.keys(LOG));
		assertTrue(Veillee.keys(List.of("La nuit 1 tombe.")).isEmpty());
	}
}
