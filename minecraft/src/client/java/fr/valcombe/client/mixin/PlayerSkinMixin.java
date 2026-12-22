package fr.valcombe.client.mixin;

import fr.valcombe.client.Costumes;

import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.player.PlayerSkin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Révélation finale : le skin du rôle remplace celui du joueur (le modèle aux bras larges aussi). */
@Mixin(AbstractClientPlayer.class)
public abstract class PlayerSkinMixin {
	@Inject(method = "getSkin", at = @At("HEAD"), cancellable = true)
	private void valcombe$roleSkin(CallbackInfoReturnable<PlayerSkin> cir) {
		PlayerSkin skin = Costumes.skin(((AbstractClientPlayer) (Object) this).getScoreboardName());
		if (skin != null) {
			cir.setReturnValue(skin);
		}
	}
}
