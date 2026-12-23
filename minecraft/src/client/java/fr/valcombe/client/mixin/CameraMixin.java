package fr.valcombe.client.mixin;

import fr.valcombe.client.screen.AirScreen;

import net.minecraft.client.Camera;
import net.minecraft.world.phys.Vec3;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Vue du ciel et Établi : tant que l'écran est ouvert, la caméra quitte le joueur et va où l'écran le dit. */
@Mixin(Camera.class)
public abstract class CameraMixin {
	@Shadow
	private boolean detached;

	@Shadow
	protected abstract void setRotation(float yaw, float pitch);

	@Shadow
	protected abstract void setPosition(Vec3 at);

	@Inject(method = "alignWithEntity", at = @At("TAIL"))
	private void valcombe$sky(float partialTicks, CallbackInfo ci) {
		AirScreen screen = AirScreen.flying();
		if (screen != null) {
			detached = true;
			setRotation(screen.cameraYaw(), screen.cameraPitch());
			setPosition(screen.cameraAt());
		}
	}
}
