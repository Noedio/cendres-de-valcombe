package fr.valcombe.mc;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import net.fabricmc.api.EnvType;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.entrypoint.PreLaunchEntrypoint;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Tout est réglé pour un joueur qui découvre : le chat vocal parle sans rien configurer, et Minecraft s'ouvre sans ses
 * écrans de première fois. Fait avant l'ouverture du jeu, dans les fichiers de réglages eux-mêmes : cela vaut pour le
 * launcher de Valcombe comme pour le modpack ouvert dans un autre launcher. Un réglage choisi par le joueur n'est jamais
 * repris : le vocal n'est réglé que si son assistant n'a pas été mené au bout, et le reste ne l'est qu'une fois.
 */
public final class PremierDepart implements PreLaunchEntrypoint {
	private static final Logger LOG = LoggerFactory.getLogger("valcombe");
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

	/** Le vocal, prêt à parler : la voix ouvre le micro (sinon il faut une touche, et Simple Voice Chat démarre muet). */
	private static final Map<String, String> VOICE = new LinkedHashMap<>();
	/** Les fenêtres de première fois de Minecraft. La touche du narrateur est Ctrl + B : B règle la portée de la voix. */
	private static final Map<String, String> NO_POPUPS = Map.of(
		"onboardAccessibility", "false",
		"skipMultiplayerWarning", "true",
		"joinedFirstServer", "true",
		"tutorialStep", "none",
		"realmsNotifications", "false");
	/** Une installation neuve : les voix passent avant la musique, et changer de fenêtre n'ouvre pas le menu du jeu. */
	private static final Map<String, String> NEW_GAME = Map.of(
		"lang", "fr_fr",
		"soundCategory_music", "0.3",
		"pauseOnLostFocus", "false");
	/** Deux touches du vocal qui le font disparaître d'un appui malheureux : libres tant que le joueur ne les règle pas. */
	private static final Map<String, String> RISKY_KEYS = Map.of(
		"key_key.disable_voice_chat", "key.keyboard.n",
		"key_key.hide_icons", "key.keyboard.h");

	static {
		VOICE.put("config_version", "1");
		VOICE.put("onboarding_finished", "true");
		VOICE.put("microphone_activation_type", "VOICE");
		VOICE.put("voice_activity_detection", "true");
		VOICE.put("automatic_gain_control", "true");
		VOICE.put("denoiser", "true");
		VOICE.put("muted", "false");
		VOICE.put("disabled", "false");
		VOICE.put("mute_on_join", "false");
	}

	@Override
	public void onPreLaunch() {
		FabricLoader loader = FabricLoader.getInstance();
		if (loader.getEnvironmentType() != EnvType.CLIENT) {
			if (loader.isModLoaded("voicechat")) {
				try {
					serverVoice(loader.getConfigDir());
				} catch (IOException e) {
					LOG.warn("Port du vocal non réglé : Simple Voice Chat garde le sien", e);
				}
			}
			return;
		}
		try {
			apply(loader.getGameDir(), loader.getConfigDir(), loader.isModLoaded("voicechat"), loader.isModLoaded("iris"), dataVersion());
		} catch (IOException | RuntimeException e) {
			LOG.warn("Réglages de départ non appliqués : le jeu s'ouvre avec les siens", e);
		}
	}

	/**
	 * Un serveur neuf : le vocal passe par le port du jeu (en UDP), le seul qu'un hébergeur ouvre. Le launcher écrit
	 * toujours son propre port avant de démarrer un serveur ; un fichier déjà là n'est jamais changé.
	 */
	static void serverVoice(Path config) throws IOException {
		Path file = config.resolve("voicechat").resolve("voicechat-server.properties");
		if (!Files.exists(file)) {
			write(file, List.of("port=-1"));
			LOG.info("Vocal : par le port du jeu (UDP)");
		}
	}

	static void apply(Path game, Path config, boolean voice, boolean iris, int dataVersion) throws IOException {
		Path mine = config.resolve("valcombe-client.json");
		JsonObject prefs = json(mine);
		boolean first = !prefs.has("departRegle") || !prefs.get("departRegle").getAsBoolean();
		boolean setVoice = false;
		if (voice) {
			Path file = config.resolve("voicechat").resolve("voicechat-client.properties");
			List<String> lines = read(file);
			setVoice = !"true".equals(value(lines, '=', "onboarding_finished"));
			if (setVoice) {
				write(file, set(lines, '=', VOICE));
				prefs.addProperty("annoncerVocal", true);
			}
		}
		if (first || setVoice) {
			Path file = game.resolve("options.txt");
			List<String> lines = read(file);
			write(file, options(lines, first, setVoice, dataVersion));
		}
		if (first && iris) {
			// Le launcher met Iris à jour avec le reste : son message « nouvelle version » n'a rien à faire dans le chat.
			Path file = config.resolve("iris.properties");
			write(file, set(read(file), '=', Map.of("disableUpdateMessage", "true")));
		}
		if (first || setVoice) {
			prefs.addProperty("departRegle", true);
			write(mine, List.of(GSON.toJson(prefs)));
			LOG.info("Réglages de départ appliqués (vocal : {}, jeu : {})", setVoice, first);
		}
	}

	/**
	 * Le options.txt complété. Sans ligne « version », Minecraft ne l'a encore jamais écrit : c'est une installation neuve.
	 * La ligne est alors ajoutée : sans elle, Minecraft prend le fichier préparé par le launcher pour celui d'une très
	 * vieille version, échoue sur le nom des touches et jette tous les réglages (qualité, langue, touches reprises).
	 */
	static List<String> options(List<String> lines, boolean first, boolean setVoice, int dataVersion) {
		List<String> out = new ArrayList<>(lines);
		if (first) {
			out = set(out, ':', NO_POPUPS);
			String narrator = value(out, ':', "narrator");
			if (narrator == null || narrator.equals("0")) {
				out = set(out, ':', Map.of("narratorHotkey", "false")); // gardée à qui se sert du narrateur
			}
			if (value(out, ':', "version") == null) {
				for (var e : NEW_GAME.entrySet()) {
					if (value(out, ':', e.getKey()) == null) {
						out = set(out, ':', Map.of(e.getKey(), e.getValue()));
					}
				}
			}
		}
		if (first && value(out, ':', "graphicsPreset") == null && value(out, ':', "renderDistance") != null) {
			// Une qualité a été choisie : sans cette ligne, Minecraft pose par-dessus son préréglage « Détaillé ».
			out = set(out, ':', Map.of("graphicsPreset", "\"custom\""));
		}
		if (dataVersion > 0 && value(out, ':', "version") == null) {
			out.addFirst("version:" + dataVersion);
		}
		if (setVoice) {
			for (var e : RISKY_KEYS.entrySet()) {
				String key = value(out, ':', e.getKey());
				if (key == null || key.equals(e.getValue())) {
					out = set(out, ':', Map.of(e.getKey(), "key.keyboard.unknown"));
				}
			}
		}
		return out;
	}

	/** Le numéro de données de ce Minecraft (celui que Minecraft écrit dans options.txt), ou 0 s'il est introuvable. */
	private static int dataVersion() {
		try {
			Path file = FabricLoader.getInstance().getModContainer("minecraft").orElseThrow().findPath("version.json").orElseThrow();
			return JsonParser.parseString(Files.readString(file)).getAsJsonObject().get("world_version").getAsInt();
		} catch (IOException | RuntimeException e) {
			LOG.warn("Numéro de version de Minecraft introuvable", e);
			return 0;
		}
	}

	/** La valeur d'une ligne « clé:valeur » ou « clé=valeur », ou null. */
	static String value(List<String> lines, char sep, String key) {
		for (String line : lines) {
			int at = line.indexOf(sep);
			if (at > 0 && line.substring(0, at).trim().equals(key)) {
				return line.substring(at + 1).trim();
			}
		}
		return null;
	}

	/** Les mêmes lignes avec ces valeurs ; les autres lignes et les commentaires ne bougent pas. */
	static List<String> set(List<String> lines, char sep, Map<String, String> values) {
		List<String> out = new ArrayList<>(lines);
		values.forEach((key, value) -> {
			String line = key + sep + value;
			for (int i = 0; i < out.size(); i++) {
				int at = out.get(i).indexOf(sep);
				if (at > 0 && out.get(i).substring(0, at).trim().equals(key)) {
					out.set(i, line);
					return;
				}
			}
			out.add(line);
		});
		return out;
	}

	private static List<String> read(Path file) throws IOException {
		return Files.exists(file) ? Files.readAllLines(file) : List.of();
	}

	/** Un fichier JSON, vide s'il manque ou s'il est illisible (son mod repart alors lui aussi de zéro). */
	private static JsonObject json(Path file) throws IOException {
		if (Files.exists(file)) {
			try {
				var read = JsonParser.parseString(Files.readString(file));
				if (read.isJsonObject()) {
					return read.getAsJsonObject();
				}
			} catch (RuntimeException e) {
				LOG.warn("{} est illisible : il est réécrit", file);
			}
		}
		return new JsonObject();
	}

	private static void write(Path file, List<String> lines) throws IOException {
		Files.createDirectories(file.getParent());
		Files.writeString(file, String.join("\n", lines) + "\n");
	}
}
