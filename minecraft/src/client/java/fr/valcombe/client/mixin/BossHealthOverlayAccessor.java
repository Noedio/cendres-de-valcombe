package fr.valcombe.client.mixin;

import java.util.Map;
import java.util.UUID;

import net.minecraft.client.gui.components.BossHealthOverlay;
import net.minecraft.client.gui.components.LerpingBossEvent;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Les barres envoyées par le serveur : le bandeau de Valcombe y lit le minuteur en cours. */
@Mixin(BossHealthOverlay.class)
public interface BossHealthOverlayAccessor {
	@Accessor("events")
	Map<UUID, LerpingBossEvent> valcombe$events();
}
