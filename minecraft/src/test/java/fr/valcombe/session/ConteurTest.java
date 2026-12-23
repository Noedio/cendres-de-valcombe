package fr.valcombe.session;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import fr.valcombe.rules.Game;
import fr.valcombe.rules.GameException;
import fr.valcombe.rules.Rng;
import fr.valcombe.rules.Role;
import fr.valcombe.rules.RoleDef;
import fr.valcombe.rules.RoleType;
import fr.valcombe.rules.Step;
import fr.valcombe.rules.Team;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import org.junit.jupiter.api.Test;

/** Les outils du Conteur pour reprendre la main : pause, vote annulé, grâce, relais, pupitre. */
class ConteurTest {

	/** Faux serveur où l'on peut déconnecter des joueurs. */
	static class Host extends SessionTest.FakeHost {
		final Set<String> offline = new HashSet<>();
		final List<String> rejoined = new ArrayList<>();
		final List<String> woken = new ArrayList<>();

		@Override
		public boolean online(String player) {
			return !offline.contains(player);
		}

		@Override
		public void rejoin(String player, boolean night, Settings settings) {
			rejoined.add(player);
		}

		@Override
		public void wake(String player, boolean awake, Settings settings) {
			woken.add(player + (awake ? "+" : "-"));
		}
	}

	private static Session game(Host h, int players, Session.Mode mode, long seed) {
		return game(h, players, mode, seed, false);
	}

	/** council : Conseil de la table (accusations puis votes) ; false : accusation, défense puis vote, une à la fois. */
	private static Session game(Host h, int players, Session.Mode mode, long seed, boolean council) {
		Session s = new Session(h, Rng.of(new Random(seed)));
		s.settings.nominationsFirst = council;
		for (int i = 1; i <= players; i++) {
			s.join("J" + i);
		}
		if (mode == Session.Mode.HUMAIN) {
			s.toggleStoryteller("Conteur");
		}
		s.start("Conteur", mode);
		return s;
	}

	/** Mène la partie jusqu'au premier jour, nominations ouvertes. */
	private static Session firstDay(Host h, Session.Mode mode, long seed) {
		Session s = game(h, 7, mode, seed);
		s.startNight();
		SessionTest.pump(s, h, new Random(seed));
		assertEquals(Game.Phase.DAY, s.game().phase());
		if (!s.nominationsOpen()) {
			s.setNominations(true);
		}
		return s;
	}

	@Test
	void conseilToutesLesAccusationsPuisLesVotesDansLOrdre() {
		Host h = new Host();
		Session s = game(h, 7, Session.Mode.HUMAIN, 3, true);
		s.startNight();
		SessionTest.pump(s, h, new Random(3));
		assertEquals(Game.Phase.DAY, s.game().phase());
		s.setNominations(true);
		s.nominate("J1", "J2");
		assertFalse(s.voteOpen(), "pas de vote tant que le Conseil accuse");
		s.nominate("J3", "J4");
		s.nominate("J5", "J6");
		assertEquals(3, s.game().pendingNominations().size());
		assertThrows(GameException.class, () -> s.vote("J3", true), "aucun vote ouvert pendant les accusations");
		assertTrue(s.game().nominationsToday().stream().allMatch(n -> n[2] < 0));
		s.setNominations(false); // clore les accusations lance les votes
		assertTrue(s.councilVoting());
		assertThrows(GameException.class, () -> s.nominate("J7", "J1"), "plus d'accusation pendant les votes");
		List<String> order = new ArrayList<>();
		for (int guard = 0; guard < 5000 && !h.tasks.isEmpty() && s.councilVoting(); guard++) {
			h.prompts.clear();
			if (s.voteOpen() && (order.isEmpty() || !order.get(order.size() - 1).equals(accused(s)))) {
				order.add(accused(s));
				if (accused(s).equals("J4")) {
					for (int i = 1; i <= 7; i++) {
						s.vote("J" + i, true); // tout le village contre J4
					}
				}
			}
			h.tasks.poll().run();
		}
		assertEquals(List.of("J2", "J4", "J6"), order, "un vote par accusé, dans l'ordre des accusations");
		assertFalse(s.councilVoting());
		assertTrue(s.game().nominationsToday().stream().allMatch(n -> n[2] >= 0), "chaque accusation a été votée");
		assertEquals("J4", s.game().player(s.game().onTheBlock()).name);
		assertTrue(h.announces.stream().anyMatch(a -> a.startsWith("Fin des votes : J4 sera exécuté")));
	}

	@Test
	void conseilLeVoteAnnulePasseAuSuivant() {
		Host h = new Host();
		Session s = game(h, 7, Session.Mode.HUMAIN, 4, true);
		s.startNight();
		SessionTest.pump(s, h, new Random(4));
		s.setNominations(true);
		s.nominate("J1", "J2");
		s.nominate("J3", "J4");
		s.startVoteNow(); // « Passer aux votes »
		for (int guard = 0; guard < 100 && !s.voteOpen(); guard++) {
			h.tasks.poll().run();
		}
		assertEquals("J2", accused(s));
		s.cancelVote();
		for (int guard = 0; guard < 100 && !s.voteOpen(); guard++) {
			h.tasks.poll().run();
		}
		assertEquals("J4", accused(s), "l'accusation suivante est mise aux voix");
		assertThrows(GameException.class, s::endDay, "un vote est en cours");
	}

	private static String accused(Session s) {
		return s.voteNom == null ? null : s.game().player(s.voteNom.nominee()).name;
	}

	private static void runTasks(Host h, int max) {
		for (int i = 0; i < max && !h.tasks.isEmpty(); i++) {
			h.tasks.poll().run();
		}
	}

	@Test
	void voteAnnuleRendLeursDroitsAuxDeux() {
		Host h = new Host();
		Session s = firstDay(h, Session.Mode.HUMAIN, 3);
		assertThrows(GameException.class, s::cancelVote, "pas de vote à annuler");
		s.nominate("J1", "J2");
		assertTrue(s.voteOpen());
		s.cancelVote();
		assertFalse(s.voteOpen(), "le vote est clos");
		assertTrue(s.game().nominationsToday().isEmpty(), "l'accusation est retirée du tableau du jour");
		s.nominate("J1", "J2"); // les deux peuvent de nouveau accuser et être accusés
		assertTrue(s.voteOpen());
	}

	@Test
	void laPauseSuspendLeVotePuisIlReprend() {
		Host h = new Host();
		Session s = firstDay(h, Session.Mode.HUMAIN, 4);
		s.nominate("J1", "J2");
		s.startVoteNow();
		s.togglePause();
		assertTrue(s.paused());
		assertEquals(true, s.view("J3", false).get("paused"));
		runTasks(h, 200);
		assertTrue(s.voteOpen(), "en pause, l'aiguille n'avance pas");
		assertThrows(GameException.class, () -> s.nominate("J3", "J4"), "pas d'accusation pendant la pause");
		s.togglePause();
		h.prompts.clear();
		while (!h.tasks.isEmpty() && s.voteOpen()) {
			h.tasks.poll().run();
		}
		assertFalse(s.voteOpen(), "le vote se termine après la reprise");
	}

	@Test
	void graceEtVictoireDeclaree() {
		Host h = new Host();
		Session s = firstDay(h, Session.Mode.HUMAIN, 5);
		assertThrows(GameException.class, s::pardon, "personne sur le billot");
		s.nominate("J1", "J2");
		for (int i = 1; i <= 7; i++) {
			s.vote("J" + i, true);
		}
		s.startVoteNow();
		h.prompts.clear();
		while (!h.tasks.isEmpty() && s.voteOpen()) {
			h.tasks.poll().run();
		}
		assertEquals("J2", s.game().player(s.game().onTheBlock()).name);
		s.pardon();
		assertEquals(-1, s.game().onTheBlock(), "plus personne sur le billot");
		s.endDay();
		assertTrue(s.game().player(s.game().seatOf("J2")).alive(), "le gracié n'est pas exécuté");
		s.declareWinner("mal");
		assertNull(s.game(), "la partie est terminée");
		assertEquals(Team.EVIL, s.lastGame().winner());
	}

	@Test
	void costumesALaRevelationSeulement() {
		Host h = new Host();
		Session s = firstDay(h, Session.Mode.HUMAIN, 5);
		assertFalse(s.view("J1", false).containsKey("costumes"), "aucun rôle trahi pendant la partie");
		h.tasks.clear();
		s.declareWinner("bien");
		Map<?, ?> worn = (Map<?, ?>) s.view("J1", false).get("costumes");
		for (Game.Seat p : s.lastGame().players()) {
			assertEquals(p.role().name().toLowerCase(java.util.Locale.ROOT), worn.get(p.name), "chacun porte son vrai rôle");
		}
		while (!h.tasks.isEmpty()) {
			h.tasks.poll().run();
		}
		assertFalse(s.view("J1", false).containsKey("costumes"), "chacun retrouve son apparence à la remise en état");
	}

	@Test
	void costumeDesRolesCrees() {
		try {
			// Sans choix : l'emblème d'un rôle du même camp, sinon le pouvoir, sinon un habitant du camp.
			RoleDef d = CustomRolesTest.def("garde", RoleType.CITADIN, "protection", "jamais", "avant:goule");
			assertEquals("chapelain", d.worn());
			d.embleme = "veilleuse";
			assertEquals("veilleuse", d.worn());
			d.embleme = "goule";
			assertEquals("chapelain", d.worn(), "un rôle du bien n'est pas habillé en Démon par son emblème");
			d.camp = "SBIRE";
			d.embleme = "e_lune";
			assertEquals("faussaire", d.worn(), "ni un Sbire en Chapelain par son pouvoir");
			// Un choix l'emporte ; un choix inconnu (paquet d'une autre version) retombe sur l'automatique.
			d.costume = "astrologue";
			assertEquals("astrologue", d.worn());
			d.costume = "dragon";
			assertEquals("faussaire", d.worn());
			d.costume = RoleDef.NO_COSTUME;
			assertNull(d.worn());
			// Chaque pouvoir de la bibliothèque, dans chaque camp, donne un costume du bon côté.
			for (RoleType camp : RoleType.values()) {
				for (String type : fr.valcombe.rules.Ability.MODELS.keySet()) {
					Role worn = Role.parse(CustomRolesTest.def("essai", camp, type, "fin", "fin").worn());
					assertEquals(camp.evil(), worn.evil(), camp + " " + type);
				}
			}
			// Dans une partie : le rôle créé porte son costume à la révélation, ou garde son apparence.
			RoleDef dressed = CustomRolesTest.def("ogre", RoleType.DEMON, "mise_a_mort", "jamais", "apres:goule");
			dressed.emplacement = 1;
			Role.defineCustom(List.of(dressed));
			Role ogre = Role.parse("ogre");
			assertEquals("goule", ogre.costume());
			dressed.costume = RoleDef.NO_COSTUME;
			Role.defineCustom(List.of(dressed));
			assertNull(Role.parse("ogre").costume());
			assertEquals("sonneur", Role.SONNEUR.costume());
		} finally {
			Role.defineCustom(List.of());
		}
	}

	@Test
	void etapePrecedenteEtOrdreDeNuit() {
		Game g = new Game(List.of("A", "B", "C", "D", "E", "F", "G"), Rng.of(new Random(7)));
		g.setupRandom();
		g.startNight();
		assertThrows(GameException.class, g::previousStep, "aucune étape jouée");
		Step first = g.nextStep();
		g.resolve(first, List.of());
		Step second = g.nextStep();
		assertNotNull(second);
		List<Game.NightEntry> order = g.nightOrder();
		assertEquals(-1, order.get(0).state(), "la première étape est jouée");
		assertEquals(1, order.stream().filter(e -> e.state() == 0).count(), "une seule étape en cours");
		g.previousStep();
		Step again = g.nextStep();
		assertEquals(first.kind, again.kind);
		assertEquals(first.title(), again.title(), "on rejoue l'étape précédente");
	}

	@Test
	void joueurAbsentRelayePuisDeRetour() {
		Host h = new Host();
		Session s = firstDay(h, Session.Mode.HUMAIN, 6);
		assertThrows(GameException.class, () -> s.standIn("J3"), "un joueur connecté ne se relaie pas");
		h.offline.add("J3");
		s.onDisconnect("J3");
		assertTrue(SessionTest.has(h.prompts.getOrDefault("Conteur", List.of()), "/vc relayer J3"), "le Conteur est prévenu");
		s.standIn("J3");
		assertTrue(s.isStandIn("J3"));
		// Le relais vote à la place de l'absent, sans bloquer le vote.
		s.nominate("J1", "J2");
		s.startVoteNow();
		h.prompts.clear();
		while (!h.tasks.isEmpty() && s.voteOpen()) {
			h.tasks.poll().run();
		}
		assertFalse(s.voteOpen());
		// Retour du joueur : il reprend sa place.
		h.offline.remove("J3");
		s.onJoin("J3");
		assertFalse(s.isStandIn("J3"));
		assertTrue(h.rejoined.contains("J3"), "le serveur le remet à sa place");
	}

	@Test
	void absentDeNuitLaPartieAutomatiqueAttendPuisJoueALaPlace() {
		Host h = null;
		Session s = null;
		// On cherche une partie où quelqu'un doit choisir dès la première nuit, et on avance jusqu'à lui.
		for (long seed = 11; seed < 60 && (s == null || s.pendingChooser == null); seed++) {
			h = new Host();
			s = game(h, 7, Session.Mode.AUTO, seed);
			s.startNight();
			for (int i = 0; i < 400 && s.pendingChooser == null && s.game().phase() == Game.Phase.NIGHT; i++) {
				if (!h.tasks.isEmpty()) {
					h.tasks.poll().run();
				} else if (!h.prompts.isEmpty()) {
					String who = h.prompts.keySet().iterator().next();
					h.prompts.remove(who);
					s.sleep(who);
				} else {
					break;
				}
			}
		}
		String chooser = s.pendingChooser;
		assertNotNull(chooser, "quelqu'un doit choisir la première nuit");
		Step step = s.pendingStep;
		h.offline.add(chooser);
		s.onDisconnect(chooser);
		assertEquals(chooser, s.pendingChooser, "on lui laisse le temps de revenir");
		runTasks(h, 5);
		assertTrue(s.pendingStep != step || s.pendingChooser == null, "passé le délai, son choix est joué à sa place");
	}

	@Test
	void pupitreQuestionInformationRappelsEtParole() {
		Host h = new Host();
		Session s = firstDay(h, Session.Mode.HUMAIN, 8);
		// Question à un joueur, hors du déroulé.
		h.prompts.clear();
		s.ask("J4", 1);
		assertTrue(SessionTest.has(h.prompts.get("J4"), "/vc valider"));
		assertThrows(GameException.class, () -> s.ask("J4", 1), "il a déjà une question");
		s.choose("J4", "J5");
		s.validate("J4");
		assertEquals(List.of("J5"), s.desk.answers.get("J4"));
		assertNull(s.currentPrompt("J4"));
		// Information libre.
		assertEquals("Montré à J2.", s.show("J2", "Oui"));
		assertTrue(s.game().log().stream().anyMatch(l -> l.contains("montre à J2")));
		// Rappels : poser, retirer un seul.
		s.reminder("J2", "protégé");
		s.reminder("J2", "a menti");
		s.reminder("J2", "retirer protégé");
		assertEquals(List.of("a menti"), s.reminders.get("J2"));
		assertThrows(GameException.class, () -> s.reminder("J2", "retirer absent"));
		// Le Conteur a sous la main les jetons des rôles en jeu, le journal et la note de partie.
		s.note("partie", "J1 joue vite");
		Map<String, Object> view = s.view("Conteur", true);
		assertFalse(((List<?>) view.get("tokens")).isEmpty());
		assertFalse(((List<?>) view.get("journal")).isEmpty());
		assertEquals("J1 joue vite", view.get("gameNote"));
		assertNull(s.view("J1", false).get("journal"), "le journal reste au Conteur");
		// Temps de parole : demande, tour de table, arrêt.
		s.speechRequest("J6");
		assertEquals(List.of("J6"), s.desk.queue);
		s.speechNext();
		assertEquals("J6", s.desk.speaker);
		s.speechRound(30);
		assertNotNull(s.desk.speaker);
		assertEquals(30, s.desk.speechSeconds);
		s.speechStop();
		assertNull(s.desk.speaker);
		assertNull(s.view("J1", false).get("speech"));
		// Voix portée à tous, de jour seulement.
		s.toggleBroadcast();
		assertTrue(s.voiceTargets("Conteur").contains("J1"));
		s.endDay();
		s.startNight();
		assertFalse(s.desk.broadcast, "la nuit, la voix du Conteur ne porte plus à tous");
		// Réveil à la main : le joueur parle au Conteur seul à seul.
		s.wake("J2", true);
		assertTrue(h.woken.contains("J2+"));
		assertTrue(s.voiceTargets("Conteur").contains("J2"));
		s.wake("J2", false);
		assertTrue(h.woken.contains("J2-"));
	}

	@Test
	void salonMelangeExclusionEtEtat() {
		Host h = new Host();
		Session s = new Session(h, Rng.of(new Random(2)));
		for (int i = 1; i <= 4; i++) {
			s.join("J" + i);
		}
		assertEquals("non", s.lobbyStatus()[0], "quatre joueurs ne suffisent pas");
		s.addBots(3);
		assertEquals("oui", s.lobbyStatus()[0]);
		s.shuffleLobby();
		assertEquals(7, s.lobby().size());
		assertTrue(s.lobby().containsAll(List.of("J1", "J2", "J3", "J4")));
		s.kick("J2");
		assertFalse(s.lobby().contains("J2"));
		assertThrows(GameException.class, () -> s.kick("Inconnu"));
	}

	@Test
	void repriseGardeFiguresReglagesEtAnnonces() {
		Host h = new Host();
		Session s = new Session(h, Rng.of(new Random(9)));
		for (int i = 1; i <= 7; i++) {
			s.join("J" + i);
		}
		s.setFigure("sablier", true);
		s.setting("coiffe", "crane");
		s.setting("effets", "reduits");
		s.start("J1", Session.Mode.AUTO);
		s.startNight();
		SessionTest.pump(s, h, new Random(9));
		s.claim("J1", "COMMERE");
		s.stKill("J7"); // une action du Conteur est enregistrée tout de suite
		Host h2 = new Host();
		Session s2 = new Session(h2, Rng.of(new Random(9)));
		s2.restore(h.saved);
		assertTrue(s2.figures().contains("sablier"));
		assertEquals("crane", s2.settings().deadHat);
		assertFalse(s2.settings().fullEffects);
		assertNotNull(s2.claimOf("J1"));
		assertFalse(s2.game().player(s2.game().seatOf("J7")).alive(), "la mort décidée par le Conteur est gardée");
	}
}
