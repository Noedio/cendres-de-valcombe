package fr.valcombe.mc.etabli;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Function;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.SlabType;

/**
 * Ce qu'on ajoute à un bâtiment d'un geste. Une pièce sait seule où elle va : une porte descend au niveau du sol, une
 * fenêtre à hauteur des yeux, un lit se pose par terre. Le même calcul sert à l'aperçu du client et à la pose du serveur.
 */
public enum Piece {
	PORTE("Porte", "spruce_door", false),
	PORTE_DOUBLE("Double porte", "dark_oak_door", false),
	FENETRE("Fenêtre", "glass_pane", false),
	GRANDE_FENETRE("Grande fenêtre", "glass", false),
	TOIT_POINTU("Toit pointu", "deepslate_tile_stairs", false),
	TOIT_PANS("Toit à deux pans", "spruce_stairs", false),
	TOIT_PLAT("Toit plat", "deepslate_tile_slab", false),
	CHEMINEE("Cheminée", "bricks", false),
	BALCON("Balcon", "spruce_fence", false),
	AUVENT("Auvent", "spruce_slab", false),
	LANTERNE("Lanterne", "lantern", false),
	JARDINIERE("Jardinière", "red_tulip", false),
	LIERRE("Lierre", "vine", false),
	BANNIERE("Bannière", "red_banner", false),
	MUR("Mur", "stone_bricks", true),
	LIT("Lit", "red_bed", true),
	TABLE("Table", "spruce_pressure_plate", true),
	CHAISE("Chaise", "spruce_stairs", true),
	TAPIS("Tapis", "red_carpet", true),
	BIBLIOTHEQUE("Bibliothèque", "bookshelf", true),
	COFFRE("Coffre", "chest", true),
	TONNEAU("Tonneau", "barrel", true),
	FOURNEAU("Fourneau", "furnace", true),
	ETABLI("Établi", "crafting_table", true),
	PLANTE("Plante", "fern", true),
	LAMPE("Lampe", "lantern", true),
	MAISON("Maison nue", "spruce_door", false);

	public final String nom;
	/** L'objet qui la montre. */
	public final String image;
	/** Se pose à l'intérieur. */
	public final boolean dedans;

	Piece(String nom, String image, boolean dedans) {
		this.nom = nom;
		this.image = image;
		this.dedans = dedans;
	}

	/** Ce que poserait une pièce : ses blocs, ou la raison pour laquelle elle ne va pas là. */
	public record Pose(Map<BlockPos, BlockState> blocs, String refus) {
		static Pose non(String refus) {
			return new Pose(Map.of(), refus);
		}

		public boolean bonne() {
			return refus == null;
		}
	}

	public boolean estToit() {
		return this == TOIT_POINTU || this == TOIT_PANS || this == TOIT_PLAT;
	}

	private static final String AU_MUR = "Vise un mur";
	private static final String PLEIN = "Pas la place ici";

	/**
	 * Cette pièce, posée en visant ce bloc sur cette face, tournée de tant de quarts.
	 *
	 * @param monde ce qu'il y a à cet endroit du monde
	 */
	public Pose pose(Plan p, BlockPos vise, Direction face, int quarts, Function<BlockPos, BlockState> monde) {
		if (this == MAISON) {
			return p.murs() ? Pose.non("Elle a déjà des murs") : new Pose(maison(vise.relative(face)), null);
		}
		if (!p.murs() && (estToit() || this == PORTE || this == PORTE_DOUBLE || this == FENETRE || this == GRANDE_FENETRE || this == BALCON
			|| this == MUR)) {
			return Pose.non("Il faut d'abord des murs");
		}
		Map<BlockPos, BlockState> out = new LinkedHashMap<>();
		if (estToit()) {
			toit(this, p.x0(), p.z0(), p.x1(), p.z1(), p.toit(), p.couverture(), p.mur(), out);
			return new Pose(out, null);
		}
		int x = vise.getX();
		int y = vise.getY();
		int z = vise.getZ();
		Direction dehors = p.dehors(x, z);
		boolean mur = dehors != null && y >= p.etages()[0] && y < p.toit();
		if (this == PORTE || this == PORTE_DOUBLE || this == FENETRE || this == GRANDE_FENETRE) {
			return mur ? percer(p, vise, dehors) : Pose.non(AU_MUR);
		}
		if (this == BALCON) {
			return mur ? balcon(p, vise, dehors, monde) : Pose.non(AU_MUR);
		}
		if (this == MUR) {
			return cloison(p, vise.relative(face), quarts, monde);
		}
		boolean cote = face.getAxis().isHorizontal();
		BlockPos at = vise.relative(face);
		if (this == JARDINIERE || this == LIERRE || this == BANNIERE || this == AUVENT) {
			if (!cote) {
				return Pose.non(AU_MUR);
			}
			accrocher(p, at, face, monde, out);
		} else if (this == CHEMINEE) {
			if (face != Direction.UP) {
				return Pose.non("Vise le dessus du toit");
			}
			Block brique = Blocks.BRICKS;
			for (int i = 0; i < 3; i++) {
				out.put(at.above(i), brique.defaultBlockState());
			}
			out.put(at.above(3), Blocks.CAMPFIRE.defaultBlockState());
		} else if ((this == LANTERNE || this == LAMPE) && cote) {
			// À un mur : une potence, et la lanterne pendue dessous.
			out.put(at.above(), Blocks.SPRUCE_FENCE.defaultBlockState());
			out.put(at, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
		} else if (this == LANTERNE || this == LAMPE) {
			out.put(at, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, face == Direction.DOWN));
		} else {
			if (cote) {
				at = descendre(at, monde);
			} else if (face == Direction.DOWN) {
				return Pose.non("Vise le sol");
			}
			poser(at, Direction.from2DDataValue(quarts & 3), out);
		}
		for (BlockPos b : out.keySet()) {
			if (!libre(monde.apply(b))) {
				return Pose.non(PLEIN);
			}
		}
		return new Pose(out, null);
	}

	/** Une case où l'on peut poser : vide, ou de l'herbe. */
	public static boolean libre(BlockState s) {
		return s.isAir() || s.canBeReplaced();
	}

	private static BlockPos descendre(BlockPos at, Function<BlockPos, BlockState> monde) {
		for (int i = 0; i < 12 && libre(monde.apply(at.below())); i++) {
			at = at.below();
		}
		return at;
	}

	/** Une ouverture dans le mur : la porte au ras du sol, la fenêtre un bloc plus haut. */
	private Pose percer(Plan p, BlockPos vise, Direction dehors) {
		Map<BlockPos, BlockState> out = new LinkedHashMap<>();
		Direction cote = dehors.getClockWise();
		int bas = p.pieds(vise.getY());
		boolean porte = this == PORTE || this == PORTE_DOUBLE;
		int large = this == PORTE_DOUBLE ? 2 : this == GRANDE_FENETRE ? 3 : 1;
		if (p.plafond(vise.getY()) - bas < (porte ? 2 : 3)) {
			return Pose.non("Le mur est trop bas");
		}
		for (int i = 0; i < large; i++) {
			BlockPos b = new BlockPos(vise.getX(), bas, vise.getZ()).relative(cote, i - (large == 3 ? 1 : 0));
			if (p.dehors(b.getX(), b.getZ()) != dehors) {
				return Pose.non("Trop près du coin");
			}
			if (porte) {
				Block bois = this == PORTE ? Blocks.SPRUCE_DOOR : Blocks.DARK_OAK_DOOR;
				BlockState d = bois.defaultBlockState().setValue(DoorBlock.FACING, dehors)
					.setValue(DoorBlock.HINGE, i == 0 ? DoorHingeSide.LEFT : DoorHingeSide.RIGHT);
				out.put(b, d.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
				out.put(b.above(), d.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
			} else {
				out.put(b.above(), Blocks.GLASS_PANE.defaultBlockState());
				out.put(b.above(2), Blocks.GLASS_PANE.defaultBlockState());
			}
		}
		return new Pose(out, null);
	}

	private static Pose balcon(Plan p, BlockPos vise, Direction dehors, Function<BlockPos, BlockState> monde) {
		if (p.etage(vise.getY()) == 0) {
			return Pose.non("Ajoute d'abord un étage");
		}
		Map<BlockPos, BlockState> out = new LinkedHashMap<>();
		Direction cote = dehors.getClockWise();
		BlockPos seuil = new BlockPos(vise.getX(), p.pieds(vise.getY()), vise.getZ());
		for (int i = -1; i <= 1; i++) {
			if (p.dehors(seuil.relative(cote, i).getX(), seuil.relative(cote, i).getZ()) != dehors) {
				return Pose.non("Trop près du coin");
			}
			for (int k = 1; k <= 2; k++) {
				BlockPos b = seuil.relative(cote, i).relative(dehors, k);
				out.put(b.below(), Blocks.SPRUCE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP));
				if (k == 2 || i != 0) {
					out.put(b, Blocks.SPRUCE_FENCE.defaultBlockState());
				}
			}
		}
		for (BlockPos b : out.keySet()) {
			if (!libre(monde.apply(b))) {
				return Pose.non(PLEIN);
			}
		}
		BlockState d = Blocks.SPRUCE_DOOR.defaultBlockState().setValue(DoorBlock.FACING, dehors);
		out.put(seuil, d.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
		out.put(seuil.above(), d.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
		return new Pose(out, null);
	}

	/** Un mur entier d'un coup : d'un obstacle à l'autre, du sol au plafond. Il ferme aussi un côté qu'on a ouvert. */
	private static Pose cloison(Plan p, BlockPos at, int quarts, Function<BlockPos, BlockState> monde) {
		at = descendre(at, monde);
		if (!libre(monde.apply(at)) || !p.dedans(at.getX(), at.getZ()) && !p.surMur(at.getX(), at.getZ())) {
			return Pose.non("Vise le sol de la maison");
		}
		Direction dehors = p.dehors(at.getX(), at.getZ());
		Direction d = dehors != null ? dehors.getClockWise() : (quarts & 1) == 0 ? Direction.EAST : Direction.SOUTH;
		int haut = p.plafond(at.getY());
		Map<BlockPos, BlockState> out = new LinkedHashMap<>();
		for (Direction way : new Direction[] {d, d.getOpposite()}) {
			BlockPos b = at;
			for (int i = 0; i < 40 && libre(monde.apply(b)) && (p.dedans(b.getX(), b.getZ()) || p.surMur(b.getX(), b.getZ())); i++) {
				for (int y = at.getY(); y < haut; y++) {
					BlockPos c = new BlockPos(b.getX(), y, b.getZ());
					if (libre(monde.apply(c))) {
						out.put(c, p.mur().defaultBlockState());
					}
				}
				b = b.relative(way);
			}
		}
		return new Pose(out, null);
	}

	/** Ce qui tient à un mur, du côté de cette face. */
	private void accrocher(Plan p, BlockPos at, Direction face, Function<BlockPos, BlockState> monde, Map<BlockPos, BlockState> out) {
		Direction cote = face.getClockWise();
		Direction mur = face.getOpposite();
		if (this == BANNIERE) {
			Block b = Matieres.bloc("red_wall_banner");
			out.put(at, b.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, face));
			return;
		}
		for (int i = -1; i <= 1; i++) {
			BlockPos b = at.relative(cote, i);
			if (monde.apply(b.relative(mur)).isAir()) {
				continue;
			}
			switch (this) {
				case AUVENT -> out.put(b, Blocks.SPRUCE_SLAB.defaultBlockState());
				case JARDINIERE -> {
					out.put(b, Blocks.SPRUCE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP));
					out.put(b.above(), (i == 0 ? Blocks.POTTED_DANDELION : Blocks.POTTED_RED_TULIP).defaultBlockState());
				}
				default -> {
					// Le lierre descend plus ou moins bas d'une colonne à l'autre.
					for (int k = 0; k < 3 - (i & 1); k++) {
						BlockPos c = b.below(k);
						if (libre(monde.apply(c)) && !monde.apply(c.relative(mur)).isAir()) {
							out.put(c, Blocks.VINE.defaultBlockState().setValue(VineBlock.getPropertyForFace(mur), true));
						}
					}
				}
			}
		}
	}

	/** Un meuble posé par terre, tourné vers d. */
	private void poser(BlockPos at, Direction d, Map<BlockPos, BlockState> out) {
		switch (this) {
			case LIT -> {
				Block lit = Matieres.bloc("red_bed");
				BlockState s = lit.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, d);
				out.put(at, s.setValue(BedBlock.PART, BedPart.FOOT));
				out.put(at.relative(d), s.setValue(BedBlock.PART, BedPart.HEAD));
			}
			case TABLE -> {
				out.put(at, Blocks.SPRUCE_FENCE.defaultBlockState());
				out.put(at.above(), Blocks.SPRUCE_PRESSURE_PLATE.defaultBlockState());
			}
			case CHAISE -> out.put(at, Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, d));
			case TAPIS -> {
				for (int i = -1; i <= 1; i++) {
					for (int k = -1; k <= 1; k++) {
						out.put(at.offset(i, 0, k), Matieres.bloc("red_carpet").defaultBlockState());
					}
				}
			}
			case BIBLIOTHEQUE -> {
				out.put(at, Blocks.BOOKSHELF.defaultBlockState());
				out.put(at.above(), Blocks.BOOKSHELF.defaultBlockState());
			}
			case COFFRE -> out.put(at, tourne(Blocks.CHEST, d));
			case TONNEAU -> out.put(at, Blocks.BARREL.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP));
			case FOURNEAU -> out.put(at, tourne(Blocks.FURNACE, d));
			case ETABLI -> out.put(at, Blocks.CRAFTING_TABLE.defaultBlockState());
			default -> out.put(at, Blocks.POTTED_FERN.defaultBlockState());
		}
	}

	private static BlockState tourne(Block b, Direction d) {
		return b.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, d);
	}

	/** Un toit neuf au-dessus de ces murs, qui déborde d'un bloc. */
	static void toit(Piece style, int x0, int z0, int x1, int z1, int bas, Block couverture, Block mur, Map<BlockPos, BlockState> out) {
		Matieres.Matiere m = Matieres.toiture(couverture);
		BlockState escalier = m.escalier().defaultBlockState();
		BlockState faite = m.dalle().defaultBlockState();
		if (style == TOIT_PLAT) {
			Block creneau = m.forme(Matieres.Forme.MURET);
			for (int x = x0 - 1; x <= x1 + 1; x++) {
				for (int z = z0 - 1; z <= z1 + 1; z++) {
					out.put(new BlockPos(x, bas, z), m.plein().defaultBlockState());
					boolean bord = x == x0 - 1 || x == x1 + 1 || z == z0 - 1 || z == z1 + 1;
					if (bord && (x - x0 + z - z0 & 1) == 0) {
						out.put(new BlockPos(x, bas + 1, z), (creneau == null ? m.dalle() : creneau).defaultBlockState());
					}
				}
			}
			return;
		}
		if (style == TOIT_POINTU) {
			for (int k = 0;; k++) {
				int a0 = x0 - 1 + k;
				int a1 = x1 + 1 - k;
				int b0 = z0 - 1 + k;
				int b1 = z1 + 1 - k;
				if (a0 > a1 || b0 > b1) {
					return;
				}
				boolean fin = a0 == a1 || b0 == b1;
				for (int x = a0; x <= a1; x++) {
					for (int z = b0; z <= b1; z++) {
						if (fin) {
							out.put(new BlockPos(x, bas + k, z), faite);
						} else if (x == a0 || x == a1 || z == b0 || z == b1) {
							Direction monte = z == b0 ? Direction.SOUTH : z == b1 ? Direction.NORTH : x == a0 ? Direction.EAST : Direction.WEST;
							out.put(new BlockPos(x, bas + k, z), escalier.setValue(StairBlock.FACING, monte));
						}
					}
				}
			}
		}
		// Deux pans : le faîte suit le plus long côté, un pignon ferme chaque bout.
		boolean long1 = x1 - x0 >= z1 - z0;
		int p0 = long1 ? z0 : x0;
		int p1 = long1 ? z1 : x1;
		int f0 = long1 ? x0 : z0;
		int f1 = long1 ? x1 : z1;
		for (int k = 0; p0 - 1 + k <= p1 + 1 - k; k++) {
			int a = p0 - 1 + k;
			int b = p1 + 1 - k;
			for (int f = f0 - 1; f <= f1 + 1; f++) {
				if (a == b) {
					out.put(at(long1, f, bas + k, a), faite);
				} else {
					out.put(at(long1, f, bas + k, a), escalier.setValue(StairBlock.FACING, long1 ? Direction.SOUTH : Direction.EAST));
					out.put(at(long1, f, bas + k, b), escalier.setValue(StairBlock.FACING, long1 ? Direction.NORTH : Direction.WEST));
				}
				if (f == f0 || f == f1) {
					for (int c = a + 1; c < b; c++) {
						out.put(at(long1, f, bas + k, c), mur.defaultBlockState());
					}
				}
			}
		}
	}

	private static BlockPos at(boolean long1, int f, int y, int p) {
		return long1 ? new BlockPos(f, y, p) : new BlockPos(p, y, f);
	}

	/** De quoi commencer : quatre murs, une porte au nord, un toit. */
	private static Map<BlockPos, BlockState> maison(BlockPos pieds) {
		Map<BlockPos, BlockState> out = new LinkedHashMap<>();
		int r = 3;
		for (int x = -r; x <= r; x++) {
			for (int z = -r; z <= r; z++) {
				out.put(pieds.offset(x, -1, z), Blocks.SPRUCE_PLANKS.defaultBlockState());
				boolean bord = Math.abs(x) == r || Math.abs(z) == r;
				boolean coin = Math.abs(x) == r && Math.abs(z) == r;
				for (int y = 0; bord && y < 4; y++) {
					boolean fenetre = (y == 1 || y == 2) && (x == 0 && z == r || z == 0);
					out.put(pieds.offset(x, y, z), (coin ? Blocks.DARK_OAK_LOG : fenetre ? Blocks.GLASS_PANE : Blocks.STONE_BRICKS)
						.defaultBlockState());
				}
			}
		}
		BlockState d = Blocks.SPRUCE_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.NORTH);
		out.put(pieds.north(r), d.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
		out.put(pieds.north(r).above(), d.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
		toit(TOIT_POINTU, pieds.getX() - r, pieds.getZ() - r, pieds.getX() + r, pieds.getZ() + r, pieds.getY() + 4, Blocks.DEEPSLATE_TILES,
			Blocks.STONE_BRICKS, out);
		return out;
	}
}
