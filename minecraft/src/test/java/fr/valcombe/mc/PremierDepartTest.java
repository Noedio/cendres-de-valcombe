package fr.valcombe.mc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import com.google.gson.JsonParser;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Les réglages faits à la place d'un débutant, et ceux d'un joueur qu'on ne reprend jamais. */
class PremierDepartTest {
	@TempDir
	Path game;
	private Path config;
	private Path voice;
	private Path options;

	@BeforeEach
	void dossiers() throws IOException {
		config = Files.createDirectories(game.resolve("config"));
		voice = config.resolve("voicechat/voicechat-client.properties");
		options = game.resolve("options.txt");
	}

	private void depart() throws IOException {
		PremierDepart.apply(game, config, true, true, 5023);
	}

	private String voix(String key) throws IOException {
		return PremierDepart.value(Files.readAllLines(voice), '=', key);
	}

	private String option(String key) throws IOException {
		return PremierDepart.value(Files.readAllLines(options), ':', key);
	}

	@Test
	void installationNeuve() throws IOException {
		depart();
		assertEquals("true", voix("onboarding_finished"));
		assertEquals("VOICE", voix("microphone_activation_type"));
		assertEquals("false", voix("muted"), "Simple Voice Chat démarre muet");
		assertEquals("false", option("onboardAccessibility"));
		assertEquals("true", option("skipMultiplayerWarning"));
		assertEquals("fr_fr", option("lang"));
		assertEquals("key.keyboard.unknown", option("key_key.disable_voice_chat"));
		assertTrue(Files.readString(config.resolve("iris.properties")).contains("disableUpdateMessage=true"));
		var prefs = JsonParser.parseString(Files.readString(config.resolve("valcombe-client.json"))).getAsJsonObject();
		assertTrue(prefs.get("annoncerVocal").getAsBoolean());
	}

	@Test
	void lesReglagesDuJoueurRestent() throws IOException {
		Files.createDirectories(voice.getParent());
		Files.write(voice, List.of("# à lui", "onboarding_finished=true", "microphone_activation_type=PTT", "muted=true"));
		Files.write(options, List.of("version:5000", "lang:en_us", "soundCategory_music:1.0", "narrator:2", "narratorHotkey:true",
			"key_key.disable_voice_chat:key.keyboard.n"));
		Files.writeString(config.resolve("valcombe-client.json"), "{\"daltonien\": true}");
		depart();
		assertEquals(List.of("# à lui", "onboarding_finished=true", "microphone_activation_type=PTT", "muted=true"), Files.readAllLines(voice));
		assertEquals("en_us", option("lang"));
		assertEquals("1.0", option("soundCategory_music"));
		assertEquals("true", option("narratorHotkey"), "il se sert du narrateur");
		assertEquals("key.keyboard.n", option("key_key.disable_voice_chat"));
		assertEquals("true", option("skipMultiplayerWarning"));
		String prefs = Files.readString(config.resolve("valcombe-client.json"));
		assertTrue(prefs.contains("daltonien"));
		assertFalse(prefs.contains("annoncerVocal"));
	}

	@Test
	void leFichierDuLauncherEstLisiblePourMinecraft() throws IOException {
		Files.write(options, List.of("renderDistance:6", "lang:fr_fr", "key_key.jump:key.keyboard.space"));
		depart();
		assertEquals("version:5023", Files.readAllLines(options).getFirst());
		assertEquals("6", option("renderDistance"));
		assertEquals("\"custom\"", option("graphicsPreset"));
		assertEquals("0.3", option("soundCategory_music"));
	}

	@Test
	void serveurNeufVocalSurLePortDuJeu() throws IOException {
		Path file = config.resolve("voicechat").resolve("voicechat-server.properties");
		PremierDepart.serverVoice(config);
		assertEquals(List.of("port=-1"), Files.readAllLines(file));
		Files.write(file, List.of("port=24454"));
		PremierDepart.serverVoice(config);
		assertEquals(List.of("port=24454"), Files.readAllLines(file), "un port déjà écrit reste");
	}

	@Test
	void uneSeuleFois() throws IOException {
		depart();
		Files.write(options, List.of("version:5000", "skipMultiplayerWarning:false", "key_key.hide_icons:key.keyboard.h"));
		Files.write(voice, List.of("onboarding_finished=true", "muted=true"));
		depart();
		assertEquals("false", option("skipMultiplayerWarning"));
		assertEquals("key.keyboard.h", option("key_key.hide_icons"));
		assertEquals("true", voix("muted"));
	}

	@Test
	void assistantDuVocalJamaisFini() throws IOException {
		Files.createDirectories(voice.getParent());
		Files.write(voice, List.of("onboarding_finished=false", "microphone=Casque", "muted=true"));
		depart();
		assertEquals("Casque", voix("microphone"), "le micro déjà choisi reste");
		assertEquals("false", voix("muted"));
		assertEquals("VOICE", voix("microphone_activation_type"));
	}
}
