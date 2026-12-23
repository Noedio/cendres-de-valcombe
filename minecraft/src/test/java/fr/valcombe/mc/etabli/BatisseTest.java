package fr.valcombe.mc.etabli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import fr.valcombe.mc.etabli.Batisse.Genre;
import fr.valcombe.rules.GameException;

import java.util.Arrays;
import java.util.Map;

import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Une maison nue, bâtie en mémoire, et les gestes de l'Établi dessus. */
class BatisseTest {
	private static final int W = 31;
	private static final int H = 34;
	private static final BlockPos MIN = new BlockPos(-15, 60, -15);
	private static final BlockPos PIEDS = new BlockPos(0, 65, 0);

	@BeforeAll
	static void minecraft() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	private final BlockState[] sol = new BlockState[W * H * W];
	private final BlockState[] now;

	BatisseTest() {
		for (int i = 0; i < sol.length; i++) {
			sol[i] = (i / (W * W) < 5 ? Blocks.GRASS_BLOCK : Blocks.AIR).defaultBlockState();
		}
		now = sol.clone();
	}

	private Batisse lit() {
		return new Batisse(MIN, W, H, W, now.clone(), sol, PIEDS);
	}

	private void applique(Map<BlockPos, BlockState> m) {
		Batisse b = lit();
		m.forEach((p, s) -> now[b.index(p.getX(), p.getY(), p.getZ())] = s);
	}

	private BlockState a(int x, int y, int z) {
		return now[lit().index(x, y, z)];
	}

	private long compte(Genre g) {
		return lit().elements().stream().filter(e -> e.genre() == g).count();
	}

	private void maison() {
		applique(lit().ajouter(Piece.MAISON, PIEDS.below(), Direction.UP, 0));
	}

	@Test
	void reconnaitLaMaison() {
		assertFalse(lit().plan().murs());
		maison();
		Plan p = lit().plan();
		assertTrue(p.murs());
		assertEquals("[-3, -3, 3, 3]", Arrays.toString(new int[] {p.x0(), p.z0(), p.x1(), p.z1()}));
		assertEquals(69, p.toit());
		assertEquals(1, p.etages().length);
		assertEquals(Blocks.STONE_BRICKS, p.mur());
		assertEquals(Blocks.DEEPSLATE_TILES, p.couverture());
		assertEquals(1, compte(Genre.PORTE));
		assertEquals(3, compte(Genre.FENETRE));
		assertEquals(4, compte(Genre.MUR));
		assertEquals(1, compte(Genre.POUTRE));
		assertEquals(1, compte(Genre.TOIT));
		assertEquals(1, compte(Genre.SOL));
		assertEquals(0, compte(Genre.OBJET));
	}

	@Test
	void fenetreAjouteeDeplaceeRetiree() {
		maison();
		applique(lit().ajouter(Piece.FENETRE, new BlockPos(2, 65, 3), Direction.SOUTH, 0));
		assertEquals(4, compte(Genre.FENETRE));
		assertTrue(a(2, 66, 3).is(Blocks.GLASS_PANE) && a(2, 67, 3).is(Blocks.GLASS_PANE));
		applique(lit().deplacer(new BlockPos(2, 66, 3), new BlockPos(3, 66, 2), 3));
		assertTrue(a(2, 66, 3).is(Blocks.STONE_BRICKS), "le mur se referme");
		assertTrue(a(3, 67, 2).is(Blocks.GLASS_PANE));
		applique(lit().retirer(new BlockPos(3, 66, 2)));
		assertEquals(3, compte(Genre.FENETRE));
		assertThrows(GameException.class, () -> lit().deplacer(new BlockPos(0, 66, 3), new BlockPos(0, 66, 0), 0));
	}

	@Test
	void meubleEtCheminee() {
		maison();
		applique(lit().ajouter(Piece.LIT, new BlockPos(1, 64, 1), Direction.UP, 0));
		assertEquals(1, compte(Genre.OBJET));
		applique(lit().deplacer(new BlockPos(1, 65, 1), new BlockPos(-1, 65, -1), 1));
		assertEquals(1, compte(Genre.OBJET));
		assertTrue(a(1, 65, 1).isAir());
		assertThrows(GameException.class, () -> lit().ajouter(Piece.COFFRE, new BlockPos(-1, 64, -1), Direction.UP, 0));
		applique(lit().ajouter(Piece.CHEMINEE, new BlockPos(2, 71, 0), Direction.UP, 0));
		assertEquals(2, compte(Genre.OBJET), "le feu et ses briques ne font qu'un");
		applique(lit().retirer(new BlockPos(2, 72, 0)));
		assertEquals(1, compte(Genre.OBJET));
	}

	@Test
	void matieres() {
		maison();
		applique(lit().matiere(new BlockPos(1, 65, 3), Blocks.BRICKS, true));
		assertEquals(Blocks.BRICKS, lit().plan().mur());
		assertTrue(a(3, 65, 1).is(Blocks.BRICKS));
		applique(lit().matiere(new BlockPos(1, 69, 4), Blocks.SPRUCE_PLANKS, true));
		assertTrue(a(1, 69, 4).is(Blocks.SPRUCE_STAIRS));
		assertEquals(Direction.NORTH, a(1, 69, 4).getValue(StairBlock.FACING), "les escaliers gardent leur côté");
		assertThrows(GameException.class, () -> lit().matiere(new BlockPos(1, 65, 3), Blocks.TNT, true));
	}

	@Test
	void elargirPuisResserrer() {
		maison();
		BlockState[] avant = now.clone();
		for (int k = 0; k < 4; k++) {
			applique(lit().elargir(k % 2 == 0, true));
			Plan p = lit().plan();
			assertEquals(7 + k / 2 + 1, p.x1() - p.x0() + 1);
			assertEquals(1, compte(Genre.TOIT));
			assertEquals(1, compte(Genre.PORTE));
			assertEquals(0, compte(Genre.OBJET), "rien ne se détache");
			assertEquals(69, p.toit());
		}
		Plan p = lit().plan();
		assertEquals("[-4, -4, 4, 4]", Arrays.toString(new int[] {p.x0(), p.z0(), p.x1(), p.z1()}).replace("[-3, -3, 5, 5]", "?"));
		for (int k = 0; k < 4; k++) {
			applique(lit().elargir(k % 2 == 0, false));
		}
		assertEquals(7, lit().plan().x1() - lit().plan().x0() + 1);
		assertEquals(compte(avant), compte(now), "revenue à sa taille, elle a autant de blocs");
	}

	private long compte(BlockState[] m) {
		long n = 0;
		for (int i = 0; i < m.length; i++) {
			n += m[i] != sol[i] ? 1 : 0;
		}
		return n;
	}

	@Test
	void etages() {
		maison();
		BlockState[] avant = now.clone();
		applique(lit().etage(true));
		Plan p = lit().plan();
		assertEquals("[65, 70]", Arrays.toString(p.etages()));
		assertEquals(74, p.toit());
		assertEquals(6, compte(Genre.FENETRE));
		assertEquals(1, compte(Genre.PORTE));
		assertEquals(1, compte(Genre.OBJET), "l'échelle");
		applique(lit().ajouter(Piece.BALCON, new BlockPos(0, 73, -3), Direction.NORTH, 0));
		assertEquals(2, compte(Genre.PORTE));
		assertEquals(2, lit().plan().etages().length);
		assertEquals(74, lit().plan().toit());
		applique(lit().retirer(new BlockPos(0, 69, -4)));
		applique(lit().retirer(new BlockPos(0, 70, -3)));
		applique(lit().etage(false));
		assertTrue(Arrays.equals(avant, now), "l'étage retiré, la maison est celle d'avant");
		assertThrows(GameException.class, () -> lit().etage(false));
	}

	@Test
	void toitsEtMurs() {
		maison();
		for (Piece t : new Piece[] {Piece.TOIT_PANS, Piece.TOIT_PLAT, Piece.TOIT_POINTU}) {
			applique(lit().ajouter(t, new BlockPos(0, 69, 4), Direction.UP, 0));
			assertEquals(1, compte(Genre.TOIT), t.nom);
			assertEquals(69, lit().plan().toit(), t.nom);
			assertEquals(0, compte(Genre.OBJET), t.nom);
			applique(lit().elargir(true, true));
			assertEquals(1, compte(Genre.TOIT), t.nom + " élargi");
			assertEquals(0, compte(Genre.OBJET), t.nom + " élargi");
		}
		applique(lit().retirer(new BlockPos(1, 65, 3)));
		assertEquals(3, compte(Genre.MUR));
		assertTrue(lit().plan().murs());
		applique(lit().ajouter(Piece.MUR, new BlockPos(0, 64, 3), Direction.UP, 0));
		assertEquals(4, compte(Genre.MUR));
	}

	@Test
	void piecesExistent() {
		for (Piece p : Piece.values()) {
			Block b = Matieres.bloc(p.image);
			assertTrue(b != null || p.image.contains("tulip"), p.image);
		}
		assertNotNull(Matieres.matiere(Blocks.DEEPSLATE_TILES).escalier());
		assertTrue(Matieres.choix(Blocks.STONE_BRICKS).size() > 25);
		assertTrue(Matieres.choix(Blocks.SPRUCE_DOOR).size() > 5);
	}
}
