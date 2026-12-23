package fr.valcombe.client;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueInput;

/**
 * Des blocs montrés à ce joueur à la place des vrais, le temps d'un écran : le toit qu'on enlève pour voir dedans, la
 * porte qu'on s'apprête à poser. Rien n'est envoyé au serveur.
 * <p>
 * Le serveur peut changer ces cases entre-temps (ClientLevelMixin) : son bloc est retenu, et paraît quand le calque s'en va.
 */
public final class Calque {
	private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

	private static ClientLevel level;
	/** Ce que le serveur a mis sous chaque case du calque. */
	private static final Map<BlockPos, BlockState> TRUTH = new HashMap<>();
	private static final Map<BlockPos, CompoundTag> INSIDE = new HashMap<>();
	private static final Map<BlockPos, BlockState> SHOWN = new HashMap<>();

	private Calque() {
	}

	/** Montre exactement ces blocs ; ceux d'avant qui n'y sont plus redeviennent vrais. */
	public static void show(Map<BlockPos, BlockState> wanted) {
		ClientLevel now = Minecraft.getInstance().level;
		if (now != level) {
			forget();
			level = now;
		}
		if (now == null || wanted.equals(SHOWN)) {
			return;
		}
		for (BlockPos p : new ArrayList<>(SHOWN.keySet())) {
			if (!wanted.containsKey(p)) {
				SHOWN.remove(p);
				put(p, TRUTH.remove(p));
				CompoundTag tag = INSIDE.remove(p);
				BlockEntity be = tag == null ? null : now.getBlockEntity(p);
				if (be != null) {
					be.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, now.registryAccess(), tag));
				}
			}
		}
		wanted.forEach((p, s) -> {
			if (s != SHOWN.get(p) && now.isLoaded(p)) {
				if (!TRUTH.containsKey(p)) {
					TRUTH.put(p, now.getBlockState(p));
					BlockEntity be = now.getBlockEntity(p);
					if (be != null) {
						INSIDE.put(p, be.saveWithoutMetadata(now.registryAccess()));
					}
				}
				SHOWN.put(p, s);
				put(p, s);
			}
		});
		// Une vitre, une barrière d'aperçu tient à ses voisines, comme une vraie.
		wanted.forEach((p, s) -> {
			if (s.getBlock() instanceof CrossCollisionBlock || s.getBlock() instanceof WallBlock) {
				put(p, Block.updateFromNeighbourShapes(s, now, p));
			}
		});
	}

	private static void put(BlockPos p, BlockState s) {
		level.setBlock(p, s, FLAGS);
	}

	/** Le bloc du serveur à cet endroit, calque ou pas. */
	public static BlockState real(BlockPos p) {
		BlockState s = TRUTH.get(p);
		return s != null ? s : Minecraft.getInstance().level.getBlockState(p);
	}

	/** Le serveur change cette case : sous le calque, on le retient sans le montrer (vrai). */
	public static boolean covers(ClientLevel on, BlockPos p, BlockState s) {
		if (on != level || !TRUTH.containsKey(p)) {
			return false;
		}
		TRUTH.put(p.immutable(), s);
		INSIDE.remove(p);
		return true;
	}

	/** Un autre monde : il n'y a plus rien à rendre. */
	static void forget() {
		TRUTH.clear();
		INSIDE.clear();
		SHOWN.clear();
		level = null;
	}
}
