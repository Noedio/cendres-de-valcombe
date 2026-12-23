package fr.valcombe.client.mixin;

import fr.valcombe.client.screen.SkyScreen;

import net.minecraft.client.Camera;
import net.minecraft.world.phys.Vec3;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Atelier carte : tant que la vue du ciel est ouverte, la caméra quitte le joueur et se tient au-dessus du village. */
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
		if (SkyScreen.isAloft()) {
			detached = true;
			setRotation(SkyScreen.yaw(), SkyScreen.pitch());
			setPosition(SkyScreen.eye());
		}
	}
}
