package fr.valcombe.client.mixin;

import com.mojang.blaze3d.platform.InputConstants;

import fr.valcombe.client.ValcombeClient;

import net.minecraft.client.KeyMapping;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Une touche de Valcombe ne sert qu'à Valcombe pendant une partie. Minecraft donne chaque appui à toutes les fonctions
 * réglées sur la même touche : H levait la main et cachait aussi les icônes du chat vocal, G ouvrait les signes et
 * d'autres menus. Hors partie, rien ne change, et les réglages de touches du joueur ne sont pas modifiés.
 */
@Mixin(KeyMapping.class)
public abstract class KeyMappingMixin {
	@Shadow
	private int clickCount;

	@Inject(method = "click", at = @At("HEAD"), cancellable = true)
	private static void valcombe$ownKey(InputConstants.Key key, CallbackInfo ci) {
		KeyMapping mine = ValcombeClient.inGameKey(key);
		if (mine != null) {
			((KeyMappingMixin) (Object) mine).clickCount++;
			ci.cancel();
		}
	}
}
