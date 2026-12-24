package fr.valcombe.session;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import fr.valcombe.rules.Game;
import fr.valcombe.rules.GameException;
import fr.valcombe.rules.Rng;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.PriorityQueue;
import java.util.Random;
import java.util.function.BooleanSupplier;

import org.junit.jupiter.api.Test;

/** Le rythme d'une partie sans Conteur humain, à l'horloge du jeu : rien ne la bloque, et les joueurs peuvent l'abréger. */
class RythmeTest {
	/** Un hôte à l'heure : chaque tâche s'exécute à son tick. */
	private static final class Clock implements Host {
		private record Task(long at, long order, Runnable run) {
		}

		private final PriorityQueue<Task> tasks = new PriorityQueue<>(Comparator.comparingLong(Task::at).thenComparingLong(Task::order));
		private final List<String> said = new ArrayList<>();
		private final List<String> told = new ArrayList<>();
		private long now;
		private long order;
		private String saved = "";

		@Override
		public void announce(String text) {
			said.add(text);
		}

		@Override
		public void tell(String player, Msg msg) {
			StringBuilder line = new StringBuilder(player + " <- ");
			msg.parts.forEach(p -> line.append(p.text()));
			told.add(line.toString());
		}

		@Override
		public void persist(String json) {
			saved = json;
		}

		@Override
		public boolean online(String player) {
			return true;
		}

		@Override
		public void schedule(int ticks, Runnable r) {
			tasks.add(new Task(now + Math.max(1, ticks), order++, r));
		}

		@Override
		public void seatPlayers(List<String> players, String anchor) {
		}

		@Override
		public void nightEffects(List<String> players, boolean night, Settings settings) {
		}

		@Override
		public void endGame(List<String> players) {
		}

		/** Laisse passer le temps jusqu'à ce que ce soit vrai, ces secondes au plus. */
		boolean until(int seconds, BooleanSupplier done) {
			long end = now + 20L * seconds;
			while (!done.getAsBoolean()) {
				if (tasks.isEmpty() || tasks.peek().at() > end) {
					now = end;
					return done.getAsBoolean();
				}
				Task t = tasks.poll();
				now = t.at();
				t.run().run();
			}
			return true;
		}
	}

	/** Moi (Templier) et sept joueurs fictifs ; Bot1 a ce rôle, Bot2 est le Démon. */
	private static Session table(Clock h, String role, long seed) {
		Session s = new Session(h, Rng.of(new Random(seed)));
		s.join("Moi");
		s.addBots(7);
		s.presetRole("Moi", "templier", null);
		s.presetRole("Bot1", role, null);
		s.presetRole("Bot2", "goule", null);
		s.start("Moi", Session.Mode.AUTO);
		return s;
	}

	private static Session firstDay(Clock h, String role, long seed) {
		Session s = table(h, role, seed);
		assertTrue(h.until(600, () -> s.game().phase() == Game.Phase.DAY), "le premier jour se lève");
		return s;
	}

	private static void openCouncil(Clock h, Session s) {
		s.ready("Moi");
		assertTrue(h.until(5, s::nominationsOpen), "le Conseil s'ouvre dès que tous ont fini de discuter");
	}

	@Test
	void laPelerineNArretePasLaPartie() {
		Clock h = new Clock();
		Session s = firstDay(h, "pelerine", 1);
		openCouncil(h, s);
		s.nominate("Moi", "Bot1");
		assertFalse(s.game().player(s.game().seatOf("Moi")).alive(), "l'accusateur de la Pèlerine est exécuté");
		assertTrue(h.until(60, () -> s.game() == null || s.game().phase() == Game.Phase.NIGHT), "la nuit tombe d'elle-même");
	}

	@Test
	void unePauseAvantLaNuitNArretePasLaPartie() {
		Clock h = new Clock();
		Session s = table(h, "commere", 2);
		s.togglePause();
		h.until(120, () -> false);
		assertEquals(Game.Phase.READY, s.game().phase(), "la nuit attend la fin de la pause");
		s.togglePause();
		assertTrue(h.until(10, () -> s.game().phase() == Game.Phase.NIGHT), "puis elle tombe");
	}

	@Test
	void unePauseAuCrepusculeNArretePasLaPartie() {
		Clock h = new Clock();
		Session s = firstDay(h, "commere", 3);
		openCouncil(h, s);
		s.ready("Moi"); // personne n'accuse : la journée va se clore
		assertTrue(h.until(5, () -> h.said.stream().anyMatch(t -> t.startsWith("Le soleil se couchera"))));
		s.togglePause();
		h.until(120, () -> false);
		assertFalse(s.game().dayOver(), "le jour attend la fin de la pause");
		s.togglePause();
		assertTrue(h.until(5, () -> s.game().dayOver()), "le jour se clôt");
		s.togglePause();
		h.until(120, () -> false);
		assertEquals(Game.Phase.DAY, s.game().phase());
		s.togglePause();
		assertTrue(h.until(10, () -> s.game().phase() == Game.Phase.NIGHT), "puis la nuit tombe");
	}

	@Test
	void onDiscuteAvantDAccuser() {
		Clock h = new Clock();
		Session s = firstDay(h, "commere", 4);
		assertFalse(s.nominationsOpen());
		assertEquals(Session.AUTO_DISCUSSION * 60, s.discussionLeft);
		assertThrows(GameException.class, () -> s.nominate("Moi", "Bot3"));
		assertTrue(h.until(Session.AUTO_DISCUSSION * 60 + 2, s::nominationsOpen), "le Conseil s'ouvre au bout du temps");
		assertTrue(h.until(60, () -> !s.game().pendingNominations().isEmpty()), "les joueurs fictifs accusent encore");
	}

	@Test
	void jAiFiniAbregeLeConseilEtLAccuseSeDefend() {
		Clock h = new Clock();
		Session s = firstDay(h, "commere", 5);
		openCouncil(h, s);
		s.nominate("Moi", "Bot3");
		s.ready("Moi");
		assertTrue(s.isReady("Moi"));
		s.ready("Moi");
		assertFalse(s.isReady("Moi"), "on peut se raviser");
		s.ready("Moi");
		assertTrue(h.until(10, s::voteOpen), "place aux votes sans attendre les trois minutes");
		assertTrue(s.defense, "l'accusé se défend d'abord");
		assertFalse(s.canReady("Moi"), "seul l'accusé abrège sa défense");
		assertTrue(h.until(s.settings().defenseSeconds + 1, () -> !s.defense), "puis l'aiguille part");
		assertNotNull(s.voteNom);
	}

	@Test
	void lAccuseAbregeSaDefense() {
		Clock h = new Clock();
		Session s = firstDay(h, "commere", 6);
		openCouncil(h, s);
		s.nominate("Moi", "Moi");
		s.ready("Moi");
		assertTrue(h.until(10, s::voteOpen));
		assertTrue(s.defense);
		s.ready("Moi");
		assertFalse(s.defense, "sa défense est finie : place au vote");
	}

	@Test
	void sansDefenseLeVotePartTout() {
		Clock h = new Clock();
		Session s = firstDay(h, "commere", 7);
		s.setting("temps_defense", "0");
		openCouncil(h, s);
		s.nominate("Moi", "Bot3");
		s.ready("Moi");
		assertTrue(h.until(10, s::voteOpen));
		assertFalse(s.defense);
	}

	@Test
	void lEcuyerNeVotePasSansSonMaitre() {
		Clock h = new Clock();
		Session s = new Session(h, Rng.of(new Random(8)));
		s.join("Moi");
		s.join("Maitre");
		s.addBots(6);
		s.presetRole("Moi", "ecuyer", null);
		s.presetRole("Maitre", "templier", null);
		s.start("Moi", Session.Mode.AUTO);
		assertTrue(h.until(600, () -> s.currentPrompt("Moi") instanceof Prompt.Choose));
		s.choose("Moi", "Maitre");
		s.validate("Moi");
		assertTrue(h.until(600, () -> s.game().phase() == Game.Phase.DAY));
		s.setNominations(true);
		s.nominate("Moi", "Bot3");
		s.setNominations(false);
		assertTrue(h.until(60, () -> s.voteNom != null && !s.defense));
		assertTrue(s.vote("Moi", true).contains("ton maître, Maitre"), "il est prévenu en levant la main");
		int me = s.game().seatOf("Moi");
		assertTrue(h.until(60, () -> s.voteNom == null || s.clockPos > s.clockOrder.indexOf(me)));
		assertFalse(s.lockedHands.contains(me), "sa main n'est pas comptée");
		assertTrue(h.told.stream().anyMatch(t -> t.startsWith("Moi <- ") && t.contains("Ta main ne compte pas")));
	}

	@Test
	void laPartieRepartApresUnArretEnPleinCrepuscule() {
		Clock h = new Clock();
		Session s = firstDay(h, "commere", 9);
		openCouncil(h, s);
		s.ready("Moi");
		assertTrue(h.until(60, () -> s.game().dayOver()));
		s.saveNow();
		Clock after = new Clock();
		Session s2 = new Session(after, Rng.of(new Random(9)));
		s2.restore(h.saved);
		assertTrue(after.until(60, () -> s2.game() == null || s2.game().phase() == Game.Phase.NIGHT), "la nuit tombe encore d'elle-même");
	}

	@Test
	void desPartiesEntieresVontToutesALeurFin() {
		for (int k = 0; k < 60; k++) {
			Clock h = new Clock();
			Session s = new Session(h, Rng.of(new Random(100 + k)));
			s.addBots(new int[] {5, 7, 8, 10, 12, 15}[k % 6]);
			s.start("personne", Session.Mode.AUTO);
			assertTrue(h.until(3 * 3600, () -> s.game() == null), "partie " + k + " bloquée après : " + h.said.getLast());
		}
	}

	@Test
	void lAnnonceDuJourDitCommentAbreger() {
		Clock h = new Clock();
		Session s = firstDay(h, "commere", 10);
		assertTrue(h.said.stream().anyMatch(t -> t.contains("J'ai fini")), "on apprend au premier jour comment abréger");
	}
}
