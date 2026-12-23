package fr.valcombe.client.mixin;

import fr.valcombe.client.MapHand;

import net.minecraft.client.Minecraft;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Atelier carte : la main vise bien plus loin que la portée de Minecraft. Son clic droit est pris ici, avant que le jeu
 * ne cherche un bloc à portée.
 */
@Mixin(Minecraft.class)
public abstract class MinecraftMixin {
	@Inject(method = "startUseItem", at = @At("HEAD"), cancellable = true)
	private void valcombe$mapHand(CallbackInfo ci) {
		if (MapHand.rightClick()) {
			ci.cancel();
		}
	}
}
