package fr.valcombe.mc;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;

/**
 * Le cercle de trônes de l'atelier carte : des trônes à égale distance d'un centre, chacun posé sur son bout de terrain.
 * Le mod client s'en sert pour l'aperçu, le serveur pour la pose : les deux tombent sur les mêmes blocs.
 */
public final class SeatCircle {
	public static final int MIN_RADIUS = 4;
	public static final int MAX_RADIUS = 40;
	/** Dénivelé suivi de part et d'autre du centre : une place en pente reste une place, un toit n'en est pas une. */
	private static final int SLOPE = 6;

	private SeatCircle() {
	}

	/** Le nombre de trônes ramené à ce qui se joue. */
	public static int seats(int n) {
		return Math.max(Village.MIN_SEATS, Math.min(Village.MAX_SEATS, n));
	}

	/** Le rayon ramené à ce qui se pose : deux blocs au moins d'un trône à l'autre. */
	public static int radius(int r, int n) {
		int least = (int) Math.ceil(1 / Math.sin(Math.PI / Math.max(3, n)));
		return Math.max(Math.max(MIN_RADIUS, least), Math.min(MAX_RADIUS, r));
	}

	/** Les décalages des n trônes d'un cercle de rayon r (x, z), le premier au nord, dans le sens des aiguilles d'une montre. */
	static int[][] offsets(int r, int n) {
		int[][] out = new int[n][2];
		for (int i = 0; i < n; i++) {
			double a = 2 * Math.PI * i / n - Math.PI / 2;
			out[i][0] = (int) Math.round(r * Math.cos(a));
			out[i][1] = (int) Math.round(r * Math.sin(a));
		}
		return out;
	}

	/** Où se posent les trônes autour de center (là où l'on se tient, au-dessus du sol), sur le terrain de level. */
	public static List<BlockPos> seats(BlockGetter level, BlockPos center, int radius, int count) {
		int n = seats(count);
		List<BlockPos> out = new ArrayList<>();
		for (int[] o : offsets(radius(radius, n), n)) {
			out.add(ground(level, center.offset(o[0], 0, o[1])));
		}
		return out;
	}

	/** Le sol le plus proche de at, au-dessus ou au-dessous ; at s'il n'y en a pas à portée. */
	private static BlockPos ground(BlockGetter level, BlockPos at) {
		for (int d = 0; d <= SLOPE; d++) {
			if (stands(level, at.below(d))) {
				return at.below(d);
			}
			if (stands(level, at.above(d))) {
				return at.above(d);
			}
		}
		return at;
	}

	private static boolean stands(BlockGetter level, BlockPos p) {
		return !level.getBlockState(p.below()).getCollisionShape(level, p.below()).isEmpty()
			&& level.getBlockState(p).getCollisionShape(level, p).isEmpty();
	}
}
