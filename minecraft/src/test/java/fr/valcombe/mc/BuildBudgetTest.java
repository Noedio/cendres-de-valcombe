package fr.valcombe.mc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class BuildBudgetTest {
	@Test
	void uneSeuleFileAToutLeBudget() {
		BuildBudget b = new BuildBudget();
		b.take(1);
		b.spent(0, 0);
		BuildBudget.Slice s = b.take(2);
		assertEquals(BuildBudget.TOTAL_NANOS, s.nanos());
		assertEquals(BuildBudget.TOTAL_CHANGES, s.changes());
	}

	@Test
	void troisFilesSePartagentLeTick() {
		BuildBudget b = new BuildBudget();
		for (int i = 0; i < 3; i++) {
			b.take(1); // premier tick : les trois files se font connaître
		}
		long total = 0;
		for (int i = 0; i < 3; i++) {
			BuildBudget.Slice s = b.take(2);
			assertEquals(BuildBudget.TOTAL_NANOS / 3, s.nanos(), 1);
			b.spent(s.nanos(), s.changes());
			total += s.nanos();
		}
		assertTrue(total <= BuildBudget.TOTAL_NANOS);
	}

	@Test
	void ceQuUneFileLaisseRevientAuxSuivantes() {
		BuildBudget b = new BuildBudget();
		b.take(1);
		b.take(1);
		BuildBudget.Slice first = b.take(2);
		b.spent(first.nanos() / 10, 0); // la première file finit vite
		BuildBudget.Slice second = b.take(2);
		assertTrue(second.nanos() > first.nanos());
	}

	@Test
	void uneFileGardeToujoursUnMinimum() {
		BuildBudget b = new BuildBudget();
		b.take(1);
		BuildBudget.Slice s = b.take(2);
		b.spent(BuildBudget.TOTAL_NANOS * 2, BuildBudget.TOTAL_CHANGES * 2);
		BuildBudget.Slice late = b.take(2); // une file de plus, apparue en cours de tick
		assertEquals(BuildBudget.MIN_NANOS, late.nanos());
		assertEquals(BuildBudget.MIN_CHANGES, late.changes());
		assertTrue(s.nanos() > 0);
	}
}
