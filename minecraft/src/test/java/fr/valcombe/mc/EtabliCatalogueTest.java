package fr.valcombe.mc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import fr.valcombe.mc.etabli.Batisse;
import fr.valcombe.mc.etabli.Matieres;
import fr.valcombe.mc.etabli.Piece;
import fr.valcombe.rules.GameException;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Chaque structure fournie passe sur l'Établi : une maison y a ses murs et son toit, et aucun geste ne casse. */
class EtabliCatalogueTest {
	private static final int R = 24;
	private static final int H = 48;
	private static final int SOL = 12;

	@TempDir
	Path creations;

	@BeforeAll
	static void minecraft() {
		net.minecraft.SharedConstants.tryDetectVersion();
		net.minecraft.server.Bootstrap.bootStrap();
	}

	/** La structure posée au milieu d'une plaine, comme sur sa parcelle. */
	private static Batisse pose(StructureStore.Def d, Clip c) {
		int side = 2 * R + 1;
		BlockState[] sol = new BlockState[side * side * H];
		for (int i = 0; i < sol.length; i++) {
			sol[i] = (i / (side * side) < SOL ? Blocks.DIRT : Blocks.AIR).defaultBlockState();
		}
		BlockState[] now = sol.clone();
		for (int i = 0; i < c.cells.length; i++) {
			int x = i % c.width - d.ancre[0] + R;
			int z = i / c.width % c.length - d.ancre[2] + R;
			int y = i / (c.width * c.length) - d.ancre[1] + SOL;
			if (c.cells[i] != Clip.EMPTY && x >= 0 && z >= 0 && y >= 0 && x < side && z < side && y < H) {
				now[(y * side + z) * side + x] = c.palette.get(c.cells[i]);
			}
		}
		return new Batisse(BlockPos.ZERO, side, H, side, now, sol, new BlockPos(R, SOL, R));
	}

	/** Le geste, ou null s'il est refusé (une GameException dit pourquoi au joueur) ; toute autre erreur est un bug. */
	private static Map<BlockPos, BlockState> essaie(Supplier<Map<BlockPos, BlockState>> geste) {
		try {
			return geste.get();
		} catch (GameException e) {
			assertTrue(!e.getMessage().isBlank());
			return null;
		}
	}

	@Test
	void toutLeCatalogue() {
		StructureStore store = new StructureStore(creations);
		List<StructureStore.Def> defs = store.list();
		assertTrue(defs.size() > 8, "catalogue : " + defs.size());
		for (StructureStore.Def d : defs) {
			Batisse b = pose(d, store.clip(d.id));
			long toits = b.elements().stream().filter(e -> e.genre() == Batisse.Genre.TOIT).count();
			assertTrue(!b.elements().isEmpty(), d.id);
			if (!d.repere.isEmpty()) {
				assertTrue(b.plan().murs(), d.id + " a des murs");
				assertEquals(1, toits, d.id + " a un toit");
				assertTrue(essaie(() -> b.elargir(true, true)) != null, d.id + " s'élargit");
				assertTrue(essaie(() -> b.etage(true)) != null, d.id + " prend un étage");
			}
			for (Batisse.Element e : b.elements()) {
				int side = 2 * R + 1;
				int i = e.cases()[0];
				BlockPos p = new BlockPos(i % side, i / (side * side), i / side % side);
				essaie(() -> b.retirer(p));
				essaie(() -> b.deplacer(p, p.offset(1, 0, 0), 1));
				for (Block m : Matieres.choix(b.montre(e)).stream().limit(3).toList()) {
					essaie(() -> b.matiere(p, m, true));
				}
				for (Piece piece : Piece.values()) {
					for (Direction f : Direction.values()) {
						essaie(() -> b.ajouter(piece, p, f, 1));
					}
				}
			}
			essaie(() -> b.elargir(false, false));
			essaie(() -> b.etage(false));
		}
	}
}
