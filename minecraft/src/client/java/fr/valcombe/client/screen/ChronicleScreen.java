package fr.valcombe.client.screen;

import fr.valcombe.client.hd.Hd;
import fr.valcombe.client.ui.Theme;

import java.util.ArrayList;
import java.util.List;

/**
 * Chronique d'une partie, dans le livre : nuits, morts, nominations et votes, page après page.
 * Sert à relire la dernière partie (« chronicle ») et, pour le Conteur, de journal de la partie en cours (« journal »).
 */
public class ChronicleScreen extends BookPages {
	private final String source;

	public ChronicleScreen() {
		this("chronicle");
	}

	public ChronicleScreen(String source) {
		super(source.equals("journal") ? "Journal de la partie" : "Chronique de la partie");
		this.source = source;
		// Le journal s'ouvre sur ce qui vient de se passer, la chronique sur le début de l'histoire.
		this.spread = source.equals("journal") ? -1 : 0;
	}

	@Override
	protected Chapter chapter() {
		return source.equals("journal") ? null : Chapter.RECIT;
	}

	@Override
	protected Runnable back() {
		return source.equals("journal") ? go(StorytellerScreen::new) : null;
	}

	@Override
	protected String nothing() {
		return source.equals("journal") ? "Rien encore dans le journal." : "Aucune partie terminée pour l'instant. La prochaine s'écrira ici.";
	}

	private static boolean isHeading(String raw) {
		return raw.startsWith("La nuit ") || raw.startsWith("Le jour ") || raw.startsWith("Mise en place");
	}

	@Override
	protected List<Paragraph> story() {
		List<Paragraph> out = new ArrayList<>();
		for (String raw : strings(view(), source)) {
			if (raw.startsWith("Mise en place : ")) {
				out.add(new Paragraph("Mise en place", Theme.WINE, true));
				String rest = raw.substring("Mise en place : ".length());
				out.add(new Paragraph(rest.isEmpty() ? "" : Character.toUpperCase(rest.charAt(0)) + rest.substring(1), Theme.INK, false));
				continue;
			}
			boolean heading = isHeading(raw);
			int color = heading ? Theme.WINE
				: raw.contains("meurt") || raw.contains("exécuté") ? Theme.BLOOD
				: raw.contains("vote") || raw.contains("voix") || raw.contains("accuse") || raw.contains("nomine") ? Hd.BRONZE_INK
				: raw.startsWith("Le Conteur") ? Hd.INK_SOFT
				: Theme.INK;
			out.add(new Paragraph(heading ? raw.replace(" tombe.", "").replace(" se lève.", "") : raw, color, heading));
		}
		return out;
	}
}
