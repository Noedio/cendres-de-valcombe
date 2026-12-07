package fr.valcombe.client.screen;

import fr.valcombe.client.ClientState;
import fr.valcombe.client.hd.Hd;
import fr.valcombe.client.hd.HdButton;
import fr.valcombe.client.hd.HdScreen;
import fr.valcombe.client.hd.HdStyle;
import fr.valcombe.client.hd.HdTextField;
import fr.valcombe.client.hd.HdToken;
import fr.valcombe.rules.Role;
import fr.valcombe.rules.Team;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;

import net.minecraft.client.gui.screens.Screen;

/**
 * Boîte de saisie haute résolution : ce que le joueur écrit (un message au Conteur, une note, un rappel, un nom de
 * script...) se tape ici, avec une aide, un compteur, Valider et Annuler, au lieu de tomber dans le chat de Minecraft
 * avec une commande déjà commencée. Le texte tapé survit aux nouvelles vues du serveur ; Échap ou Annuler ramène à
 * l'écran d'avant.
 * <p>
 * Plusieurs boutons de validation sont possibles (« Bien » et « Mal » pour un voyageur) ; des raccourcis ajoutent un
 * mot tout fait (« ivre », « protégé ») ; « Rôle… » insère le nom d'un rôle du script.
 */
public class TextInputScreen extends HdScreen {
	/** Un bouton de validation : son libellé, et la commande (sans « / ») faite du texte tapé. */
	public record Submit(String label, Function<String, String> command) {
	}

	private final String help;
	private final Supplier<Screen> back;
	private final List<Submit> submits = new ArrayList<>();
	private final List<String> chips = new ArrayList<>();
	private final String key;
	private String hint = "";
	private String initial = "";
	private int max = 240;
	private boolean allowEmpty;
	private boolean roles;
	/** Grille des rôles ouverte à la place du champ (le texte tapé est gardé). */
	private boolean pickingRole;
	private HdTextField field;

	/**
	 * @param title titre du panneau
	 * @param help  une ou deux phrases : à qui part le texte, ce qu'il deviendra
	 * @param back  l'écran où revenir (Annuler, Échap, après validation) ; null ferme simplement
	 */
	public TextInputScreen(String title, String help, Supplier<Screen> back) {
		super(title);
		this.help = help;
		this.back = back;
		this.key = "saisie:" + title;
	}

	/** « Montrer… » du Conteur : une information pour ce joueur seul, avec les noms des rôles du script à portée. */
	public static TextInputScreen show(String who, Supplier<Screen> back) {
		return new TextInputScreen("Montrer à " + who,
			"Ce que tu lui montres s'affiche en grand chez lui seul, et reste dans le journal de la partie.", back)
			.hint("L'information…").roles().submit("Montrer", t -> "vc montrer " + who + " " + t);
	}

	/** Indication grisée dans le champ vide. */
	public TextInputScreen hint(String text) {
		this.hint = text;
		return this;
	}

	/** Texte déjà en place à l'ouverture (une note existante, par exemple). */
	public TextInputScreen initial(String text) {
		this.initial = text == null ? "" : text;
		return this;
	}

	public TextInputScreen max(int length) {
		this.max = length;
		return this;
	}

	/** Valider un texte vide est permis (effacer une note). */
	public TextInputScreen allowEmpty() {
		this.allowEmpty = true;
		return this;
	}

	/** Ajoute un bouton de validation ; le premier répond aussi à Entrée. */
	public TextInputScreen submit(String label, Function<String, String> command) {
		submits.add(new Submit(label, command));
		return this;
	}

	/** Raccourcis : chacun ajoute son texte au champ. */
	public TextInputScreen chips(List<String> words) {
		chips.addAll(words);
		return this;
	}

	/** Bouton « Rôle… » : choisir un rôle du script insère son nom. */
	public TextInputScreen roles() {
		this.roles = true;
		return this;
	}

	@Override
	protected int[] panelSize() {
		if (pickingRole) {
			return new int[] {390, 250};
		}
		int rows = chipRows().size();
		return new int[] {360, 128 + rows * 22};
	}

	@Override
	protected void build() {
		if (pickingRole) {
			buildRoles();
			return;
		}
		// Le texte tapé est gardé par sa clé : une nouvelle vue du serveur reconstruit l'écran sans l'effacer.
		boolean fresh = field == null;
		// Un texte déjà en place plus long que la limite n'est jamais coupé sans qu'on le voie.
		max = Math.max(max, initial.length());
		field = addRenderableWidget(new HdTextField(px + 14, py + 50, pw - 28, 20, getTitle().getString())
			.maxLength(max).hint(hint).key(key));
		if (fresh && field.value().isEmpty() && !initial.isEmpty()) {
			field.value(initial);
		}
		field.onEnter(() -> send(0));
		setInitialFocus(field);
		int y = py + 92;
		for (List<String> row : chipRows()) {
			int x = px + 14;
			for (String chip : row) {
				int w = chipWidth(chip);
				button(x, y, w, chip, () -> append(chip)).style(HdStyle.PETIT);
				x += w + 4;
			}
			y += 22;
		}
		int by = py + ph - 26;
		button(px + 14, by, 90, "Annuler", this::onClose).key("saisie:annuler");
		int x = px + pw - 14;
		for (int i = submits.size() - 1; i >= 0; i--) {
			Submit s = submits.get(i);
			int w = Math.max(90, chipWidth(s.label()) + 10);
			x -= w;
			int index = i;
			HdButton b = button(x, by, w, s.label(), () -> send(index));
			if (i == 0) {
				b.primary();
			}
			x -= 6;
		}
		if (roles) {
			button(px + 110, by, 80, "Rôle…", () -> {
				pickingRole = true;
				rebuildSoon();
			}).tooltip("Insère le nom d'un rôle du script");
		}
	}

	/** Grille des rôles du script (tous les rôles hors script) ; un clic insère son nom et revient au champ. */
	private void buildRoles() {
		List<String> script = strings(ClientState.obj(view(), "script"), "roles");
		List<Role> list = script.isEmpty() ? Role.all()
			: Role.all().stream().filter(r -> script.contains(r.name())).toList();
		for (int i = 0; i < list.size(); i++) {
			Role r = list.get(i);
			int x = px + 24 + (i % 12) * 30;
			int y = py + 30 + (i / 12) * 30;
			token(new HdToken(x, y, 28, "", r.name(), Team.of(r).name(), true, false, () -> {
				append(r.displayName);
				pickingRole = false;
				rebuildSoon();
			}).tooltip(r.displayName + ", " + r.type.displayName));
		}
		button(px + pw - 92, py + ph - 26, 80, "Retour", () -> {
			pickingRole = false;
			rebuildSoon();
		});
	}

	@Override
	protected void drawHd(Hd hd) {
		if (pickingRole) {
			hd.text(HdStyle.TEXTE, "Choisis le rôle à insérer :", hd.px(px + 14), hd.px(py + 10), Hd.INK);
			return;
		}
		hd.paragraph(HdStyle.TEXTE, help, hd.px(px + 14), hd.px(py + 10), hd.px(pw - 28), Hd.INK, hd.px(36));
		if (field != null) {
			int n = field.value().length();
			hd.textRight(HdStyle.PETIT, n + " / " + max, hd.px(px + pw - 14), hd.px(py + 74), n >= max ? Hd.WINE : Hd.INK_SOFT);
			if (!allowEmpty && field.value().isBlank()) {
				hd.text(HdStyle.PETIT, "Écris quelque chose pour valider.", hd.px(px + 14), hd.px(py + 74), Hd.INK_SOFT);
			}
		}
	}

	private void append(String word) {
		String v = field.value();
		String sep = v.isEmpty() || v.endsWith(" ") ? "" : " ";
		field.value((v + sep + word).length() <= max ? v + sep + word : v);
		setFocused(field);
	}

	private void send(int index) {
		if (index >= submits.size() || field == null) {
			return;
		}
		String text = field.value().strip();
		if (text.isEmpty() && !allowEmpty) {
			return;
		}
		String command = submits.get(index).command().apply(text);
		HdTextField.forget(key);
		if (command != null && !command.isBlank()) {
			ClientState.send(command);
		}
		leave();
	}

	@Override
	public void onClose() {
		if (pickingRole) {
			pickingRole = false;
			rebuildSoon();
			return;
		}
		HdTextField.forget(key);
		leave();
	}

	private void leave() {
		minecraft.gui.setScreen(back == null ? null : back.get());
	}

	/** Les raccourcis rangés en rangées qui tiennent dans le panneau (trois au plus). */
	private List<List<String>> chipRows() {
		List<List<String>> rows = new ArrayList<>();
		int room = 360 - 28;
		List<String> row = new ArrayList<>();
		int used = 0;
		for (String c : chips) {
			int w = chipWidth(c) + 4;
			if (!row.isEmpty() && used + w > room) {
				rows.add(row);
				row = new ArrayList<>();
				used = 0;
				if (rows.size() == 3) {
					return rows;
				}
			}
			row.add(c);
			used += w;
		}
		if (!row.isEmpty()) {
			rows.add(row);
		}
		return rows;
	}

	private static int chipWidth(String label) {
		return Math.max(44, label.length() * 6 + 16);
	}
}
