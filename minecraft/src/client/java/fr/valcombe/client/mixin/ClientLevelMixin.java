package fr.valcombe.client.mixin;

import fr.valcombe.client.Calque;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Établi : un bloc que le serveur change sous un aperçu attend que l'aperçu s'en aille. */
@Mixin(ClientLevel.class)
public abstract class ClientLevelMixin {
	@Inject(method = "setServerVerifiedBlockState", at = @At("HEAD"), cancellable = true)
	private void valcombe$calque(BlockPos at, BlockState state, int flags, CallbackInfo ci) {
		if (Calque.covers((ClientLevel) (Object) this, at, state)) {
			ci.cancel();
		}
	}
}
