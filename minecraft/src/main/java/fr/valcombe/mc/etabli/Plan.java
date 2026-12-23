package fr.valcombe.mc.etabli;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;

/**
 * Le plan d'un bâtiment, dans les coordonnées du monde : le rectangle de ses murs, le niveau des pieds à chaque étage, celui
 * où commence le toit, et de quoi ses murs, son toit et son plancher sont faits. murs est faux pour ce qui n'en a pas (un
 * puits, un arbre, une parcelle vide) : seuls ses objets se retouchent.
 */
public record Plan(boolean murs, int x0, int z0, int x1, int z1, int[] etages, int toit, Block mur, Block couverture, Block plancher) {
	/** Sur le mur, coins compris. */
	public boolean surMur(int x, int z) {
		return murs && x >= x0 && x <= x1 && z >= z0 && z <= z1 && (x == x0 || x == x1 || z == z0 || z == z1);
	}

	public boolean coin(int x, int z) {
		return (x == x0 || x == x1) && (z == z0 || z == z1);
	}

	public boolean dedans(int x, int z) {
		return murs && x > x0 && x < x1 && z > z0 && z < z1;
	}

	/** De quel côté ce mur regarde dehors ; null à un coin ou hors des murs. */
	public Direction dehors(int x, int z) {
		if (!surMur(x, z) || coin(x, z)) {
			return null;
		}
		return x == x0 ? Direction.WEST : x == x1 ? Direction.EAST : z == z0 ? Direction.NORTH : Direction.SOUTH;
	}

	/** Le rang de l'étage où se trouve cette hauteur (0 : le rez-de-chaussée). */
	public int etage(int y) {
		int n = 0;
		for (int i = 0; i < etages.length; i++) {
			n = y >= etages[i] ? i : n;
		}
		return n;
	}

	/** Le niveau des pieds à cet endroit. */
	public int pieds(int y) {
		return etages[etage(y)];
	}

	/** Le premier niveau au-dessus de cet étage : le plancher suivant, ou le toit. */
	public int plafond(int y) {
		int n = etage(y);
		return n + 1 < etages.length ? etages[n + 1] - 1 : toit;
	}
}
