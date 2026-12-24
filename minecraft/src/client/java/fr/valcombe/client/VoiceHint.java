package fr.valcombe.client;

import java.util.Locale;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/**
 * Le vocal a été réglé à la place du joueur (PremierDepart) : une ligne dans le chat, à sa première connexion, lui dit que
 * son micro est ouvert et comment le couper. Personne ne doit parler sans le savoir.
 */
public final class VoiceHint {
	private VoiceHint() {
	}

	static void joined() {
		ClientConfig config = ClientConfig.get();
		Minecraft mc = Minecraft.getInstance();
		if (!config.annoncerVocal || mc.player == null || !FabricLoader.getInstance().isModLoaded("voicechat")) {
			return;
		}
		config.annoncerVocal = false;
		config.save();
		mc.player.sendSystemMessage(text());
	}

	public static Component text() {
		return Component.literal("Le chat vocal est prêt et ton micro est ouvert : parle, on t'entend. ")
			.append(Component.literal("Touche " + key("key.mute_microphone", "M") + " : couper le micro. Touche " + key("key.voice_chat", "V")
				+ " : en choisir un autre.").withStyle(ChatFormatting.GRAY));
	}

	private static String key(String name, String usual) {
		KeyMapping k = KeyMapping.get(name);
		return k == null || k.isUnbound() ? usual : k.getTranslatedKeyMessage().getString().toUpperCase(Locale.ROOT);
	}
}
