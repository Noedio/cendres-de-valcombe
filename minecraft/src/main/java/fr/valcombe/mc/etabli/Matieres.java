package fr.valcombe.mc.etabli;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

/**
 * En quoi est fait un élément, et en quoi il pourrait l'être : une matière a son bloc plein, son escalier, sa dalle, son
 * muret, sa barrière ; une porte peut changer de bois, un tapis de couleur. Les noms sont ceux de Minecraft : un bloc que
 * cette version n'a pas est simplement laissé de côté.
 */
public final class Matieres {
	/** La forme d'un bloc dans sa matière. */
	public enum Forme {
		PLEIN, ESCALIER, DALLE, MURET, BARRIERE
	}

	/** Une matière : le bloc plein, puis ses autres formes (null : elle ne l'a pas). */
	public record Matiere(Block plein, Block escalier, Block dalle, Block muret, Block barriere) {
		public Block forme(Forme f) {
			return switch (f) {
				case PLEIN -> plein;
				case ESCALIER -> escalier;
				case DALLE -> dalle;
				// Un bois n'a pas de muret, une pierre pas de barrière : l'un vaut l'autre.
				case MURET -> muret != null ? muret : barriere;
				case BARRIERE -> barriere != null ? barriere : muret;
			};
		}
	}

	private record Place(Matiere matiere, Forme forme) {
	}

	private static final List<String> BOIS = List.of("oak", "spruce", "birch", "dark_oak", "acacia", "jungle", "mangrove", "cherry");
	/** Bloc plein, et racine du nom de ses autres formes. */
	private static final String[][] PIERRES = {{"stone_bricks", "stone_brick"}, {"cobblestone", "cobblestone"},
		{"mossy_cobblestone", "mossy_cobblestone"}, {"deepslate_bricks", "deepslate_brick"}, {"deepslate_tiles", "deepslate_tile"},
		{"polished_blackstone_bricks", "polished_blackstone_brick"}, {"tuff_bricks", "tuff_brick"}, {"bricks", "brick"},
		{"mud_bricks", "mud_brick"}, {"sandstone", "sandstone"}, {"smooth_sandstone", "smooth_sandstone"}, {"cut_sandstone", "cut_sandstone"},
		{"red_sandstone", "red_sandstone"}, {"polished_andesite", "polished_andesite"}, {"polished_diorite", "polished_diorite"},
		{"polished_granite", "polished_granite"}, {"quartz_block", "quartz"}, {"prismarine_bricks", "prismarine_brick"},
		{"dark_prismarine", "dark_prismarine"}, {"cut_copper", "cut_copper"}, {"oxidized_cut_copper", "oxidized_cut_copper"},
		{"calcite", "calcite"}, {"white_terracotta", "white_terracotta"}, {"terracotta", "terracotta"}, {"white_concrete", "white_concrete"}};
	private static final List<String> COULEURS = List.of("white", "light_gray", "gray", "black", "brown", "red", "orange", "yellow", "lime",
		"green", "cyan", "light_blue", "blue", "purple", "magenta", "pink");
	/** Ce qui existe en seize couleurs. */
	private static final List<String> COLORES = List.of("wool", "carpet", "bed", "banner", "wall_banner", "stained_glass_pane", "stained_glass",
		"candle", "glazed_terracotta");

	private static List<Matiere> toutes;
	private static final Map<Block, Place> PLACES = new HashMap<>();
	private static final Map<Block, List<Block>> SORTES = new HashMap<>();

	private Matieres() {
	}

	/** Ce bloc par son nom, ou null si cette version ne l'a pas. */
	public static Block bloc(String nom) {
		return nom == null ? null : BuiltInRegistries.BLOCK.getOptional(Identifier.parse(nom)).orElse(null);
	}

	public static String nom(Block b) {
		return BuiltInRegistries.BLOCK.getKey(b).toString();
	}

	private static synchronized void charge() {
		if (toutes != null) {
			return;
		}
		List<Matiere> out = new ArrayList<>();
		for (String b : BOIS) {
			ajoute(out, b + "_planks", b);
		}
		for (String[] p : PIERRES) {
			ajoute(out, p[0], p[1]);
		}
		List<String> buches = new ArrayList<>();
		BOIS.forEach(b -> {
			buches.add(b + "_log");
			buches.add("stripped_" + b + "_log");
		});
		for (String b : buches) {
			ajoute(out, b, b);
		}
		sorte(BOIS.stream().map(b -> b + "_door").toList());
		sorte(BOIS.stream().map(b -> b + "_trapdoor").toList());
		sorte(BOIS.stream().map(b -> b + "_leaves").toList());
		sorte(BOIS.stream().map(b -> b + "_pressure_plate").toList());
		sorte(List.of("lantern", "soul_lantern"));
		sorte(List.of("wall_torch", "soul_wall_torch"));
		sorte(List.of("torch", "soul_torch"));
		sorte(List.of("campfire", "soul_campfire"));
		sorte(List.of("potted_fern", "potted_azalea_bush", "potted_red_tulip", "potted_dandelion", "potted_poppy", "potted_blue_orchid",
			"potted_cornflower", "potted_oxeye_daisy"));
		for (String c : COLORES) {
			List<String> noms = new ArrayList<>();
			if (c.startsWith("stained_glass")) {
				noms.add(c.substring("stained_".length())); // la vitre claire
			}
			COULEURS.forEach(k -> noms.add(k + "_" + c));
			sorte(noms);
		}
		toutes = out;
	}

	private static void ajoute(List<Matiere> out, String plein, String racine) {
		Block b = bloc(plein);
		if (b == null) {
			return;
		}
		Matiere m = new Matiere(b, bloc(racine + "_stairs"), bloc(racine + "_slab"), bloc(racine + "_wall"), bloc(racine + "_fence"));
		out.add(m);
		place(b, m, Forme.PLEIN);
		place(m.escalier(), m, Forme.ESCALIER);
		place(m.dalle(), m, Forme.DALLE);
		place(m.muret(), m, Forme.MURET);
		place(m.barriere(), m, Forme.BARRIERE);
	}

	private static void place(Block b, Matiere m, Forme f) {
		if (b != null) {
			PLACES.putIfAbsent(b, new Place(m, f));
		}
	}

	private static void sorte(List<String> noms) {
		List<Block> blocs = noms.stream().map(Matieres::bloc).filter(java.util.Objects::nonNull).toList();
		blocs.forEach(b -> SORTES.putIfAbsent(b, blocs));
	}

	/** La matière de ce bloc, ou null s'il n'en a pas (un meuble, une plante). */
	public static Matiere matiere(Block b) {
		charge();
		Place p = PLACES.get(b);
		return p == null ? null : p.matiere();
	}

	public static Forme forme(Block b) {
		charge();
		Place p = PLACES.get(b);
		return p == null ? null : p.forme();
	}

	/** Deux blocs qu'on change ensemble : la même matière (les dalles d'un toit suivent ses escaliers), ou le même bloc. */
	public static boolean ensemble(Block a, Block b) {
		Matiere m = matiere(a);
		return a == b || m != null && m == matiere(b);
	}

	/** Ce que ce bloc pourrait devenir, lui compris ; vide si rien ne lui ressemble. */
	public static List<Block> choix(Block b) {
		charge();
		Place p = PLACES.get(b);
		if (p == null) {
			return SORTES.getOrDefault(b, List.of());
		}
		Set<Block> out = new LinkedHashSet<>();
		for (Matiere m : toutes) {
			if (m.forme(p.forme()) != null) {
				out.add(m.plein());
			}
		}
		return List.copyOf(out);
	}

	/** Ce bloc dans cette matière (l'un de ses choix), du même côté et de la même forme ; inchangé si elle n'a pas sa forme. */
	public static BlockState change(BlockState s, Block choix) {
		charge();
		Place p = PLACES.get(s.getBlock());
		Block b = choix;
		if (p != null) {
			Matiere m = matiere(choix);
			b = m == null ? null : m.forme(p.forme());
		}
		return b == null ? s : comme(s, b);
	}

	/** Ce bloc avec toutes les propriétés de l'autre qu'il connaît (côté, moitié, axe…). */
	public static BlockState comme(BlockState s, Block b) {
		BlockState out = b.defaultBlockState();
		for (Property<?> p : s.getProperties()) {
			out = copie(s, out, p);
		}
		return out;
	}

	private static <T extends Comparable<T>> BlockState copie(BlockState from, BlockState to, Property<T> p) {
		return to.hasProperty(p) ? to.setValue(p, from.getValue(p)) : to;
	}

	/** La matière de ce bloc si elle sait faire un toit (escaliers et dalles), sinon des tuiles d'ardoise. */
	static Matiere toiture(Block b) {
		Matiere m = b == null ? null : matiere(b);
		return m != null && m.escalier() != null && m.dalle() != null ? m : matiere(Blocks.DEEPSLATE_TILES);
	}
}
