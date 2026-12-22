package fr.valcombe.client.hd;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.world.entity.player.PlayerSkin;

/**
 * Le visage d'un joueur, tiré de son skin : on reconnaît chacun au cercle sans lire son nom. Un joueur fictif, ou parti,
 * reçoit un des visages de base de Minecraft, toujours le même pour un nom donné.
 */
public final class Faces {
	private Faces() {
	}

	private static PlayerSkin skin(String name) {
		Minecraft mc = Minecraft.getInstance();
		PlayerInfo info = mc.getConnection() == null ? null : mc.getConnection().getPlayerInfo(name);
		return info != null ? info.getSkin() : DefaultPlayerSkin.get(UUID.nameUUIDFromBytes(name.getBytes(StandardCharsets.UTF_8)));
	}

	/** Dessine le visage, coiffe comprise, dans un carré de size pixels réels ; tint : -1, ou une teinte ARGB. */
	public static void draw(Hd hd, String name, int x, int y, int size, int tint) {
		PlayerFaceExtractor.extractRenderState(hd.graphics(), skin(name), x, y, size, tint);
	}

	/** Le visage en portrait : dans un petit cadre de bois et de bronze. */
	public static void framed(Hd hd, String name, int x, int y, int size, boolean alive) {
		int b = Math.max(2, hd.u(1.6));
		int l = Math.max(1, hd.u(0.5));
		hd.fill(x - b + hd.u(1), y - b + hd.u(1.5), x + size + b + hd.u(1), y + size + b + hd.u(1.5), 0x40000000);
		hd.fill(x - b, y - b, x + size + b, y + size + b, 0xFF3A2016);
		hd.frame(x - b, y - b, size + 2 * b, size + 2 * b, l, 0xFF8A6A3C);
		hd.frame(x - l, y - l, size + 2 * l, size + 2 * l, l, 0xFFB08D57);
		draw(hd, name, x, y, size, alive ? -1 : 0xFF6E6A6E);
	}
}
