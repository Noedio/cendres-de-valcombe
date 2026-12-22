package fr.valcombe.client.screen;

import com.google.gson.JsonObject;

import fr.valcombe.client.ClientState;
import fr.valcombe.client.hd.Hd;
import fr.valcombe.client.ui.Theme;

import java.util.ArrayList;
import java.util.List;

/**
 * « Ce qui s'est dit » : les accusations du jour et les dernières annonces publiques, pour réfléchir pendant que les
 * autres sont réveillés.
 */
public class DayScreen extends BookPages {
	public DayScreen() {
		super("Ce qui s'est dit");
	}

	@Override
	protected Chapter chapter() {
		return Chapter.RECIT;
	}

	@Override
	protected String nothing() {
		return "Rien n'a encore été annoncé.";
	}

	@Override
	protected List<Paragraph> story() {
		JsonObject v = view();
		List<Paragraph> out = new ArrayList<>();
		List<JsonObject> nominations = objects(ClientState.obj(v, "today"), "nominations");
		if (!nominations.isEmpty()) {
			out.add(new Paragraph("Les accusations du jour", Theme.WINE, true));
			for (JsonObject n : nominations) {
				int votes = ClientState.num(n, "votes", -1);
				out.add(new Paragraph(ClientState.str(n, "by") + " accuse " + ClientState.str(n, "target")
					+ (votes < 0 ? ", vote en cours." : " : " + votes + " voix."), Hd.BRONZE_INK, false));
			}
		}
		List<String> feed = strings(v, "feed");
		if (!feed.isEmpty()) {
			out.add(new Paragraph("Les annonces", Theme.WINE, true));
		}
		// La plus récente d'abord : c'est elle qu'on vient relire.
		for (int i = feed.size() - 1; i >= 0; i--) {
			String t = feed.get(i);
			out.add(new Paragraph(t, t.contains("meurt") || t.contains("mort") || t.contains("exécuté") ? Theme.BLOOD : Theme.INK, false));
		}
		return out;
	}
}
