package fr.valcombe.gametest;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.function.Supplier;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.InactivityFpsLimit;
import net.minecraft.client.gui.screens.TitleScreen;

/**
 * La série des tests en jeu, dans un seul lancement de Minecraft : ceux des fichiers modifiés (gradle/tests-cibles.gradle),
 * ceux que {@code -Ptests=} nomme ({@code Recette,Hub} ; {@code echecs} : ceux qui ont échoué au lancement précédent), ou
 * tous ({@code -Ptests=tout}). Un test qui échoue n'arrête pas les
 * suivants. À la fin, la durée de chacun est écrite dans le journal et dans {@code build/tests-en-jeu/durees.txt}, les
 * échecs dans {@code echecs.txt} du même dossier, et la série échoue s'il y en a.
 */
public class SuiteGameTest implements FabricClientGameTest {
	private static final Map<String, Supplier<FabricClientGameTest>> TESTS = new LinkedHashMap<>();

	static {
		TESTS.put("EcransPartie", ScreensGameTest::partie);
		TESTS.put("EcransCartes", ScreensGameTest::cartes);
		TESTS.put("EcransConteur", ScreensGameTest::conteur);
		TESTS.put("WorldEdit", WorldEditGameTest::new);
		TESTS.put("AdminApi", AdminApiGameTest::new);
		TESTS.put("Textures", TexturesGameTest::new);
		TESTS.put("Hd", HdGameTest::new);
		TESTS.put("MapPlacer", MapPlacerGameTest::new);
		TESTS.put("Hub", HubGameTest::new);
		TESTS.put("PremierDepart", PremierDepartGameTest::new);
		TESTS.put("Backups", BackupsGameTest::new);
		TESTS.put("PlayerScreensHd", PlayerScreensHdGameTest::new);
		TESTS.put("StorytellerHd", StorytellerHdGameTest::new);
		TESTS.put("SeatRing", SeatRingGameTest::new);
		TESTS.put("PartieWorld", PartieWorldGameTest::new);
		TESTS.put("EnvoiPartie", EnvoiPartieGameTest::new);
		TESTS.put("BuildWorkshop", BuildWorkshopGameTest::new);
		TESTS.put("StructuresWorkshop", StructuresWorkshopGameTest::new);
		TESTS.put("MultiParties", MultiPartiesGameTest::new);
		TESTS.put("Suspens", SuspensGameTest::new);
		TESTS.put("Parties", PartiesGameTest::new);
		TESTS.put("AtelierCarte", AtelierCarteGameTest::new);
		TESTS.put("MapHand", MapHandGameTest::new);
		TESTS.put("Etabli", EtabliGameTest::new);
		TESTS.put("AteliersFinitions", AteliersFinitionsGameTest::new);
		TESTS.put("AtelierHd", AtelierHdGameTest::new);
		TESTS.put("Recette", RecetteGameTest::new);
		TESTS.put("Worlds", WorldsGameTest::new);
	}

	@Override
	public void runTest(ClientGameTestContext ctx) {
		Path reports = Path.of(System.getProperty("valcombe.tests.rapports", "."));
		List<String> chosen = chosen(reports);
		Cadence.install();
		List<String> durations = new ArrayList<>();
		Map<String, Throwable> failures = new LinkedHashMap<>();
		long suite = System.nanoTime();
		for (String name : chosen) {
			long start = System.nanoTime();
			Throwable failure = null;
			try {
				prepare(ctx);
				TESTS.get(name).get().runTest(ctx);
			} catch (Throwable e) {
				failure = e;
				failures.put(name, e);
				System.out.println("[valcombe-test] ÉCHEC de " + name + " : " + e);
				e.printStackTrace();
			}
			durations.add(line(name, start, failure));
			System.out.println("[valcombe-test] " + durations.getLast());
			if (!backToTitle(ctx)) {
				if (failure == null) {
					failures.put(name, new AssertionError("Échec : le test ne finit pas sur l'écran titre, monde fermé"));
				}
				durations.add("(série arrêtée : le monde de " + name + " est resté ouvert)");
				break;
			}
		}
		durations.add(line("Série de " + chosen.size(), suite, failures.isEmpty() ? null : failures.values().iterator().next()));
		write(reports, durations, failures);
		System.out.println("[valcombe-test] Durées (vitesse " + Cadence.SPEED + ") :\n" + String.join("\n", durations));
		releaseWorldEdit();
		if (!failures.isEmpty()) {
			AssertionError error = new AssertionError(failures.size() + " test(s) en échec : " + String.join(", ", failures.keySet())
				+ ". À rejouer seuls : ./gradlew runClientGameTest -Ptests=echecs");
			failures.values().forEach(error::addSuppressed);
			throw error;
		}
	}

	/** Les tests à jouer, dans l'ordre de la série. Un nom inconnu est une erreur : sinon rien ne serait vérifié. */
	private static List<String> chosen(Path reports) {
		String asked = System.getProperty("valcombe.tests", "").trim();
		if (asked.isEmpty()) {
			return List.copyOf(TESTS.keySet());
		}
		if (asked.equalsIgnoreCase("echecs")) {
			try {
				asked = String.join(",", Files.readAllLines(reports.resolve("echecs.txt")));
			} catch (IOException e) {
				asked = "";
			}
			if (asked.isBlank()) {
				throw new IllegalArgumentException("Aucun échec noté au lancement précédent (" + reports.resolve("echecs.txt") + ")");
			}
		}
		List<String> wanted = new ArrayList<>();
		for (String part : asked.split(",")) {
			String name = part.trim().replace("GameTest", "");
			if (name.isEmpty()) {
				continue;
			}
			wanted.add(TESTS.keySet().stream().filter(t -> t.equalsIgnoreCase(name)).findFirst()
				.orElseThrow(() -> new IllegalArgumentException("Test inconnu : " + name + ". Tests : " + String.join(", ", TESTS.keySet()))));
		}
		return TESTS.keySet().stream().filter(wanted::contains).toList();
	}

	/** Comme Fabric entre deux tests : réglages d'origine, aucune touche tenue, fenêtre à sa taille. */
	private static void prepare(ClientGameTestContext ctx) {
		ctx.restoreDefaultGameOptions();
		ctx.getInput().resizeWindow(854, 480);
		ctx.runOnClient(mc -> {
			// Un tick par image : une limite d'images par seconde freinerait aussi les ticks.
			mc.options.framerateLimit().set(260);
			mc.options.enableVsync().set(false);
			mc.options.inactivityFpsLimit().set(InactivityFpsLimit.MINIMIZED);
			mc.resizeGui();
		});
	}

	/** Le test a rendu la main, monde fermé : l'écran titre pour le suivant. Faux si un monde est resté ouvert. */
	private static boolean backToTitle(ClientGameTestContext ctx) {
		boolean closed = Cadence.await(200, 1, ctx::waitTicks,
			() -> ctx.computeOnClient(mc -> mc.level == null && mc.getSingleplayerServer() == null));
		if (closed) {
			ctx.setScreen(TitleScreen::new);
			ctx.waitTicks(1);
		}
		return closed;
	}

	/**
	 * WorldEdit garde 60 s un fil d'exécution qui retient la fermeture du jeu, et Minecraft se déclare planté au bout de 15 s :
	 * une série au vert finirait en échec quand WorldEdit a servi juste avant la fin. Les mondes sont fermés, plus rien n'est
	 * à enregistrer : on arrête ce fil.
	 */
	private static void releaseWorldEdit() {
		try {
			var saver = Class.forName("com.sk89q.worldedit.session.SessionManager").getDeclaredField("executorService");
			saver.setAccessible(true);
			((ExecutorService) saver.get(null)).shutdown();
		} catch (ReflectiveOperationException e) {
			System.out.println("[valcombe-test] fil de WorldEdit non arrêté : " + e);
		}
	}

	private static String line(String name, long start, Throwable failure) {
		return String.format(Locale.ROOT, "%6.1f s  %s%s", (System.nanoTime() - start) / 1e9, name, failure == null ? "" : "  ÉCHEC : " + failure.getMessage());
	}

	private static void write(Path reports, List<String> durations, Map<String, Throwable> failures) {
		try {
			Files.createDirectories(reports);
			Files.write(reports.resolve("durees.txt"), durations);
			Files.write(reports.resolve("echecs.txt"), failures.keySet());
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}
}
