package fr.valcombe.client.screen;

import com.google.gson.JsonObject;

import fr.valcombe.client.ClientState;
import fr.valcombe.client.MapHand;
import fr.valcombe.client.Vignettes;
import fr.valcombe.client.hd.Hd;
import fr.valcombe.client.hd.HdGrid;
import fr.valcombe.client.hd.HdScreen;
import fr.valcombe.client.hd.HdStyle;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * La palette de la main de l'atelier carte : tout ce qui se pose, en images (trônes et repères, puis les structures du
 * catalogue). Un clic le met en main et ferme l'écran.
 */
public class PaletteScreen extends HdScreen {
	/** Une case : ce qu'on prend, son nom, et son image (un objet du mod, ou la vignette d'une structure). */
	private record Tile(MapHand.Kind kind, String name, String id, String stamp, ItemStack icon) {
	}

	/** L'ordre des rayons du catalogue. */
	private static final List<String> SHELVES = List.of("maisons", "place", "decor", "perso");

	private HdGrid<Tile> grid;

	public PaletteScreen() {
		super("Ajouter à la carte");
	}

	@Override
	protected int[] panelSize() {
		return new int[] {430, 236};
	}

	/** La galerie, pour les tests en jeu. */
	public HdGrid<?> grid() {
		return grid;
	}

	private static Tile tool(MapHand.Kind kind, String name, String model) {
		ItemStack s = new ItemStack(Items.STICK);
		s.set(DataComponents.ITEM_MODEL, Identifier.fromNamespaceAndPath("valcombe", "outil_" + model));
		return new Tile(kind, name, null, null, s);
	}

	private static List<Tile> tiles(JsonObject d) {
		List<Tile> out = new ArrayList<>();
		out.add(tool(MapHand.Kind.TRONE, "Trône", "trone"));
		out.add(tool(MapHand.Kind.CERCLE, "Cercle de trônes", "trone"));
		out.add(tool(MapHand.Kind.MAISON, "Repère de maison", "maison"));
		out.add(tool(MapHand.Kind.SALLE, "Repère de la salle", "salle"));
		if (!ClientState.bool(d, "genere")) {
			out.add(tool(MapHand.Kind.CENTRE, "Centre de la place", "centre"));
		}
		List<JsonObject> all = objects(d, "catalogue");
		for (String shelf : SHELVES) {
			for (JsonObject s : all) {
				String c = ClientState.str(s, "categorie");
				if (shelf.equals(SHELVES.contains(c) ? c : "perso")) {
					out.add(new Tile(MapHand.Kind.STRUCTURE, ClientState.str(s, "nom"), ClientState.str(s, "id"),
						ClientState.str(s, "vignette"), null));
				}
			}
		}
		return out;
	}

	@Override
	protected void build() {
		JsonObject d = MapWorkshopScreen.data();
		int by = py + ph - 26;
		if (d == null || !MapHand.inWorkshop()) {
			button(px + pw - 110, by, 100, "Fermer", this::onClose);
			return;
		}
		grid = addRenderableWidget(new HdGrid<Tile>(px + 10, py + 14, pw - 20, ph - 46, 74, 82, 5, Tile::name)
			.items(tiles(d)).key("atelier-carte.palette").openOnClick().onActivate(t -> {
				onClose();
				MapHand.take(t.kind(), t.name(), t.id());
			}));
		grid.cell(PaletteScreen::cell);
		button(px + 10, by, 76, "Annuler", () -> send("vc annuler"));
		button(px + 90, by, 76, "Rétablir", () -> send("vc retablir"));
		if (ClientState.bool(d, "operateur")) {
			button(px + pw - 200, by, 92, "Enregistrer", () -> send("vc atelier carte enregistrer"));
		}
		button(px + pw - 104, by, 94, "La carte…", () -> minecraft.gui.setScreen(new MapWorkshopScreen()));
	}

	private static void cell(Hd hd, Tile t, int index, int x, int y, int w, int h, boolean hovered, boolean selected) {
		hd.fill(x, y, x + w, y + h, hovered ? 0x60D9B45A : 0x30FFFFFF);
		hd.frame(x, y, w, h, Math.max(1, hd.u(0.75)), hovered ? Hd.WINE : 0x805B4636);
		int text = hd.lineHeight(HdStyle.PETIT) + hd.u(4);
		int side = Math.min(w - hd.u(6), h - text - hd.u(4));
		int ix = x + (w - side) / 2;
		int iy = y + hd.u(3);
		if (t.icon() == null) {
			Vignettes.draw(hd, "structure:" + t.id(), t.stamp(), ix, iy, side, side);
		} else if (t.kind() == MapHand.Kind.CERCLE) {
			int s = side * 3 / 10;
			for (int i = 0; i < 6; i++) {
				double a = Math.PI * i / 3 - Math.PI / 2;
				icon(hd, t.icon(), ix + side / 2 - s / 2 + (int) (Math.cos(a) * side * 0.34),
					iy + side / 2 - s / 2 + (int) (Math.sin(a) * side * 0.34), s);
			}
		} else {
			int s = side * 8 / 10;
			icon(hd, t.icon(), ix + (side - s) / 2, iy + (side - s) / 2, s);
		}
		hd.textCentered(HdStyle.PETIT, hd.ellipsize(HdStyle.PETIT, t.name(), w - hd.u(4)), x + w / 2, y + h - text + hd.u(1),
			hovered ? Hd.WINE : Hd.INK);
	}

	private static void icon(Hd hd, ItemStack stack, int x, int y, int side) {
		var g = hd.graphics();
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		g.pose().scale(side / 16f, side / 16f);
		g.fakeItem(stack, 0, 0);
		g.pose().popMatrix();
	}
}
