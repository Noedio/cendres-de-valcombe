package fr.valcombe.mc.etabli;

import fr.valcombe.rules.GameException;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.StainedGlassPaneBlock;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

/**
 * Un bâtiment vu comme des éléments plutôt que des blocs : ses portes, ses fenêtres, ses murs, son toit, chaque meuble. Il
 * se lit dans les blocs eux-mêmes : rien n'est à déclarer, une maison bâtie à la main se retouche comme une autre.
 * <p>
 * Chaque geste rend les blocs à changer dans le monde, sans y toucher : c'est l'Établi qui les pose et sait les annuler.
 */
public final class Batisse {
	/** De quelle sorte est un élément ; le mot est celui que reçoit le client. */
	public enum Genre {
		PORTE, FENETRE, TOIT, MUR, POUTRE, SOL, OBJET
	}

	/** Un élément : ses cases, par leur rang dans la zone. */
	public record Element(int id, Genre genre, int[] cases) {
	}

	/** Des meubles pleins comme un mur, mais qu'on prend un par un. */
	private static final Set<Block> MEUBLES = Set.of(Blocks.BOOKSHELF, Blocks.HAY_BLOCK, Blocks.CRAFTING_TABLE, Blocks.CARTOGRAPHY_TABLE,
		Blocks.FLETCHING_TABLE, Blocks.SMITHING_TABLE, Blocks.LOOM, Blocks.NOTE_BLOCK, Blocks.MELON, Blocks.PUMPKIN, Blocks.CARVED_PUMPKIN,
		Blocks.JACK_O_LANTERN, Blocks.TNT, Blocks.GLOWSTONE, Blocks.SEA_LANTERN);
	/** Au plus grand, d'un mur à l'autre. */
	private static final int COTE_MAX = 25;
	private static final int COTE_MIN = 5;
	private static final int ETAGES_MAX = 4;

	private final BlockPos min;
	private final int w;
	private final int h;
	private final int l;
	private final BlockState[] now;
	/** Le terrain, comme si le bâtiment n'était pas là. */
	private final BlockState[] sol;
	private final BlockPos pieds;
	private final boolean[] own;
	private final Plan plan;
	private final int[] rang;
	private final List<Element> elements = new ArrayList<>();

	public Batisse(BlockPos min, int w, int h, int l, BlockState[] now, BlockState[] sol, BlockPos pieds) {
		this.min = min;
		this.w = w;
		this.h = h;
		this.l = l;
		this.now = now;
		this.sol = sol;
		this.pieds = pieds;
		own = new boolean[now.length];
		for (int i = 0; i < now.length; i++) {
			own[i] = !now[i].isAir() && now[i] != sol[i] && !(connects(now[i]) && now[i].is(sol[i].getBlock()));
		}
		plan = lirePlan();
		// Autour des murs, ce qui change dans le sol est un chemin, une plate-bande : pas un élément du bâtiment.
		for (int i = 0; plan.murs() && i < now.length; i++) {
			if (y(i) < pieds.getY() && !(plan.dedans(x(i), z(i)) || plan.surMur(x(i), z(i)))) {
				own[i] = false;
			}
		}
		rang = new int[now.length];
		Arrays.fill(rang, -1);
		lireElements();
	}

	// ------------------------------------------------------------------
	// Cases
	// ------------------------------------------------------------------

	private int x(int i) {
		return min.getX() + i % w;
	}

	private int y(int i) {
		return min.getY() + i / (w * l);
	}

	private int z(int i) {
		return min.getZ() + i / w % l;
	}

	private BlockPos pos(int i) {
		return new BlockPos(x(i), y(i), z(i));
	}

	/** Le rang de cette case du monde, ou -1 hors de la zone. */
	public int index(int x, int y, int z) {
		int a = x - min.getX();
		int b = y - min.getY();
		int c = z - min.getZ();
		return a < 0 || b < 0 || c < 0 || a >= w || b >= h || c >= l ? -1 : (b * l + c) * w + a;
	}

	private int index(BlockPos p) {
		return index(p.getX(), p.getY(), p.getZ());
	}

	private boolean own(int x, int y, int z) {
		int i = index(x, y, z);
		return i >= 0 && own[i];
	}

	public Plan plan() {
		return plan;
	}

	public List<Element> elements() {
		return elements;
	}

	/** Le rang de l'élément de chaque case de la zone (-1 : aucun). */
	public int[] rangs() {
		return rang;
	}

	public Element element(BlockPos p) {
		int i = index(p);
		return i < 0 || rang[i] < 0 ? null : elements.get(rang[i]);
	}

	// ------------------------------------------------------------------
	// De quoi est fait un bloc
	// ------------------------------------------------------------------

	static boolean connects(BlockState s) {
		return s.getBlock() instanceof CrossCollisionBlock || s.getBlock() instanceof WallBlock;
	}

	private static boolean vitre(BlockState s) {
		return s.getBlock() instanceof StainedGlassPaneBlock || s.is(Blocks.GLASS_PANE) || s.is(Blocks.IRON_BARS)
			|| s.getBlock() instanceof TransparentBlock;
	}

	/** Du gros œuvre : ce dont on fait des murs, des toits et des sols. */
	private static boolean gros(BlockState s) {
		Block b = s.getBlock();
		if (MEUBLES.contains(b) || s.hasBlockEntity() || vitre(s)) {
			return false;
		}
		Matieres.Forme f = Matieres.forme(b);
		if (f != null) {
			return f != Matieres.Forme.MURET && f != Matieres.Forme.BARRIERE;
		}
		return s.isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
	}

	private static boolean paroi(BlockState s) {
		return gros(s) || vitre(s) || s.getBlock() instanceof DoorBlock;
	}

	private boolean gros(int i) {
		return i >= 0 && own[i] && gros(now[i]);
	}

	private boolean paroi(int i) {
		return i >= 0 && own[i] && paroi(now[i]);
	}

	// ------------------------------------------------------------------
	// Lire le plan
	// ------------------------------------------------------------------

	private Plan lirePlan() {
		int fy = pieds.getY();
		Plan rien = new Plan(false, 0, 0, 0, 0, new int[] {fy}, fy + 4, Blocks.STONE_BRICKS, Blocks.DEEPSLATE_TILES, Blocks.SPRUCE_PLANKS);
		// Les murs vus de dessus, à hauteur d'homme : le plus grand morceau d'un seul tenant, et le rectangle qui le contient.
		boolean[] vu = new boolean[w * l];
		for (int c = 0; c < vu.length; c++) {
			int x = min.getX() + c % w;
			int z = min.getZ() + c / w;
			vu[c] = paroi(index(x, fy, z)) || paroi(index(x, fy + 1, z));
		}
		int[] r = null;
		int best = 0;
		boolean[] done = new boolean[vu.length];
		for (int s = 0; s < vu.length; s++) {
			if (!vu[s] || done[s]) {
				continue;
			}
			int n = 0;
			int[] b = {w, l, -1, -1};
			ArrayDeque<Integer> todo = new ArrayDeque<>(List.of(s));
			done[s] = true;
			while (!todo.isEmpty()) {
				int c = todo.pop();
				int a = c % w;
				int d = c / w;
				n++;
				b[0] = Math.min(b[0], a);
				b[1] = Math.min(b[1], d);
				b[2] = Math.max(b[2], a);
				b[3] = Math.max(b[3], d);
				for (int k = 0; k < 9; k++) {
					int na = a + k % 3 - 1;
					int nd = d + k / 3 - 1;
					if (na >= 0 && nd >= 0 && na < w && nd < l && vu[nd * w + na] && !done[nd * w + na]) {
						done[nd * w + na] = true;
						todo.push(nd * w + na);
					}
				}
			}
			if (n > best) {
				best = n;
				r = b;
			}
		}
		if (r == null || r[2] - r[0] < 2 || r[3] - r[1] < 2) {
			return rien;
		}
		int x0 = min.getX() + r[0];
		int z0 = min.getZ() + r[1];
		int x1 = min.getX() + r[2];
		int z1 = min.getZ() + r[3];
		if (tour(x0, z0, x1, z1, fy) < 0.5 && tour(x0, z0, x1, z1, fy + 1) < 0.5) {
			return rien;
		}
		int haut = min.getY() + h;
		int toit = haut;
		int plein = -1;
		List<Integer> etages = new ArrayList<>(List.of(fy));
		for (int y = fy + 2; y < haut; y++) {
			boolean dalle = dedans(x0, z0, x1, z1, y) >= 0.5;
			if (tour(x0 - 1, z0 - 1, x1 + 1, z1 + 1, y) >= 0.5) {
				toit = y; // il déborde : c'est le toit
				break;
			}
			if (tour(x0, z0, x1, z1, y) < 0.4) {
				toit = plein >= y - 2 && plein > 0 ? plein : y; // un toit plat sans débord, ou des murs sans toit
				break;
			}
			if (dalle) {
				plein = y;
				etages.add(y + 1);
			}
		}
		int t = toit;
		etages.removeIf(e -> e > t);
		return new Plan(true, x0, z0, x1, z1, etages.stream().mapToInt(Integer::intValue).toArray(), toit,
			courant(x0, z0, x1, z1, fy, toit, true, Blocks.STONE_BRICKS), couverture(x0, z0, x1, z1, toit),
			courant(x0, z0, x1, z1, fy - 1, fy, false, Blocks.SPRUCE_PLANKS));
	}

	/** Quelle part du tour de ce rectangle est bâtie, à cette hauteur. */
	private double tour(int x0, int z0, int x1, int z1, int y) {
		int n = 0;
		int all = 0;
		for (int x = x0; x <= x1; x++) {
			for (int z = z0; z <= z1; z++) {
				if (x == x0 || x == x1 || z == z0 || z == z1) {
					all++;
					n += paroi(index(x, y, z)) ? 1 : 0;
				}
			}
		}
		return n / (double) all;
	}

	private double dedans(int x0, int z0, int x1, int z1, int y) {
		int n = 0;
		int all = 0;
		for (int x = x0 + 1; x < x1; x++) {
			for (int z = z0 + 1; z < z1; z++) {
				all++;
				n += gros(index(x, y, z)) ? 1 : 0;
			}
		}
		return all == 0 ? 0 : n / (double) all;
	}

	/** Le bloc plein le plus courant, sur les murs (hors des coins) ou dedans, entre ces hauteurs. */
	private Block courant(int x0, int z0, int x1, int z1, int y0, int y1, boolean murs, Block sinon) {
		Map<Block, Integer> n = new HashMap<>();
		for (int y = y0; y < y1; y++) {
			for (int x = x0; x <= x1; x++) {
				for (int z = z0; z <= z1; z++) {
					boolean bx = x == x0 || x == x1;
					boolean bz = z == z0 || z == z1;
					int i = index(x, y, z);
					if ((murs ? bx != bz : !bx && !bz) && gros(i)) {
						n.merge(now[i].getBlock(), 1, Integer::sum);
					}
				}
			}
		}
		return n.isEmpty() ? sinon : java.util.Collections.max(n.entrySet(), Map.Entry.comparingByValue()).getKey();
	}

	/** Le bloc plein de la matière la plus courante du toit. */
	private Block couverture(int x0, int z0, int x1, int z1, int toit) {
		Map<Block, Integer> n = new HashMap<>();
		for (int y = toit; y < min.getY() + h; y++) {
			for (int x = x0 - 1; x <= x1 + 1; x++) {
				for (int z = z0 - 1; z <= z1 + 1; z++) {
					int i = index(x, y, z);
					if (gros(i)) {
						Matieres.Matiere m = Matieres.matiere(now[i].getBlock());
						n.merge(m == null ? now[i].getBlock() : m.plein(), 1, Integer::sum);
					}
				}
			}
		}
		return n.isEmpty() ? Blocks.DEEPSLATE_TILES : java.util.Collections.max(n.entrySet(), Map.Entry.comparingByValue()).getKey();
	}

	// ------------------------------------------------------------------
	// Reconnaître les éléments
	// ------------------------------------------------------------------

	private void lireElements() {
		boolean[] objet = new boolean[now.length];
		Map<String, List<Integer>> parts = new LinkedHashMap<>();
		List<Integer> dessus = new ArrayList<>();
		for (int i = 0; i < now.length; i++) {
			if (!own[i]) {
				continue;
			}
			int x = x(i);
			int y = y(i);
			int z = z(i);
			boolean emprise = plan.dedans(x, z) || plan.surMur(x, z);
			boolean abri = plan.murs() && x >= plan.x0() - 2 && x <= plan.x1() + 2 && z >= plan.z0() - 2 && z <= plan.z1() + 2;
			boolean muret = Matieres.forme(now[i].getBlock()) == Matieres.Forme.MURET;
			if (now[i].getBlock() instanceof DoorBlock || vitre(now[i])) {
				continue; // plus bas, d'un seul tenant
			}
			if (abri && y >= plan.toit() && (gros(now[i]) || muret)) {
				dessus.add(i);
			} else if (!plan.murs() || !gros(now[i]) || !emprise) {
				objet[i] = true;
			} else if (y < pieds.getY()) {
				parts.computeIfAbsent("SOL 0", k -> new ArrayList<>()).add(i);
			} else if (plan.surMur(x, z)) {
				int n = plan.etage(y);
				if (plan.coin(x, z) && !Matieres.ensemble(now[i].getBlock(), plan.mur())) {
					parts.computeIfAbsent("POUTRE", k -> new ArrayList<>()).add(i);
				} else {
					Direction d = plan.dehors(x, z);
					parts.computeIfAbsent("MUR " + n + " " + (d != null ? d : z == plan.z0() ? Direction.NORTH : Direction.SOUTH),
						k -> new ArrayList<>()).add(i);
				}
			} else if (Arrays.stream(plan.etages()).anyMatch(e -> e - 1 == y)) {
				parts.computeIfAbsent("SOL " + (y + 1), k -> new ArrayList<>()).add(i);
			} else {
				objet[i] = true;
			}
		}
		trierLeToit(dessus, objet, parts);
		parts.forEach((k, v) -> ajoute(Genre.valueOf(k.split(" ")[0]), v));
		tenant(Genre.PORTE, i -> own[i] && now[i].getBlock() instanceof DoorBlock, (a, b) -> true);
		tenant(Genre.FENETRE, i -> own[i] && vitre(now[i]), (a, b) -> true);
		// Un objet : ce qui est empilé va ensemble (la lanterne et son poteau), et le même bloc côte à côte (deux tonneaux).
		tenant(Genre.OBJET, i -> objet[i], (a, b) -> x(a) == x(b) && z(a) == z(b) || now[a].getBlock() == now[b].getBlock());
	}

	/** Ce qui dépasse du toit d'une autre matière, et de deux blocs au plus, est une cheminée ; un pignon reste au toit. */
	private void trierLeToit(List<Integer> dessus, boolean[] objet, Map<String, List<Integer>> parts) {
		boolean[] autre = new boolean[now.length];
		for (int i : dessus) {
			Block b = now[i].getBlock();
			autre[i] = !Matieres.ensemble(b, plan.couverture());
		}
		boolean[] done = new boolean[now.length];
		for (int i : dessus) {
			if (!autre[i]) {
				parts.computeIfAbsent("TOIT", k -> new ArrayList<>()).add(i);
			} else if (!done[i]) {
				List<Integer> t = morceau(i, k -> autre[k], (a, b) -> true, done);
				int dx = t.stream().mapToInt(this::x).max().getAsInt() - t.stream().mapToInt(this::x).min().getAsInt();
				int dz = t.stream().mapToInt(this::z).max().getAsInt() - t.stream().mapToInt(this::z).min().getAsInt();
				if (dx < 2 && dz < 2) {
					t.forEach(k -> objet[k] = true);
				} else {
					parts.computeIfAbsent("TOIT", k -> new ArrayList<>()).addAll(t);
				}
			}
		}
	}

	private void ajoute(Genre g, Collection<Integer> cases) {
		int id = elements.size();
		int[] c = cases.stream().mapToInt(Integer::intValue).toArray();
		for (int i : c) {
			rang[i] = id;
		}
		elements.add(new Element(id, g, c));
	}

	private void tenant(Genre g, java.util.function.IntPredicate dans, java.util.function.BiPredicate<Integer, Integer> lie) {
		boolean[] done = new boolean[now.length];
		for (int i = 0; i < now.length; i++) {
			if (dans.test(i) && !done[i]) {
				ajoute(g, morceau(i, dans, lie, done));
			}
		}
	}

	private List<Integer> morceau(int from, java.util.function.IntPredicate dans, java.util.function.BiPredicate<Integer, Integer> lie,
			boolean[] done) {
		List<Integer> out = new ArrayList<>();
		ArrayDeque<Integer> todo = new ArrayDeque<>(List.of(from));
		done[from] = true;
		while (!todo.isEmpty()) {
			int i = todo.pop();
			out.add(i);
			for (Direction d : Direction.values()) {
				int n = index(x(i) + d.getStepX(), y(i) + d.getStepY(), z(i) + d.getStepZ());
				if (n >= 0 && !done[n] && dans.test(n) && lie.test(i, n)) {
					done[n] = true;
					todo.push(n);
				}
			}
		}
		return out;
	}

	// ------------------------------------------------------------------
	// Les gestes
	// ------------------------------------------------------------------

	private Element requis(BlockPos p) {
		Element e = element(p);
		if (e == null) {
			throw new GameException("Cet élément n'est plus là.");
		}
		return e;
	}

	private BlockState monde(BlockPos p) {
		int i = index(p);
		return i < 0 ? Blocks.BEDROCK.defaultBlockState() : now[i];
	}

	/** Ajoute cette pièce. */
	public Map<BlockPos, BlockState> ajouter(Piece piece, BlockPos vise, Direction face, int quarts) {
		Piece.Pose pose = piece.pose(plan, vise, face, quarts, this::monde);
		if (!pose.bonne()) {
			throw new GameException(pose.refus());
		}
		Map<BlockPos, BlockState> out = new LinkedHashMap<>();
		if (piece.estToit()) {
			elements.stream().filter(e -> e.genre() == Genre.TOIT).forEach(e -> vider(e, out));
		}
		out.putAll(pose.blocs());
		return dansLaZone(out);
	}

	private Map<BlockPos, BlockState> dansLaZone(Map<BlockPos, BlockState> out) {
		if (out.keySet().stream().anyMatch(p -> index(p) < 0)) {
			throw new GameException("Trop loin ou trop haut pour ce bâtiment.");
		}
		return out;
	}

	private void vider(Element e, Map<BlockPos, BlockState> out) {
		for (int i : e.cases()) {
			out.put(pos(i), sol[i]);
		}
	}

	/** Retire l'élément qui est là. Le mur se referme derrière une porte ou une fenêtre ; le toit, derrière une cheminée. */
	public Map<BlockPos, BlockState> retirer(BlockPos p) {
		Element e = requis(p);
		if (e.genre() == Genre.SOL) {
			throw new GameException("Le sol ne se retire pas ; il peut changer de matière.");
		}
		Map<BlockPos, BlockState> out = new LinkedHashMap<>();
		vider(e, out);
		if (e.genre() == Genre.PORTE || e.genre() == Genre.FENETRE) {
			for (int i : e.cases()) {
				if (plan.surMur(x(i), z(i))) {
					out.put(pos(i), plan.mur().defaultBlockState());
				}
			}
		} else if (e.genre() == Genre.MUR) {
			// Ses fenêtres et ses portes partent avec lui.
			Direction d = plan.dehors(x(e.cases()[0]), z(e.cases()[0]));
			for (int k = 0; d == null && k < e.cases().length; k++) {
				d = plan.dehors(x(e.cases()[k]), z(e.cases()[k]));
			}
			int etage = plan.etage(y(e.cases()[0]));
			for (Element o : elements) {
				int i = o.cases()[0];
				if ((o.genre() == Genre.PORTE || o.genre() == Genre.FENETRE) && d != null && plan.dehors(x(i), z(i)) == d
					&& plan.etage(y(i)) == etage) {
					vider(o, out);
				}
			}
		} else if (e.genre() == Genre.OBJET && plan.murs()) {
			for (int i : e.cases()) {
				int n = 0;
				for (Direction d : Direction.Plane.HORIZONTAL) {
					Element o = element(pos(i).relative(d));
					n += o != null && o.genre() == Genre.TOIT ? 1 : 0;
				}
				if (n >= 3) {
					out.put(pos(i), plan.couverture().defaultBlockState());
				}
			}
		}
		return out;
	}

	/**
	 * Porte l'élément qui est en de jusqu'en a, tourné de quarts autour de cette case. Une porte ou une fenêtre va dans un
	 * mur ; le reste, là où il y a la place.
	 */
	public Map<BlockPos, BlockState> deplacer(BlockPos de, BlockPos a, int quarts) {
		Element e = requis(de);
		if (e.genre() != Genre.PORTE && e.genre() != Genre.FENETRE && e.genre() != Genre.OBJET) {
			throw new GameException("Cela ne se déplace pas.");
		}
		Map<BlockPos, BlockState> out = retirer(de);
		Map<BlockPos, BlockState> pose = porte(e.cases(), de, a, quarts);
		boolean ouverture = e.genre() != Genre.OBJET;
		for (BlockPos p : pose.keySet()) {
			BlockState la = out.getOrDefault(p, monde(p));
			boolean mur = plan.dehors(p.getX(), p.getZ()) != null && paroi(la);
			if (ouverture ? !mur : !Piece.libre(la)) {
				throw new GameException(ouverture ? "Vise un mur" : "Pas la place ici");
			}
		}
		out.putAll(pose);
		return dansLaZone(out);
	}

	private Map<BlockPos, BlockState> porte(int[] cases, BlockPos de, BlockPos a, int quarts) {
		Rotation r = Rotation.values()[quarts & 3];
		Map<BlockPos, BlockState> out = new LinkedHashMap<>();
		for (int i : cases) {
			out.put(a.offset(pos(i).subtract(de).rotate(r)), now[i].rotate(r));
		}
		return out;
	}

	/** Refait en cette matière l'élément qui est là, ou tous ceux de sa sorte. Seul change ce qui était fait comme le bloc visé. */
	public Map<BlockPos, BlockState> matiere(BlockPos p, Block choix, boolean tous) {
		Element e = requis(p);
		Block avant = now[index(p)].getBlock();
		if (!Matieres.choix(avant).contains(choix)) {
			throw new GameException("Cet élément ne se fait pas en cette matière.");
		}
		Map<BlockPos, BlockState> out = new LinkedHashMap<>();
		for (Element o : elements) {
			if (o != e && !(tous && o.genre() == e.genre())) {
				continue;
			}
			for (int i : o.cases()) {
				if (Matieres.ensemble(now[i].getBlock(), avant)) {
					out.put(pos(i), Matieres.change(now[i], choix));
				}
			}
		}
		return out;
	}

	// ------------------------------------------------------------------
	// Agrandir
	// ------------------------------------------------------------------

	/** Les cases du bâtiment, son air compris (l'intérieur, sous le toit) : ce qui bouge avec lui. */
	private boolean[] volume() {
		boolean[] out = own.clone();
		for (int c = 0; c < w * l; c++) {
			boolean couvert = false;
			for (int y = h - 1; y >= 0; y--) {
				int i = y * w * l + c;
				couvert |= own[i];
				out[i] |= couvert && now[i].isAir();
			}
		}
		return out;
	}

	private void requisMurs() {
		if (!plan.murs()) {
			throw new GameException("Il faut d'abord des murs.");
		}
	}

	/** Élargit (ou resserre) d'un bloc, d'est en ouest ou du nord au sud ; les murs, le toit et les meubles suivent. */
	public Map<BlockPos, BlockState> elargir(boolean estOuest, boolean plus) {
		requisMurs();
		int a0 = estOuest ? plan.x0() : plan.z0();
		int a1 = estOuest ? plan.x1() : plan.z1();
		int milieu = estOuest ? pieds.getX() : pieds.getZ();
		if (plus ? a1 - a0 + 1 >= COTE_MAX : a1 - a0 + 1 <= COTE_MIN) {
			throw new GameException(plus ? "C'est la plus grande taille." : "C'est la plus petite taille.");
		}
		// On agrandit le côté le plus court, pour que la maison reste centrée sur sa place.
		boolean loin = plus == (a1 - milieu <= milieu - a0);
		int coupe = 0;
		int prix = Integer.MAX_VALUE;
		for (int c = a0 + 1; c < a1; c++) {
			if (loin ? c <= milieu : c >= milieu) {
				continue;
			}
			int n = Math.abs(c - (loin ? milieu + 1 : milieu - 1));
			for (int i = 0; i < now.length; i++) {
				if (own[i] && (estOuest ? x(i) : z(i)) == c && y(i) >= pieds.getY() && y(i) < plan.toit() && !gros(now[i])) {
					n += 10;
				}
			}
			if (n < prix) {
				prix = n;
				coupe = c;
			}
		}
		if (prix == Integer.MAX_VALUE) {
			throw new GameException("Pas moyen de la couper là.");
		}
		int faite = (a0 + a1) / 2;
		boolean[] vol = volume();
		BlockState[] neuf = sol.clone();
		for (int i = 0; i < now.length; i++) {
			if (!vol[i]) {
				continue;
			}
			int c = estOuest ? x(i) : z(i);
			// Le toit s'allonge par son milieu : il garde sa forme.
			int ou = y(i) >= plan.toit() ? loin ? Math.max(faite, milieu) : Math.min(faite, milieu) : coupe;
			boolean bouge = loin ? c > ou : c < ou;
			int pas = loin == plus ? 1 : -1;
			if (!plus && c == ou) {
				continue;
			}
			pose(neuf, i, estOuest, bouge ? pas : 0);
			if (plus && c == ou) {
				pose(neuf, i, estOuest, pas);
			}
		}
		return ecart(neuf);
	}

	private void pose(BlockState[] neuf, int i, boolean estOuest, int pas) {
		int to = index(x(i) + (estOuest ? pas : 0), y(i), z(i) + (estOuest ? 0 : pas));
		if (to < 0) {
			throw new GameException("Plus de place de ce côté.");
		}
		neuf[to] = now[i];
	}

	/** Ajoute un étage sous le toit, pareil au dernier, avec son plancher et son échelle ; ou retire le dernier. */
	public Map<BlockPos, BlockState> etage(boolean plus) {
		requisMurs();
		int n = plan.etages().length;
		if (plus ? n >= ETAGES_MAX : n < 2) {
			throw new GameException(plus ? "C'est le plus haut." : "Il n'y a qu'un étage.");
		}
		boolean[] vol = volume();
		BlockState[] neuf = sol.clone();
		int bas = plan.etages()[n - 1];
		int toit = plan.toit();
		int haut = toit - bas + 1;
		for (int i = 0; i < now.length; i++) {
			if (!vol[i] || !plus && y(i) >= bas - 1 && y(i) < toit) {
				continue;
			}
			int to = y(i) < toit ? i : index(x(i), y(i) + (plus ? haut : -haut), z(i));
			if (to < 0) {
				throw new GameException("C'est trop haut.");
			}
			neuf[to] = now[i];
		}
		BlockState air = Blocks.AIR.defaultBlockState();
		if (!plus) {
			// L'échelle qui y montait n'a plus lieu d'être.
			for (int i = 0; i < neuf.length; i++) {
				if (y(i) < bas - 1 && y(i) >= (n > 2 ? plan.etages()[n - 2] : pieds.getY()) && neuf[i].is(Blocks.LADDER)) {
					neuf[i] = air;
				}
			}
			return ecart(neuf);
		}
		for (int x = plan.x0(); x <= plan.x1(); x++) {
			for (int z = plan.z0(); z <= plan.z1(); z++) {
				boolean mur = plan.surMur(x, z);
				BlockState pied = now[index(x, bas, z)];
				neuf[index(x, toit, z)] = !mur ? plan.plancher().defaultBlockState() : plan.coin(x, z) && gros(pied) ? pied
					: plan.mur().defaultBlockState();
				for (int y = bas; y < toit; y++) {
					BlockState s = now[index(x, y, z)];
					// Pas de porte qui donne dans le vide, ni de côté ouvert : un mur.
					neuf[index(x, y + haut, z)] = !mur ? air : gros(s) || vitre(s) ? s : plan.mur().defaultBlockState();
				}
			}
		}
		echelle(neuf, bas, toit);
		return ecart(neuf);
	}

	/** Une échelle dans un coin libre, de cet étage au suivant, et la trappe qu'il lui faut dans le plancher. */
	private void echelle(BlockState[] neuf, int bas, int plancher) {
		int[] xs = {plan.x0() + 1, plan.x1() - 1};
		int[] zs = {plan.z1() - 1, plan.z0() + 1};
		for (int z : zs) {
			for (int x : xs) {
				Direction mur = z == plan.z0() + 1 ? Direction.NORTH : Direction.SOUTH;
				boolean libre = true;
				for (int y = bas; y < plancher; y++) {
					libre &= neuf[index(x, y, z)].isAir() && gros(neuf[index(x, y, z + mur.getStepZ())]);
				}
				if (libre) {
					for (int y = bas; y <= plancher; y++) {
						neuf[index(x, y, z)] = Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, mur.getOpposite());
					}
					return;
				}
			}
		}
	}

	/** Ce qu'il faut changer pour que la zone devienne celle-ci. */
	private Map<BlockPos, BlockState> ecart(BlockState[] neuf) {
		Map<BlockPos, BlockState> out = new LinkedHashMap<>();
		for (int i = 0; i < neuf.length; i++) {
			if (neuf[i] != now[i] && !(connects(now[i]) && neuf[i].is(now[i].getBlock()))) {
				out.put(pos(i), neuf[i]);
			}
		}
		return out;
	}

	/** Le bloc qui dit le mieux ce qu'est un objet : le plus courant, le plus haut à égalité. */
	public Block montre(Element e) {
		Map<Block, Integer> n = new LinkedHashMap<>();
		for (int k = e.cases().length - 1; k >= 0; k--) {
			BlockState s = now[e.cases()[k]];
			if (!(s.getBlock() instanceof DoorBlock) || s.getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER) {
				n.merge(s.getBlock(), 1, Integer::sum);
			}
		}
		return n.isEmpty() ? now[e.cases()[0]].getBlock() : java.util.Collections.max(n.entrySet(), Map.Entry.comparingByValue()).getKey();
	}
}
