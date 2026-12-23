package fr.valcombe.client.mixin;

import fr.valcombe.client.MapHand;

import net.minecraft.client.MouseHandler;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Atelier carte : la molette tourne ce que porte la main, au lieu de changer d'objet dans la barre. */
@Mixin(MouseHandler.class)
public abstract class MouseHandlerMixin {
	@Inject(method = "onScroll", at = @At("HEAD"), cancellable = true)
	private void valcombe$turnHeld(long window, double x, double y, CallbackInfo ci) {
		if (MapHand.scroll(y)) {
			ci.cancel();
		}
	}
}
