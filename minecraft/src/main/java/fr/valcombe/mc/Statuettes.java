package fr.valcombe.mc;

import fr.valcombe.rules.Role;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Les statuettes des rôles dans le monde : le présentoir du mur (hub et salle d'attente du village), des étagères où
 * chaque rôle du script a sa statuette et son nom, et leur modèle pour la révélation de fin de partie. Un rôle créé dans
 * l'Atelier n'a pas de statuette : il garde son jeton. Avec les effets réduits, tous les rôles gardent leur jeton.
 * <p>
 * Le client choisit lui-même entre le modèle détaillé et les modèles allégés, selon la distance. Chaque entité a une
 * taille ({@code width}, {@code height}) : le jeu ne dessine pas celles qui sont hors du champ de vision.
 */
public final class Statuettes {
	/** Hauteur d'une statuette à l'échelle 1, en blocs, avec un peu d'air au-dessus. */
	static final double HEIGHT = 2.1;
	/** Largeur d'une statuette à l'échelle 1 (son socle, et ce qui dépasse). */
	static final double WIDTH = 1.25;
	private static final double SHELF = 0.14;
	private static final double MAX_SCALE = 0.8;
	private static final double MAX_SPACING = 1.5;

	/** Un pan de mur face au sud : milieu ({@code x}), bas ({@code y}), face du mur ({@code z}), largeur et hauteur libres. */
	public record Wall(double x, double y, double z, double width, double height) {
	}

	/** Le rangement de n statuettes sur un pan de mur. */
	record Layout(int rows, int perRow, double spacing, double scale) {
	}

	private Statuettes() {
	}

	/** Le modèle de la statuette de ce rôle, ou null (rôle créé). */
	public static String model(Role r) {
		return r.custom() ? null : "figurine_" + r.name().toLowerCase(Locale.ROOT);
	}

	/** Le nombre d'étagères qui donne les plus grandes statuettes ; une étagère de plus si elles n'y perdent presque rien, pour les espacer. */
	static Layout layout(int n, double width, double height) {
		Layout best = null;
		for (int rows = 1; rows <= Math.max(1, n); rows++) {
			int perRow = Math.max(1, (n + rows - 1) / rows);
			double spacing = Math.min(MAX_SPACING, width / perRow);
			double scale = Math.min(MAX_SCALE, Math.min((height / rows - SHELF) / HEIGHT, spacing / WIDTH));
			if (best == null || scale > best.scale() * 0.93 && best.scale() < MAX_SCALE) {
				best = new Layout(rows, perRow, spacing, scale);
			}
		}
		return best;
	}

	/**
	 * Les commandes qui posent le présentoir : une planche par étagère, puis chaque rôle et son nom.
	 *
	 * @param tags   les étiquettes des entités, telles qu'elles s'écrivent dans la commande ({@code Tags:["…"]})
	 * @param statues faux : des jetons à la place des statuettes (effets réduits)
	 */
	public static List<String> wall(List<Role> roles, Wall w, String tags, boolean statues) {
		List<String> out = new ArrayList<>();
		if (roles.isEmpty()) {
			return out;
		}
		Layout l = layout(roles.size(), w.width(), w.height());
		double rowHeight = w.height() / l.rows();
		double depth = WIDTH * l.scale();
		for (int row = 0; row < l.rows(); row++) {
			int first = row * l.perRow();
			int count = Math.min(l.perRow(), roles.size() - first);
			if (count <= 0) {
				break;
			}
			double floor = w.y() + (l.rows() - 1 - row) * rowHeight + SHELF;
			double length = count * l.spacing();
			out.add(String.format(Locale.ROOT, "summon minecraft:block_display %.3f %.3f %.3f {%s,view_range:0.5f,brightness:{sky:15,block:12},"
				+ "block_state:\"minecraft:spruce_planks\",transformation:{translation:[%.3ff,0f,0f],left_rotation:[0f,0f,0f,1f],"
				+ "right_rotation:[0f,0f,0f,1f],scale:[%.3ff,%.3ff,%.3ff]}}",
				w.x(), floor - SHELF, w.z(), tags, -length / 2, length, SHELF, depth));
			for (int i = 0; i < count; i++) {
				Role r = roles.get(first + i);
				double x = w.x() + (i - (count - 1) / 2.0) * l.spacing();
				String statue = statues ? model(r) : null;
				double size = statue != null ? l.scale() : l.scale() * 1.4;
				out.add(String.format(Locale.ROOT, "summon minecraft:item_display %.3f %.3f %.3f {%s,view_range:0.5f,width:%.2ff,height:%.2ff,"
					+ "billboard:\"%s\",brightness:{sky:15,block:15},%s,transformation:%s}",
					x, floor, w.z() + depth / 2, tags, depth * 1.5, HEIGHT * l.scale(), statue != null ? "fixed" : "vertical",
					item(statue != null ? statue : "jeton_" + r.modelSuffix()), standing(size, 0)));
				out.add(String.format(Locale.ROOT, "summon minecraft:text_display %.3f %.3f %.3f {%s,view_range:0.25f,line_width:200,background:0,"
					+ "brightness:{sky:15,block:15},transformation:{translation:[0f,0f,0f],left_rotation:[0f,0f,0f,1f],"
					+ "right_rotation:[0f,0f,0f,1f],scale:[0.38f,0.38f,0.38f]},text:{text:\"%s\",color:\"#F2D9A0\"}}",
					x, floor - SHELF + 0.02, w.z() + depth + 0.01, tags, esc(shortName(r))));
			}
		}
		return out;
	}

	/** Une transformation qui pose le bas du modèle à la hauteur de l'entité (un objet affiché est centré sur elle), tournée de {@code turn} radians. */
	static String standing(double scale, double turn) {
		return String.format(Locale.ROOT, "{translation:[0f,%.3ff,0f],left_rotation:[0f,%.3ff,0f,%.3ff],right_rotation:[0f,0f,0f,1f],"
			+ "scale:[%.3ff,%.3ff,%.3ff]}", scale / 2, Math.sin(turn / 2), Math.cos(turn / 2), scale, scale, scale);
	}

	static String item(String model) {
		return "item:{id:\"minecraft:paper\",count:1,components:{\"minecraft:item_model\":\"valcombe:" + model + "\"}}";
	}

	/** Le nom sans son article : « L'Aubergiste » → « Aubergiste ». */
	static String shortName(Role r) {
		return r.displayName.replaceFirst("^(Le |La |Les |L['’])", "");
	}

	private static String esc(String s) {
		return s.replace("\\", "").replace("\"", "'").replace("\n", " ");
	}
}
