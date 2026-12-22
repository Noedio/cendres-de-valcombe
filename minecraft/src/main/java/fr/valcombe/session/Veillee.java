package fr.valcombe.session;

import fr.valcombe.rules.Game;
import fr.valcombe.rules.Role;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * La veillée : la chronique d'une partie finie, prête à être rejouée sur le cercle des joueurs. Chaque temps renvoie à
 * une ligne de la chronique et dit qui agit, sur qui, et qui est mort à cet instant. S'y ajoutent les moments clés (là
 * où la partie a basculé) et les mensonges (les rôles annoncés qui n'étaient pas les bons).
 */
final class Veillee {
	/** Un temps : la ligne de la chronique, le siège qui agit (-1 : personne), ceux qu'il vise, les morts du moment. */
	record Beat(int line, int actor, List<Integer> targets, List<Integer> dead) {
	}

	/** Un moment clé : la ligne de la chronique, et pourquoi elle compte. */
	record Key(int line, String why) {
	}

	private static final Pattern NIGHT = Pattern.compile("^Nuit \\d+, [^:]*:");
	private static final Pattern VOTE = Pattern.compile("^(?:Vote sur|Exil de) .* : (\\d+) voix \\(seuil (\\d+)\\)");

	private Veillee() {
	}

	/** Les temps de la partie, dans l'ordre : une ligne sans joueur ni changement de jour ou de nuit n'en fait pas un. */
	static List<Beat> beats(List<String> log, List<String> names) {
		List<Beat> out = new ArrayList<>();
		List<Integer> dead = new ArrayList<>();
		for (int i = 0; i < log.size(); i++) {
			String line = log.get(i);
			if (line.startsWith("Mise en place")) {
				continue; // tous les rôles d'un coup : le cercle les montre déjà
			}
			if (heading(line) || line.startsWith("Victoire du ")) {
				out.add(new Beat(i, -1, List.of(), List.copyOf(dead)));
				continue;
			}
			// Ce qui est cité (« … ») est une information reçue, pas quelqu'un que l'on vise.
			String told = line.indexOf('«') < 0 ? line : line.substring(0, line.indexOf('«'));
			Matcher night = NIGHT.matcher(told);
			boolean action = night.find();
			List<Integer> who = mentioned(action ? told.substring(night.end()) : told, names);
			if (who.isEmpty()) {
				continue;
			}
			int actor = -1;
			// Dans la nuit, le premier nommé agit, sauf si l'étape n'a pas de joueur (les Serviteurs se découvrent).
			if (action ? !told.substring(night.end()).startsWith(" →") : told.startsWith(names.get(who.get(0)))) {
				actor = who.remove(0);
			}
			if (actor >= 0 && line.startsWith(names.get(actor) + " meurt (") && !dead.contains(actor)) {
				dead.add(actor);
			} else if (actor >= 0 && line.startsWith(names.get(actor) + " revient à la vie")) {
				dead.remove((Integer) actor);
			}
			out.add(new Beat(i, actor, List.copyOf(who), List.copyOf(dead)));
		}
		return out;
	}

	private static boolean heading(String line) {
		return line.startsWith("La nuit ") && line.endsWith(" tombe.") || line.startsWith("Le jour ") && line.endsWith(" se lève.");
	}

	/** Les sièges nommés dans ce texte, dans l'ordre où ils apparaissent ; « Léa » ne se lit pas dans « Léanne ». */
	private static List<Integer> mentioned(String text, List<String> names) {
		Map<Integer, Integer> at = new java.util.TreeMap<>();
		for (int seat = 0; seat < names.size(); seat++) {
			String n = names.get(seat);
			for (int from = text.indexOf(n); from >= 0 && !n.isEmpty(); from = text.indexOf(n, from + 1)) {
				int end = from + n.length();
				if ((from == 0 || !part(text.charAt(from - 1))) && (end == text.length() || !part(text.charAt(end)))) {
					at.put(from, seat);
					break;
				}
			}
		}
		return new ArrayList<>(at.values());
	}

	private static boolean part(char c) {
		return Character.isLetterOrDigit(c) || c == '_';
	}

	/** Les moments clés : la première mort, la relève du Démon, le dernier vote serré, et ce qui a clos la partie. */
	static List<Key> keys(List<String> log) {
		Map<Integer, String> keys = new java.util.TreeMap<>();
		int first = -1;
		int tight = -1;
		int lastDeath = -1;
		for (int i = 0; i < log.size(); i++) {
			String line = log.get(i);
			if (line.contains(" meurt (")) {
				first = first < 0 ? i : first;
				lastDeath = i;
			}
			if (line.contains(") devient ")) {
				keys.put(i, "La relève du Démon");
			}
			Matcher vote = VOTE.matcher(line);
			if (vote.find()) {
				int margin = Integer.parseInt(vote.group(1)) - Integer.parseInt(vote.group(2));
				tight = margin == 0 || margin == -1 ? i : tight;
			}
		}
		if (tight >= 0) {
			keys.put(tight, "À une voix près");
		}
		if (first >= 0) {
			keys.put(first, "Le premier mort");
		}
		if (lastDeath > first) {
			keys.put(lastDeath, "Le coup de grâce");
		}
		return keys.entrySet().stream().map(e -> new Key(e.getKey(), e.getValue())).toList();
	}

	/** Les mensonges : un rôle annoncé qui n'est ni le vrai, ni celui que le joueur croyait avoir. */
	static Map<String, String> lies(Game g, Map<String, Role> claims) {
		Map<String, String> out = new LinkedHashMap<>();
		for (Game.Seat p : g.players()) {
			Role claimed = claims.get(p.name);
			if (claimed != null && claimed != p.role() && claimed != p.believed()) {
				out.put(p.name, claimed.displayName);
			}
		}
		return out;
	}

	/** La veillée de cette partie finie, telle que la vue l'envoie : {@code l} ligne, {@code a} acteur, {@code c} cibles, {@code m} morts. */
	static Map<String, Object> of(Game g, Map<String, Role> claims) {
		List<String> log = g.log();
		List<Map<String, Object>> beats = new ArrayList<>();
		for (Beat b : beats(log, g.players().stream().map(p -> p.name).toList())) {
			Map<String, Object> m = new LinkedHashMap<>();
			m.put("l", b.line());
			m.put("a", b.actor());
			m.put("c", b.targets());
			m.put("m", b.dead());
			beats.add(m);
		}
		List<Map<String, Object>> keys = new ArrayList<>();
		for (Key k : keys(log)) {
			keys.add(Map.of("l", k.line(), "pourquoi", k.why()));
		}
		Map<String, Object> out = new LinkedHashMap<>();
		out.put("temps", beats);
		out.put("cles", keys);
		out.put("mensonges", lies(g, claims));
		return out;
	}
}
