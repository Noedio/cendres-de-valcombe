package fr.valcombe.client;

import com.google.gson.JsonObject;

import java.util.Locale;
import java.util.Map;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.nbt.TagParser;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.Vec3;

/**
 * La nuit, chez soi : une table de chevet et sa bougie devant le joueur et, quand il est réveillé, l'objet de son
 * pouvoir posé dessus.
 *
 * <p>Rien de tout cela n'existe sur le serveur : ces objets ne sont que dans le monde de ce client. Personne d'autre ne
 * peut donc les voir, et ils ne trahissent aucun rôle.
 */
public final class NightTable {
	/** L'objet de chaque pouvoir ; tous les autres rôles trouvent un pli cacheté. */
	private static final Map<String, String> OBJECTS = Map.ofEntries(Map.entry("GOULE", "dague"), Map.entry("MARGRAVE", "dague"),
		Map.entry("ALCHIMISTE", "fiole"), Map.entry("AUBERGISTE", "fiole"), Map.entry("SORCIERE", "fiole"),
		Map.entry("VEILLEUSE", "lanterne"), Map.entry("SOMNAMBULE", "lanterne"), Map.entry("SONNEUR", "lanterne"),
		Map.entry("ASTROLOGUE", "longue_vue"), Map.entry("FAUCONNIER", "longue_vue"), Map.entry("CARTOGRAPHE", "longue_vue"),
		Map.entry("MOUCHARD", "longue_vue"), Map.entry("CHAPELAIN", "encensoir"), Map.entry("EMBAUMEUR", "encensoir"),
		Map.entry("EXCOMMUNIE", "encensoir"), Map.entry("MARTYR", "encensoir"), Map.entry("PELERINE", "encensoir"),
		Map.entry("TEMPLIER", "encensoir"));
	/** Des numéros que le serveur ne donne jamais (il compte à partir de zéro). */
	private static final int TABLE_ID = -7_310_001;
	private static final int OBJECT_ID = -7_310_002;
	private static final double AHEAD = 1.9;
	private static final double TABLE_SCALE = 1.1;
	/** Hauteur du plateau de la table, en blocs. */
	private static final double TOP = 13.0 / 16 * TABLE_SCALE;

	private static ClientLevel level;
	private static Vec3 table;
	private static float yaw;
	private static String object;
	/** Ticks passés immobile depuis la tombée de la nuit : la table attend que le joueur soit arrivé chez lui. */
	private static int still;
	private static Vec3 last = Vec3.ZERO;

	private NightTable() {
	}

	static void register() {
		ClientTickEvents.END_CLIENT_TICK.register(NightTable::tick);
	}

	/** L'objet du rôle de ce joueur, tel qu'il le connaît lui-même. */
	static String objectOf(JsonObject view) {
		return OBJECTS.getOrDefault(String.valueOf(ClientState.str(ClientState.obj(view, "role"), "id")), "lettre");
	}

	/** La table est posée devant le joueur : le réveil peut se montrer avant d'ouvrir l'écran. */
	static boolean shown() {
		return table != null;
	}

	private static void tick(Minecraft mc) {
		JsonObject v = ClientState.view();
		boolean home = mc.level != null && mc.player != null && "NIGHT".equals(ClientState.phase())
			&& ClientState.num(v, "mySeat", -1) >= 0 && ClientState.obj(v, "role") != null;
		if (!home || mc.level != level || table != null && mc.player.position().distanceToSqr(table) > 36) {
			clear();
			level = mc.level;
			if (!home) {
				return;
			}
		}
		if (table == null) {
			// Sur son trône (nuit au cercle), personne n'a de table devant soi.
			boolean moved = mc.player.position().distanceToSqr(last) > 0.0001 || mc.player.isPassenger();
			last = mc.player.position();
			still = moved ? 0 : still + 1;
			if (still < 10) {
				return;
			}
			yaw = Math.round(mc.player.getYRot() / 90f) * 90f;
			double a = Math.toRadians(yaw);
			table = last.add(-Math.sin(a) * AHEAD, 0, Math.cos(a) * AHEAD);
			show(TABLE_ID, table, "objet_chevet", TABLE_SCALE);
		}
		JsonObject prompt = ClientState.obj(v, "prompt");
		String wanted = prompt == null ? null : objectOf(v);
		if (!java.util.Objects.equals(wanted, object)) {
			object = wanted;
			mc.level.removeEntity(OBJECT_ID, Entity.RemovalReason.DISCARDED);
			if (wanted != null) {
				show(OBJECT_ID, table.add(0, TOP, 0), "objet_" + wanted, 0.55);
			}
		}
	}

	private static void clear() {
		if (level != null && table != null) {
			level.removeEntity(TABLE_ID, Entity.RemovalReason.DISCARDED);
			level.removeEntity(OBJECT_ID, Entity.RemovalReason.DISCARDED);
		}
		table = null;
		object = null;
		still = 0;
	}

	/** Pose un objet affiché, tourné vers le joueur, dans le monde de ce client seulement. */
	private static void show(int id, Vec3 at, String model, double scale) {
		String nbt = String.format(Locale.ROOT, "{item:{id:\"minecraft:paper\",count:1,components:{\"minecraft:item_model\":\"valcombe:%s\"}},"
			+ "brightness:{sky:9,block:15},width:2f,height:2f,transformation:{translation:[0f,%.3ff,0f],left_rotation:[0f,0f,0f,1f],"
			+ "right_rotation:[0f,0f,0f,1f],scale:[%.3ff,%.3ff,%.3ff]}}", model, scale / 2, scale, scale, scale);
		try {
			Display.ItemDisplay e = new Display.ItemDisplay(EntityTypes.ITEM_DISPLAY, level);
			e.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), TagParser.parseCompoundFully(nbt)));
			e.setId(id);
			e.snapTo(at.x, at.y, at.z, yaw + 180, 0);
			level.addEntity(e);
		} catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
			throw new IllegalStateException(e);
		}
	}
}
