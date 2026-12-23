package fr.valcombe.mc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import net.minecraft.core.BlockPos;

import org.junit.jupiter.api.Test;

/** La main de l'atelier carte : le cercle de trônes, et les bâtiments qu'une carte garde en mémoire. */
class MapHandTest {
	private static Village.Batiment puits(int x, int y, int z) {
		return new Village.Batiment("Puits", "", new int[] {x, y, z}, new int[] {x - 1, y - 1, z - 1, x + 1, y + 3, z + 1});
	}

	@Test
	void leCercleGardeDeuxBlocsEntreLesTrones() {
		for (int n = Village.MIN_SEATS; n <= Village.MAX_SEATS; n++) {
			int[][] o = SeatCircle.offsets(SeatCircle.radius(0, n), n);
			assertEquals(n, o.length);
			assertEquals(0, o[0][0], "le premier est au nord");
			assertTrue(o[0][1] < 0);
			for (int i = 0; i < n; i++) {
				int[] next = o[(i + 1) % n];
				assertTrue(Math.max(Math.abs(o[i][0] - next[0]), Math.abs(o[i][1] - next[1])) >= 1, n + " trônes, aucun sur un autre");
			}
		}
		assertEquals(SeatCircle.MAX_RADIUS, SeatCircle.radius(500, 12));
		assertEquals(Village.MIN_SEATS, SeatCircle.seats(1));
		assertEquals(Village.MAX_SEATS, SeatCircle.seats(99));
	}

	@Test
	void unVillageGenereConnaitSesMaisonsEtSaSalle() {
		Village v = Village.generated(new BlockPos(100, 64, -40), "gothique", 8, 1, true);
		assertEquals(v.houseCount(), v.batiments().stream().filter(b -> b.repere().equals("maison")).count());
		assertNull(v.relBatiments(), "rien n'est écrit tant qu'aucun n'a bougé");
		v.setBatiments(v.batiments());
		int n = v.batiments().size();
		Village w = Village.generated(new BlockPos(0, 64, 0), "gothique", 8, 1, true);
		w.setRelBatiments(v.relBatiments());
		assertEquals(n, w.batiments().size());
		assertEquals(v.batiments().get(0).pieds()[0] - 100, w.batiments().get(0).pieds()[0], "ils suivent la carte où on la pose");
	}

	@Test
	void uneFicheAbimeeNeDonnePasDeBatiment() {
		Village v = Village.custom(new BlockPos(0, 64, 0));
		v.setBatiments(java.util.Arrays.asList(puits(4, 65, 4), null, new Village.Batiment("x", "", null, null),
			new Village.Batiment("x", "", new int[3], new int[] {0, 0, 0, 5000, 1, 1})));
		assertEquals(1, v.batiments().size());
	}

	@Test
	void annulerUnRepereNeDefaitPasLeBatimentPoseEnsuite() {
		Village v = Village.custom(new BlockPos(0, 64, 0));
		BlockPos a = new BlockPos(5, 65, 5);
		BlockPos b = new BlockPos(9, 65, 5);
		v.addHouse(a);
		Village.Marks before = v.marks();
		assertEquals(List.of(b), before.with(Village.Mark.HOUSE, a, b).houses());
		assertEquals(List.of(a, b), before.with(Village.Mark.HOUSE, null, b).houses());
		assertTrue(before.with(Village.Mark.HOUSE, a, null).houses().isEmpty());
		assertEquals(b, before.with(Village.Mark.ROOM, null, b).convocation());
		assertFalse(before.with(Village.Mark.ROOM, null, b).houses().isEmpty());
	}
}
