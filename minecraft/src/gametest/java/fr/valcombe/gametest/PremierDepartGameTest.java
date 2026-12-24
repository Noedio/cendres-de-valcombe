package fr.valcombe.gametest;

import fr.valcombe.client.VoiceHint;

import java.io.IOException;
import java.nio.file.Files;
import java.util.Properties;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;

/**
 * Les réglages de départ dans le vrai jeu : Simple Voice Chat a bien lu et gardé le fichier préparé avant son ouverture
 * (assistant fini, micro ouvert par la voix), et la ligne du chat nomme les vraies touches.
 */
public class PremierDepartGameTest implements FabricClientGameTest {
	private static void check(boolean ok, String what) {
		if (!ok) {
			throw new AssertionError("Échec : " + what);
		}
	}

	@Override
	public void runTest(ClientGameTestContext ctx) {
		Properties voice = new Properties();
		try (var in = Files.newBufferedReader(FabricLoader.getInstance().getConfigDir().resolve("voicechat/voicechat-client.properties"))) {
			voice.load(in);
		} catch (IOException e) {
			throw new AssertionError("Échec : réglages du vocal illisibles", e);
		}
		check(voice.size() > 20, "Simple Voice Chat a repris le fichier : " + voice.size() + " réglages");
		check("true".equals(voice.getProperty("onboarding_finished")), "assistant du vocal déjà fait");
		check("VOICE".equals(voice.getProperty("microphone_activation_type")), "la voix ouvre le micro");
		check("false".equals(voice.getProperty("muted")), "micro ouvert");
		ctx.runOnClient(mc -> {
			check(KeyMapping.get("key.mute_microphone") != null, "touche du micro connue");
			check(KeyMapping.get("key.voice_chat") != null, "touche du menu du vocal connue");
			check(VoiceHint.text().getString().contains("Touche M"), "la ligne du chat : " + VoiceHint.text().getString());
		});
	}
}
