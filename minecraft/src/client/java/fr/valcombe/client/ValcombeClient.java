package fr.valcombe.client;

import fr.valcombe.client.screen.PlayerScreen;
import fr.valcombe.net.ValcombeNet;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Items;

import com.mojang.blaze3d.platform.InputConstants;

/** Point d'entrée du mod côté client : écrans sur mesure et HUD. */
public final class ValcombeClient implements ClientModInitializer {
	private static KeyMapping menuKey;
	private static KeyMapping handKey;
	private static KeyMapping signKey;
	private static KeyMapping roleKey;
	private static KeyMapping voiceKey;
	private static KeyMapping undoKey;

	/**
	 * Le nom de la touche que le joueur a réglée pour ce geste (« J » par défaut pour le menu), pour l'écrire dans les
	 * textes au lieu d'une lettre en dur : menu, hand, sign, role, voice.
	 */
	/** La fonction de Valcombe réglée sur cette touche, pendant une partie où ce joueur a sa place ; sinon null. */
	public static KeyMapping inGameKey(InputConstants.Key key) {
		if (ClientState.phase().equals("LOBBY") || ClientState.num(ClientState.view(), "mySeat", -1) < 0) {
			return null;
		}
		for (KeyMapping k : new KeyMapping[] {handKey, signKey, roleKey, voiceKey, menuKey}) {
			if (k != null && k.matches(key)) {
				return k;
			}
		}
		return null;
	}

	public static String keyName(String which) {
		KeyMapping k = switch (which) {
			case "hand" -> handKey;
			case "sign" -> signKey;
			case "role" -> roleKey;
			case "voice" -> voiceKey;
			default -> menuKey;
		};
		if (k == null) {
			return switch (which) {
				case "hand" -> "H";
				case "sign" -> "G";
				case "role" -> "K";
				case "voice" -> "B";
				default -> "J";
			};
		}
		if (k.isUnbound()) {
			return "sans touche";
		}
		return k.getTranslatedKeyMessage().getString().toUpperCase(java.util.Locale.ROOT);
	}

	@Override
	public void onInitializeClient() {
		ClientPlayNetworking.registerGlobalReceiver(ValcombeNet.ViewPayload.TYPE,
			(payload, context) -> context.client().execute(() -> ClientState.receive(payload.json())));
		ClientPlayNetworking.registerGlobalReceiver(ValcombeNet.AtelierPayload.TYPE,
			(payload, context) -> context.client().execute(() -> ClientState.receiveAtelier(payload.json())));
		// Chaque connexion repart d'une vue vide : rien de la partie (ni de la version) du serveur précédent.
		ClientPlayConnectionEvents.INIT.register((handler, client) -> client.execute(ClientState::forgetServer));
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(ClientState::forgetServer));
		ClientPlayNetworking.registerGlobalReceiver(ValcombeNet.OpenPayload.TYPE,
			(payload, context) -> context.client().execute(() -> ScreenRouter.open(payload.screen())));
		ClientPlayNetworking.registerGlobalReceiver(ValcombeNet.ReplyPayload.TYPE,
			(payload, context) -> context.client().execute(() -> Replies.receive(payload.json())));
		ClientPlayNetworking.registerGlobalReceiver(ValcombeNet.BannerPayload.TYPE,
			(payload, context) -> context.client().execute(() -> Banner.show(payload.title(), payload.subtitle())));
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(Banner::clear));
		ClientPlayNetworking.registerGlobalReceiver(ValcombeNet.PreviewPayload.TYPE,
			(payload, context) -> context.client().execute(() -> ClientState.applyPreview(payload.json())));
		ClientPlayNetworking.registerGlobalReceiver(ValcombeNet.SelectionPayload.TYPE,
			(payload, context) -> context.client().execute(() -> BuildSelection.received(payload)));
		// Vignettes de l'Atelier en jeu : textures faites à l'arrivée, oubliées à la déconnexion (un autre serveur a d'autres cartes).
		ClientPlayNetworking.registerGlobalReceiver(ValcombeNet.VignettePayload.TYPE,
			(payload, context) -> context.client().execute(() -> Vignettes.received(payload)));
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(Vignettes::forget));

		ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> client.execute(VoiceHint::joined));

		Figurines.init();
		Hud.register();
		NightTable.register();
		ClientTickEvents.END_CLIENT_TICK.register(client -> ScreenRouter.tick());
		Ghost.register();
		MapHand.register();
		fr.valcombe.client.screen.EtabliScreen.register();
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(MapHand::forget));
		BuildSelection.register();
		KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("valcombe", "main"));
		menuKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.valcombe.menu", InputConstants.KEY_J, category));
		handKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.valcombe.hand", InputConstants.KEY_H, category));
		signKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.valcombe.sign", InputConstants.KEY_G, category));
		roleKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.valcombe.role", InputConstants.KEY_K, category));
		voiceKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.valcombe.voice", InputConstants.KEY_B, category));
		undoKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.valcombe.undo", InputConstants.KEY_BACKSPACE, category));
		// Clic droit sur un joueur, de jour : ce qu'on peut faire avec lui. La plume et le bâton gardent leur propre geste.
		UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
			if (!level.isClientSide() || hand != InteractionHand.MAIN_HAND || Minecraft.getInstance().gui.screen() != null
					|| !(entity instanceof net.minecraft.world.entity.player.Player other)
					|| player.getMainHandItem().is(Items.FEATHER) || player.getMainHandItem().is(Items.BREEZE_ROD)
					|| !PlayerScreen.offeredFor(other.getScoreboardName())) {
				return InteractionResult.PASS;
			}
			Minecraft.getInstance().gui.setScreen(new PlayerScreen(other.getScoreboardName()));
			return InteractionResult.FAIL; // rien à envoyer au serveur : le geste est entièrement traité ici
		});
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			while (handKey.consumeClick()) {
				// Lever ou baisser la main pendant le vote à l'horloge
				var vote = ClientState.obj(ClientState.view(), "vote");
				if (vote != null && ClientState.bool(vote, "canVote")) {
					ClientState.send(ClientState.bool(vote, "myHand") ? "vc vote non" : "vc vote oui");
				}
			}
			while (signKey.consumeClick()) {
				if (client.gui.screen() == null) {
					client.gui.setScreen(new fr.valcombe.client.screen.SignScreen());
				}
			}
			while (voiceKey.consumeClick()) {
				// Chuchoter → parler → crier
				if (ClientState.num(ClientState.view(), "mySeat", -1) >= 0) {
					ClientState.send("vc voix suivant");
				}
			}
			while (roleKey.consumeClick()) {
				Hud.showCard(); // revoir sa carte de rôle
			}
			while (undoKey.consumeClick()) {
				if (client.gui.screen() == null && client.player != null) {
					MapHand.undo(client.player.input.keyPresses.shift());
				}
			}
			while (menuKey.consumeClick()) {
				if (client.gui.screen() == null) {
					// Une action en attente passe avant le menu principal.
					ScreenRouter.open(ClientState.obj(ClientState.view(), "prompt") != null ? "prompt" : "main");
				}
			}
		});
	}
}
