package fr.valcombe.client;

import java.util.Arrays;

import net.fabricmc.fabric.api.client.model.loading.v1.UnbakedModelDeserializer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.properties.numeric.RangeSelectItemModelProperties;
import net.minecraft.client.renderer.item.properties.numeric.RangeSelectItemModelProperty;
import net.minecraft.client.resources.model.UnbakedModel;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.geometry.QuadCollection;
import net.minecraft.client.resources.model.geometry.UnbakedGeometry;
import net.minecraft.client.resources.model.sprite.TextureSlots;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.item.ItemStack;

import org.joml.Vector3f;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.mojang.blaze3d.platform.Transparency;
import com.mojang.serialization.MapCodec;

/**
 * Les statuettes des rôles et les objets de la partie : des modèles faits de triangles libres (« fabric:type » : « valcombe:maillage »), dont la
 * lumière est déjà peinte dans la texture, et la distance au joueur (« valcombe:distance »), qui choisit entre le
 * modèle détaillé et le modèle allégé.
 */
public final class Figurines {
	private Figurines() {
	}

	public static void init() {
		UnbakedModelDeserializer.register(Identifier.fromNamespaceAndPath("valcombe", "maillage"), (json, context) -> read(json));
		RangeSelectItemModelProperties.ID_MAPPER.put(Identifier.fromNamespaceAndPath("valcombe", "distance"), Distance.MAP_CODEC);
	}

	private record Mesh(TextureSlots.Data textureSlots, UnbakedGeometry geometry) implements UnbakedModel {
	}

	/** Lit un maillage ; un fichier abîmé est refusé ici, et le jeu montre son cube de secours au lieu de planter. */
	private static UnbakedModel read(JsonObject json) {
		int[] p = ints(json, "points");
		int[] uv = ints(json, "uv");
		int[] t = ints(json, "triangles");
		int n = p.length / 3;
		if (p.length % 3 != 0 || uv.length != 2 * n || t.length % 3 != 0 || Arrays.stream(t).anyMatch(i -> i < 0 || i >= n)) {
			throw new JsonParseException("Maillage de statuette incohérent");
		}
		UnbakedGeometry geometry = (slots, baker, state, name) -> {
			var material = baker.materials().resolveSlot(slots, "t", name);
			var sprite = material.sprite();
			var info = BakedQuad.MaterialInfo.of(material, Transparency.NONE, -1, null, 0);
			Vector3f[] v = new Vector3f[n];
			long[] w = new long[n];
			for (int i = 0; i < n; i++) {
				// Points en centièmes de seizième de bloc, texture en dix-millièmes.
				v[i] = new Vector3f(p[3 * i] / 1600f + 0.5f, p[3 * i + 1] / 1600f, p[3 * i + 2] / 1600f + 0.5f);
				w[i] = UVPair.pack(sprite.getU(uv[2 * i] / 10000f), sprite.getV(uv[2 * i + 1] / 10000f));
			}
			QuadCollection.Builder quads = new QuadCollection.Builder();
			for (int i = 0; i < t.length; i += 3) {
				int a = t[i];
				int b = t[i + 1];
				int c = t[i + 2];
				// Le jeu ne connaît que des quadrilatères : le dernier coin est doublé. Une seule direction pour tous, car l'ombre est peinte.
				quads.addUnculledFace(new BakedQuad(v[a], v[b], v[c], v[c], w[a], w[b], w[c], w[c], Direction.UP, info));
			}
			return quads.build();
		};
		return new Mesh(TextureSlots.parseTextureMap(json.getAsJsonObject("textures")), geometry);
	}

	private static int[] ints(JsonObject json, String key) {
		JsonArray a = json.getAsJsonArray(key);
		if (a == null) {
			throw new JsonParseException("Maillage de statuette sans « " + key + " »");
		}
		int[] r = new int[a.size()];
		for (int i = 0; i < r.length; i++) {
			r[i] = a.get(i).getAsInt();
		}
		return r;
	}

	/** Distance en blocs entre la caméra et l'objet affiché ; 0 dans un inventaire ou un écran. */
	private record Distance() implements RangeSelectItemModelProperty {
		static final MapCodec<Distance> MAP_CODEC = MapCodec.unit(new Distance());

		@Override
		public float get(ItemStack stack, ClientLevel level, ItemOwner owner, int seed) {
			var camera = Minecraft.getInstance().getCameraEntity();
			return owner == null || camera == null ? 0 : (float) Math.sqrt(owner.position().distanceToSqr(camera.getEyePosition()));
		}

		@Override
		public MapCodec<Distance> type() {
			return MAP_CODEC;
		}
	}
}
