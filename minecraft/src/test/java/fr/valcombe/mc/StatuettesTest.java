package fr.valcombe.mc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import fr.valcombe.rules.Role;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;

/** Les statuettes : chaque rôle intégré a ses trois modèles, et le présentoir tient sur son mur quel que soit le script. */
class StatuettesTest {
	private static final Path ASSETS = Path.of("src/client/resources/assets/valcombe");
	private static final Statuettes.Wall WALL = new Statuettes.Wall(0.5, 66, -11, 17, 2.8);

	@Test
	void chaqueRoleIntegreASaStatuette() {
		for (Role r : Role.values()) {
			if (r.custom()) {
				assertNull(Statuettes.model(r), "un rôle créé garde son jeton");
				continue;
			}
			String m = Statuettes.model(r);
			assertTrue(Files.exists(ASSETS.resolve("items/" + m + ".json")), "objet manquant : " + m);
			for (String level : List.of("", "_loin", "_petit")) {
				assertTrue(Files.exists(ASSETS.resolve("models/item/" + m + level + ".json")), "modèle manquant : " + m + level);
			}
		}
	}

	@Test
	void lePresentoirTientSurLeMur() {
		for (int n = 1; n <= 70; n++) {
			Statuettes.Layout l = Statuettes.layout(n, WALL.width(), WALL.height());
			assertTrue(l.rows() * l.perRow() >= n, n + " rôles : une place chacun");
			assertTrue(l.perRow() * l.spacing() <= WALL.width() + 1e-6, n + " rôles : trop large");
			assertTrue(l.rows() * l.scale() * Statuettes.HEIGHT < WALL.height(), n + " rôles : trop haut");
			assertTrue(l.scale() * Statuettes.WIDTH <= l.spacing() + 1e-6, n + " rôles : les statuettes se touchent");
			assertTrue(l.scale() > 0.25, n + " rôles : statuettes trop petites (" + l.scale() + ")");
		}
	}

	@Test
	void lesEffetsReduitsGardentLesJetons() {
		List<Role> roles = List.of(Role.GOULE, Role.TEMPLIER, Role.FLEURISTE);
		List<String> full = Statuettes.wall(roles, WALL, "Tags:[\"t\"]", true);
		List<String> reduced = Statuettes.wall(roles, WALL, "Tags:[\"t\"]", false);
		assertEquals(3, full.stream().filter(c -> c.contains("valcombe:figurine_")).count());
		assertEquals(0, reduced.stream().filter(c -> c.contains("valcombe:figurine_")).count());
		assertEquals(3, reduced.stream().filter(c -> c.contains("valcombe:jeton_")).count());
		assertTrue(Statuettes.wall(List.of(), WALL, "Tags:[\"t\"]", true).isEmpty());
	}

	/** Le personnage joueur : son skin (complet, et sans le cube de la tête), sa tête sculptée et ce que tiennent ses mains. */
	@Test
	void chaqueRoleIntegreASonPersonnage() {
		for (Role r : Role.values()) {
			if (r.custom()) {
				continue;
			}
			String name = r.name().toLowerCase(java.util.Locale.ROOT);
			for (String skin : List.of(name, name + "_corps")) {
				assertTrue(Files.exists(ASSETS.resolve("textures/entity/role/" + skin + ".png")), "skin manquant : " + skin);
			}
			for (String part : List.of("tete", "droite", "gauche")) {
				String m = "personnage_" + name + "_" + part;
				boolean item = Files.exists(ASSETS.resolve("items/" + m + ".json"));
				assertTrue(item || !part.equals("tete"), "tête manquante : " + m);
				for (String level : List.of("", "_loin")) {
					assertEquals(item, Files.exists(ASSETS.resolve("models/item/" + m + level + ".json")), "objet et modèle dépareillés : " + m + level);
				}
			}
		}
	}
}
