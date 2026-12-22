package fr.valcombe.client;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.core.ClientAsset;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.HashMap;
import java.util.Map;

/**
 * Révélation finale : chaque joueur est dessiné avec le skin, la coiffe et les objets de son rôle. Rien ne change sur le
 * serveur ni dans l'inventaire, seul le dessin est remplacé, tant que la vue de la partie porte « costumes ».
 */
public final class Costumes {
	private record Costume(PlayerSkin skin, ItemStack head, ItemStack right, ItemStack left) {
	}

	private static Map<String, Costume> worn = Map.of();
	private static String key = "";

	private Costumes() {
	}

	/** Joueur vers rôle (« goule »), ou null : plus de costumes. */
	public static void update(JsonObject wanted) {
		String k = wanted == null ? "" : wanted.toString();
		if (k.equals(key)) {
			return;
		}
		key = k;
		Map<String, Costume> m = new HashMap<>();
		if (wanted != null) {
			for (Map.Entry<String, JsonElement> e : wanted.entrySet()) {
				Costume c = costume(e.getValue().getAsString());
				if (c != null) {
					m.put(e.getKey(), c);
				}
			}
		}
		worn = m;
	}

	/** Le costume d'un rôle, ou null si cette version du mod ne l'a pas : le joueur garde alors son apparence. */
	private static Costume costume(String role) {
		Identifier skin = Identifier.tryBuild("valcombe", "entity/role/" + role);
		if (skin == null || !exists("textures/entity/role/" + role + ".png")) {
			return null;
		}
		return new Costume(PlayerSkin.insecure(new ClientAsset.ResourceTexture(skin), null, null, PlayerModelType.WIDE),
			piece(role, "tete"), piece(role, "droite"), piece(role, "gauche"));
	}

	private static ItemStack piece(String role, String part) {
		String model = "personnage_" + role + "_" + part;
		if (!exists("items/" + model + ".json")) {
			return ItemStack.EMPTY;
		}
		ItemStack stack = new ItemStack(Items.PAPER);
		stack.set(DataComponents.ITEM_MODEL, Identifier.fromNamespaceAndPath("valcombe", model));
		return stack;
	}

	private static boolean exists(String path) {
		return Minecraft.getInstance().getResourceManager().getResource(Identifier.fromNamespaceAndPath("valcombe", path)).isPresent();
	}

	/** Le skin du rôle de ce joueur, ou null s'il garde le sien. */
	public static PlayerSkin skin(String player) {
		Costume c = worn.get(player);
		return c == null ? null : c.skin;
	}

	/** Remplace, dans ce qui va être dessiné, l'armure et les objets du joueur par ceux de son rôle. */
	public static void dress(String player, LivingEntity entity, AvatarRenderState state) {
		Costume c = worn.get(player);
		if (c == null) {
			return;
		}
		state.showHat = state.showJacket = state.showLeftSleeve = state.showRightSleeve = state.showLeftPants = state.showRightPants = true;
		state.showCape = false;
		if (state.nameTagAttachment != null) {
			state.nameTagAttachment = state.nameTagAttachment.add(0, 0.45, 0); // au-dessus des chapeaux
		}
		state.headEquipment = state.chestEquipment = state.legsEquipment = state.feetEquipment = ItemStack.EMPTY;
		state.wornHeadType = null;
		state.wornHeadProfile = null;
		var items = Minecraft.getInstance().getItemModelResolver();
		items.updateForLiving(state.headItem, c.head, ItemDisplayContext.HEAD, entity);
		items.updateForLiving(state.rightHandItemState, c.right, ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, entity);
		items.updateForLiving(state.leftHandItemState, c.left, ItemDisplayContext.THIRD_PERSON_LEFT_HAND, entity);
		state.rightHandItemStack = c.right;
		state.leftHandItemStack = c.left;
		state.rightArmPose = c.right.isEmpty() ? HumanoidModel.ArmPose.EMPTY : HumanoidModel.ArmPose.ITEM;
		state.leftArmPose = c.left.isEmpty() ? HumanoidModel.ArmPose.EMPTY : HumanoidModel.ArmPose.ITEM;
	}
}
