package fr.valcombe;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;

/** La table des tests en jeu ciblés suit le code : tests qui existent, lignes utiles, aucun fichier oublié. */
class TestsCiblesTest {
	private record Rule(String line, Pattern files, List<String> tests) {
	}

	private static List<Rule> rules() throws IOException {
		List<Rule> rules = new ArrayList<>();
		for (String line : Files.readAllLines(Path.of("src/gametest/tests-cibles.txt"))) {
			if (line.isBlank() || line.startsWith("#")) {
				continue;
			}
			int at = line.indexOf(':');
			assertTrue(at > 0, "ligne sans « : » : " + line);
			String regex = line.substring(0, at).trim().chars()
				.mapToObj(c -> c == '*' ? ".*" : Pattern.quote(Character.toString(c))).collect(Collectors.joining());
			rules.add(new Rule(line, Pattern.compile(regex),
				List.of(line.substring(at + 1).split(",")).stream().map(String::trim).filter(t -> !t.isEmpty()).toList()));
		}
		return rules;
	}

	@Test
	void testsExistent() throws IOException {
		Set<String> suite = Pattern.compile("TESTS\\.put\\(\"(\\w+)\"")
			.matcher(Files.readString(Path.of("src/gametest/java/fr/valcombe/gametest/SuiteGameTest.java")))
			.results().map(m -> m.group(1)).collect(Collectors.toSet());
		for (Rule rule : rules()) {
			assertTrue(suite.containsAll(rule.tests()), "test inconnu dans « " + rule.line() + " »");
		}
	}

	@Test
	void chaqueFichierAUneLigneEtChaqueLigneSert() throws IOException {
		List<Rule> rules = rules();
		List<Rule> unused = new ArrayList<>(rules);
		List<String> forgotten = new ArrayList<>();
		List<String> files = new ArrayList<>(List.of("build.gradle", "gradle.properties"));
		try (var walk = Files.walk(Path.of("src"))) {
			walk.filter(Files::isRegularFile).map(p -> p.toString().replace('\\', '/')).forEach(files::add);
		}
		for (String file : files) {
			rules.stream().filter(r -> r.files().matcher(file).matches()).findFirst()
				.ifPresentOrElse(unused::remove, () -> forgotten.add(file));
		}
		assertEquals(List.of(), forgotten, "fichiers sans ligne");
		assertEquals(List.of(), unused.stream().map(Rule::line).toList(), "lignes qui ne servent à aucun fichier");
	}
}
