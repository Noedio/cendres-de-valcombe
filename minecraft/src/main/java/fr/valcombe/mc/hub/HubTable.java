package fr.valcombe.mc.hub;

import fr.valcombe.mc.games.GameCard;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * La table de la partie, face au point d'arrivée du hub : le village en miniature, douze maisons autour de sa tour. Une
 * lanterne s'allume au-dessus d'une maison à chaque inscription ; l'enseigne pendue au-dessus dit où en est la partie
 * et la seule chose à faire. Ici, seulement les commandes de pose : {@link Hub} les lance.
 */
final class HubTable {
	/** Le milieu de la table, au nord de la dalle dorée : on s'inscrit les yeux sur elle. */
	static final double X = HubHall.JOIN_X + 0.5;
	static final double Z = HubHall.TABLE_Z + 0.5;
	/** Le modèle fait 24 pixels de large et 12 de haut, à l'échelle 1. */
	private static final double SCALE = 1.6;
	/** Le pied s'enfonce un peu dans le sol : on regarde le village d'en haut, pas à hauteur d'yeux. */
	private static final double SINK = 0.36;
	/** Le cercle des maisons et la hauteur des lanternes, en pixels du modèle. */
	private static final double RING = 8.1;
	private static final double LIGHT_Y = 15.9;
	private static final double LIGHT = 0.32;
	static final int HOUSES = 12;
	/** Assez haut pour ne cacher ni les statuettes du mur, ni leur panneau, à qui arrive. */
	static final double SIGN_Y = 4.0;

	private HubTable() {
	}

	/** Le nombre de lanternes allumées pour {@code players} inscrits : une par joueur, et un second cercle après douze. */
	static int lights(int players) {
		return Math.max(0, Math.min(players, 2 * HOUSES));
	}

	/** Ce que dit l'enseigne : le nom de la partie, ses inscrits, puis la prochaine chose à faire. */
	static String[] sign(GameCard c) {
		String next = switch (c.status()) {
			case OUVERTE -> c.lobby() >= c.places() ? "La table est pleine : viens regarder la partie"
				: "Avance sur la dalle dorée pour t'inscrire";
			case EN_COURS, EN_PAUSE -> "La partie se joue : clique sa fiche pour la regarder";
			case SUSPENDUE -> "La partie reprendra où elle en était";
		};
		return new String[] {c.name(), c.playersLine(), next};
	}

	/** La table et ses lanternes. {@code tags} : les étiquettes SNBT de la pose. */
	static List<String> commands(int players, double feet, String tags) {
		List<String> out = new ArrayList<>();
		out.add(String.format(Locale.ROOT,
			"summon minecraft:item_display %.3f %.3f %.3f {%s,width:3f,height:2f,view_range:2f,brightness:{sky:15,block:14},"
				+ "item:{id:\"minecraft:paper\",count:1,components:{\"minecraft:item_model\":\"valcombe:objet_table_hub\"}},"
				+ "transformation:{translation:[0f,%.3ff,0f],left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f],"
				+ "scale:[%.3ff,%.3ff,%.3ff]}}",
			X, feet, Z, tags, SCALE / 2 - SINK, SCALE, SCALE, SCALE));
		for (int i = 0; i < lights(players); i++) {
			// Le premier cercle au-dessus des maisons, en commençant côté dalle ; le second plus haut, entre elles.
			boolean second = i >= HOUSES;
			double a = (i % HOUSES + (second ? 0.5 : 0)) * 2 * Math.PI / HOUSES;
			double r = RING / 16 * SCALE;
			double y = feet - SINK + LIGHT_Y / 16 * SCALE + (second ? 0.25 : 0);
			out.add(String.format(Locale.ROOT,
				"summon minecraft:block_display %.3f %.3f %.3f {%s,width:1f,height:1f,brightness:{sky:15,block:15},"
					+ "block_state:{id:\"minecraft:lantern\"},transformation:{translation:[%.3ff,0f,%.3ff],left_rotation:[0f,0f,0f,1f],"
					+ "right_rotation:[0f,0f,0f,1f],scale:[%.3ff,%.3ff,%.3ff]}}",
				X + Math.sin(a) * r, y, Z + Math.cos(a) * r, tags, -LIGHT / 2, -LIGHT / 2, LIGHT, LIGHT, LIGHT));
		}
		return out;
	}
}
