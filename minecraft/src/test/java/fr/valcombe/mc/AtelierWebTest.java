package fr.valcombe.mc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;

/**
 * L'Atelier web aligné sur les parcours en jeu : adresses des vignettes, envoi d'une carte possible partie par partie
 * (une partie en cours dans la partie principale ne bloque plus l'envoi à une partie d'essai), vignettes servies
 * par le producteur du jeu, et la page elle-même (onglets dans l'ordre de l'Atelier en jeu, routes connues du serveur,
 * textes sans tiret long).
 */
class AtelierWebTest {
	@Test
	void adresseDesVignettes() {
		Atelier.Thumb c = Atelier.thumb("vignette/carte/port-aux-brumes.png");
		assertNotNull(c);
		assertEquals("carte", c.kind());
		assertEquals("carte:port-aux-brumes", c.key());
		assertEquals("port-aux-brumes", c.id());
		Atelier.Thumb s = Atelier.thumb("vignette/structure/maison_gothique-2.png");
		assertNotNull(s);
		assertEquals("structure", s.kind());
		assertEquals("maison_gothique-2", s.id());
		// Rien d'autre : sorte inconnue, extension, chemin qui remonte, majuscules, vide, autre route de l'API.
		for (String bad : new String[] {"vignette/role/x.png", "vignette/carte/port.jpg", "vignette/carte/../secret.png",
			"vignette/carte/Port.png", "vignette/carte/.png", "vignette/carte.png", "vignette/carte/a/b.png", "donnees", "", null}) {
			assertNull(Atelier.thumb(bad), bad);
		}
	}

	@Test
	void chaquePartieASonPropreEtatDEnvoi() {
		// Le défaut de l'ancienne page : une partie en cours dans la partie principale grisait l'envoi à toutes les parties.
		String main = Atelier.sendBlocker("Partie principale", true, null, false);
		String trial = Atelier.sendBlocker("Essai du soir", false, null, false);
		assertNotNull(main);
		assertTrue(main.contains("« Partie principale »") && main.contains("entre deux parties"), main);
		assertNull(trial, "une partie d'essai au salon reçoit une carte même si la principale joue");
		String sending = Atelier.sendBlocker("Essai du soir", false, "la carte « Port »", true);
		assertTrue(sending.contains("reçoit déjà la carte « Port »"), sending);
		String busy = Atelier.sendBlocker("Essai du soir", false, null, true);
		assertTrue(busy.contains("chantier"), busy);
	}

	@Test
	void sansVignettesInstalleesRienNEstServi() {
		// Hors d'un serveur (Vignettes.install n'a pas eu lieu), la page reçoit un refus, jamais une image inventée.
		assertNull(Vignettes.job("carte:port"));
		assertNull(Vignettes.job("structure:puits"));
		// Seules les cartes et les structures se demandent depuis la page (pas les parties ni les villages).
		assertNull(Vignettes.job("partie:hub"));
		assertNull(Vignettes.job(null));
	}

	private static String page() throws IOException {
		try (InputStream in = AtelierWebTest.class.getResourceAsStream("/valcombe/atelier.html")) {
			assertNotNull(in, "page de l'Atelier dans le mod");
			return new String(in.readAllBytes(), StandardCharsets.UTF_8);
		}
	}

	@Test
	void lesOngletsSuiventLAtelierEnJeu() throws IOException {
		String html = page();
		// Même vocabulaire et même ordre que l'Atelier en jeu : Cartes, Structures, Parties, Rôles et scénarios.
		Matcher m = Pattern.compile("<button data-tab=\"([a-z]+)\"").matcher(html);
		StringBuilder tabs = new StringBuilder();
		while (m.find()) {
			tabs.append(m.group(1)).append(' ');
		}
		assertEquals("cartes structures parties rs ", tabs.toString());
		assertTrue(html.contains("Rôles <span class=\"long\">et scénarios</span>"));
		// Pas d'éditeur de blocs ni de plan dans le navigateur : les cartes et les structures se bâtissent en jeu.
		for (String gone : List.of("planView", "carte/repere", "structure/poser", "\"construction\"", "edition/annuler")) {
			assertFalse(html.contains(gone), "reste de l'ancienne page : " + gone);
		}
		// Ni tiret long ni demi-cadratin dans les textes.
		assertFalse(html.contains("—") || html.contains("–"), "tiret long dans la page");
	}

	@Test
	void chaqueRouteDeLaPageExisteCoteServeur() throws IOException {
		String html = page();
		String server;
		try (InputStream in = java.nio.file.Files.newInputStream(java.nio.file.Path.of("src/main/java/fr/valcombe/mc/Atelier.java"))) {
			server = new String(in.readAllBytes(), StandardCharsets.UTF_8);
		}
		// Les actions que la page appelle (api("…") et act("…")) sont toutes des cas du serveur.
		Matcher m = Pattern.compile("(?:api|act)\\(\"([a-z/]+)\"").matcher(html);
		int n = 0;
		while (m.find()) {
			String route = m.group(1);
			if (route.equals("vignette/")) {
				continue;
			}
			n++;
			assertTrue(server.contains("case \"" + route + "\""), "route inconnue du serveur : " + route);
		}
		assertTrue(n >= 25, "routes trouvées dans la page : " + n);
	}

	@Test
	void laFicheEnCoursEstVerifieeSansEtreEnregistree() {
		fr.valcombe.rules.RoleDef d = new fr.valcombe.rules.RoleDef();
		d.id = "garde";
		d.nom = "Le Garde";
		d.texte = "Chaque nuit, désigne un joueur.";
		d.pouvoir.type = "protection";
		com.google.gson.JsonObject r = Atelier.parse(Atelier.checkRole(d));
		assertTrue(r.get("probleme").getAsString().contains("se réveille"), r.toString());
		assertEquals("chapelain", r.get("costume").getAsString());
		d.autresNuits = "fin";
		assertFalse(Atelier.parse(Atelier.checkRole(d)).has("probleme"), "une fiche jouable n'a pas de problème");
		assertNull(fr.valcombe.rules.Role.parse("garde"), "rien n'est enregistré");

		fr.valcombe.session.ScenarioDef s = new fr.valcombe.session.ScenarioDef();
		s.id = "essai";
		s.nom = "Essai";
		assertTrue(Atelier.parse(Atelier.checkScenario(s)).get("probleme").getAsString().contains("ajoutez des rôles"));
		s.roles = new java.util.ArrayList<>(fr.valcombe.rules.Role.classic().stream().map(x -> x.name().toLowerCase()).toList());
		com.google.gson.JsonObject ok = Atelier.parse(Atelier.checkScenario(s));
		assertFalse(ok.has("probleme"), ok.toString());
		assertTrue(ok.getAsJsonArray("joueurs").size() >= 5, ok.toString());
	}

	/** Chaque costume que la page propose a son image, dans les ressources du jar que le serveur sert. */
	@Test
	void chaqueCostumeASonImage() {
		for (fr.valcombe.rules.Role r : fr.valcombe.rules.Role.values()) {
			if (!r.custom()) {
				assertTrue(java.nio.file.Files.exists(java.nio.file.Path.of("src/client/resources/assets/valcombe/textures/entity/role",
					r.costume() + ".png")), "costume de " + r.name());
			}
		}
	}

	/**
	 * Le logo et les emblèmes de la page viennent des ressources communes du mod : un serveur les sert, qu'il soit lancé
	 * avec le jar publié ou en développement (runServer n'a pas les ressources du client sur son chemin). Chaque emblème
	 * nommé dans la page, et celui de chaque rôle, est là.
	 */
	@Test
	void lesEmblemesDeLaPageSontDansLesRessourcesCommunes() throws IOException {
		java.nio.file.Path common = java.nio.file.Path.of("src/main/resources/assets/valcombe/textures/gui/roles");
		Matcher m = Pattern.compile("/atelier/embleme/([a-z_0-9]+)\\.png").matcher(page());
		int n = 0;
		while (m.find()) {
			n++;
			assertTrue(java.nio.file.Files.exists(common.resolve(m.group(1) + ".png")), "emblème absent des ressources communes : " + m.group(1));
		}
		assertTrue(n >= 2, "emblèmes nommés dans la page (logo compris) : " + n);
		for (fr.valcombe.rules.Role r : fr.valcombe.rules.Role.all()) {
			assertTrue(java.nio.file.Files.exists(common.resolve(r.icon + ".png")), "emblème du rôle " + r.name() + " : " + r.icon);
		}
		assertFalse(java.nio.file.Files.exists(java.nio.file.Path.of("src/client/resources/assets/valcombe/textures/gui/roles")),
			"les emblèmes ne sont plus en double dans les ressources du client");
	}

	/** La vignette d'une structure se fond dans son cadre : le cadre prolonge la scène peinte par le serveur. */
	@Test
	void leCadreDUneStructureProlongeSaScene() throws IOException {
		String html = page();
		assertTrue(html.contains(".thumb.structure { background: radial-gradient(ellipse 46.875% 75% at 50% 42%, #4a3e4c, #1e1820); }"),
			"dégradé du cadre 16:10 accordé à Vignettes.isometric");
		String server = java.nio.file.Files.readString(java.nio.file.Path.of("src/main/java/fr/valcombe/mc/Vignettes.java"));
		assertTrue(server.contains("new Color[] {new Color(0x4A3E4C), new Color(0x1E1820)}") && server.contains("SIZE * 0.42f, SIZE * 0.75f"),
			"la scène des vignettes de structure n'a pas changé (sinon, accorder le cadre de la page web)");
	}

	/** Une entrée de palette à l'ancien format (« Name », « Properties ») est lue au format de cette version. */
	@Test
	void anciennePaletteLueAuFormatActuel() {
		net.minecraft.nbt.CompoundTag old = new net.minecraft.nbt.CompoundTag();
		old.putString("Name", "minecraft:oak_log");
		net.minecraft.nbt.CompoundTag props = new net.minecraft.nbt.CompoundTag();
		props.putString("axis", "y");
		old.put("Properties", props);
		net.minecraft.nbt.CompoundTag now = Clip.paletteEntry(old);
		assertEquals("minecraft:oak_log", now.getStringOr("id", ""));
		assertEquals("y", now.getCompoundOrEmpty("properties").getStringOr("axis", ""));
		assertFalse(now.contains("Name") || now.contains("Properties"));
		net.minecraft.nbt.CompoundTag current = new net.minecraft.nbt.CompoundTag();
		current.putString("id", "minecraft:stone");
		assertTrue(Clip.paletteEntry(current) == current, "une entrée déjà au bon format reste telle quelle");
	}
}
