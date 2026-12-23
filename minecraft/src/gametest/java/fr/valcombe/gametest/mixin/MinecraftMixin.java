package fr.valcombe.gametest.mixin;

import fr.valcombe.gametest.Cadence;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Tests accélérés : une partie des images n'est pas dessinée (voir {@link Cadence#skipFrame}). */
@Mixin(Minecraft.class)
public class MinecraftMixin {
	@Inject(method = "tick", at = @At("HEAD"))
	private void valcombe$ticked(CallbackInfo ci) {
		Cadence.ticked();
	}

	@Inject(method = "renderFrame", at = @At("HEAD"), cancellable = true)
	private void valcombe$skipFrame(boolean advanceGameTime, CallbackInfo ci) {
		if (Cadence.skipFrame()) {
			ci.cancel();
		}
	}
}
