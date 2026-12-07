package fr.valcombe.client.screen.atelier;

import fr.valcombe.client.hd.Hd;
import fr.valcombe.client.hd.HdButton;
import fr.valcombe.client.hd.HdScreen;
import fr.valcombe.client.hd.HdStyle;
import fr.valcombe.client.hd.HdTextField;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Supplier;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;

/**
 * Les gestes de WorldEdit qui demandent un réglage (Remplir, Remplacer, Murs, Étendre, Déplacer, Empiler), dans un
 * panneau en français au lieu du chat et de sa syntaxe anglaise : on cherche un bloc par son nom affiché (« chêne »,
 * « pierre taillée »), ou on donne un nombre et une direction (« 5 », « Vers le haut »).
 */
public class WorldEditToolScreen extends HdScreen {
	/** Ce que demande le geste. */
	public enum Kind {
		/** Un bloc : Remplir, Murs. */
		BLOCK,
		/** Deux blocs : Remplacer. */
		REPLACE,
		/** Un nombre et une direction : Étendre, Déplacer, Empiler. */
		SHIFT
	}

	private record Entry(String id, String name, String folded) {
	}

	private record Dir(String label, String worldEdit) {
	}

	private static final List<Dir> DIRS = List.of(new Dir("Vers le haut", "up"), new Dir("Vers le bas", "down"),
		new Dir("Devant moi", "forward"), new Dir("Derrière moi", "back"), new Dir("À ma gauche", "left"),
		new Dir("À ma droite", "right"));
	private static final int MATCHES = 10;
	private static List<Entry> blocks;

	private final Kind kind;
	private final String command;
	private final String help;
	private final Supplier<Screen> back;
	private final String key;
	/** Blocs choisis : [0] le bloc (ou celui à remplacer), [1] celui qui le remplace. */
	private final Entry[] chosen = new Entry[2];
	/** Case du choix en cours (Remplacer : 0 ou 1). */
	private int slot;
	private Dir dir = DIRS.get(0);
	private HdTextField field;

	/**
	 * @param command la commande WorldEdit sans ses réglages, telle qu'elle part au serveur (« /set », « /move »)
	 */
	public WorldEditToolScreen(String title, Kind kind, String command, String help, Supplier<Screen> back) {
		super(title);
		this.kind = kind;
		this.command = command;
		this.help = help;
		this.back = back;
		this.key = "outil:" + command;
	}

	@Override
	protected int[] panelSize() {
		return new int[] {380, kind == Kind.SHIFT ? 150 : 220};
	}

	@Override
	protected void build() {
		int x = px + 14;
		int w = pw - 28;
		int y = py + 30;
		if (kind == Kind.SHIFT) {
			field = addRenderableWidget(new HdTextField(x, y, 70, 20, "Nombre de blocs").maxLength(3)
				.filter(s -> s.chars().allMatch(Character::isDigit)).hint("Blocs").key(key)
				.responder(s -> rebuildSoon()));
			field.onEnter(this::apply);
			setInitialFocus(field);
			int bw = (w - 8) / 3;
			for (int i = 0; i < DIRS.size(); i++) {
				Dir d = DIRS.get(i);
				HdButton b = button(x + (i % 3) * (bw + 4), y + 28 + (i / 3) * 22, bw, (d == dir ? "✔ " : "") + d.label(), () -> {
					dir = d;
					rebuildSoon();
				});
				b.key("dir:" + d.worldEdit());
			}
		} else {
			if (kind == Kind.REPLACE) {
				int half = (w - 4) / 2;
				button(x, y, half, (slot == 0 ? "▶ " : "") + "Remplacer : " + label(chosen[0]), () -> {
					slot = 0;
					rebuildSoon();
				}).key("case:0");
				button(x + half + 4, y, half, (slot == 1 ? "▶ " : "") + "par : " + label(chosen[1]), () -> {
					slot = 1;
					rebuildSoon();
				}).key("case:1");
				y += 24;
			}
			field = addRenderableWidget(new HdTextField(x, y, w, 20, "Chercher un bloc").maxLength(40)
				.hint("Chercher un bloc par son nom (pierre, chêne, laine rouge…)").key(key)
				.responder(s -> rebuildSoon()));
			setInitialFocus(field);
			List<Entry> found = search(field.value());
			int bw = (w - 4) / 2;
			int top = y + 26;
			for (int i = 0; i < found.size(); i++) {
				Entry e = found.get(i);
				boolean on = e.equals(chosen[slot]);
				button(x + (i % 2) * (bw + 4), top + (i / 2) * 20, bw, (on ? "✔ " : "") + e.name(), () -> {
					chosen[slot] = e;
					if (kind == Kind.REPLACE && slot == 0 && chosen[1] == null) {
						slot = 1; // le premier bloc choisi, on passe au second
						HdTextField.forget(key);
					}
					rebuildSoon();
				}).tooltip(e.id()).key("bloc:" + e.id());
			}
			field.onEnter(() -> {
				if (!found.isEmpty() && chosen[slot] == null) {
					chosen[slot] = found.get(0);
					if (kind == Kind.REPLACE && slot == 0 && chosen[1] == null) {
						slot = 1; // comme au clic : on passe au bloc qui remplace
						HdTextField.forget(key);
					}
					rebuildSoon();
				} else {
					apply();
				}
			});
		}
		int by = py + ph - 26;
		button(px + 14, by, 90, "Annuler", this::onClose);
		HdButton ok = button(px + pw - 124, by, 110, "Appliquer", this::apply);
		if (ready()) {
			ok.primary();
		} else {
			ok.disabled();
		}
	}

	@Override
	protected void drawHd(Hd hd) {
		hd.paragraph(HdStyle.PETIT, help, hd.px(px + 14), hd.px(py + 10), hd.px(pw - 28), Hd.INK, hd.px(18));
		if (kind != Kind.SHIFT && field != null && !field.value().isBlank() && search(field.value()).isEmpty()) {
			hd.text(HdStyle.PETIT, "Aucun bloc ne porte ce nom.", hd.px(px + 14), hd.px(py + 30 + (kind == Kind.REPLACE ? 24 : 0) + 28),
				Hd.INK_SOFT);
		}
	}

	private boolean ready() {
		return switch (kind) {
			case SHIFT -> field != null && !field.value().isEmpty() && Integer.parseInt(field.value()) > 0;
			case BLOCK -> chosen[0] != null;
			case REPLACE -> chosen[0] != null && chosen[1] != null;
		};
	}

	private void apply() {
		if (!ready()) {
			return;
		}
		String args = switch (kind) {
			case SHIFT -> Integer.parseInt(field.value()) + " " + dir.worldEdit();
			case BLOCK -> chosen[0].id();
			case REPLACE -> chosen[0].id() + " " + chosen[1].id();
		};
		HdTextField.forget(key);
		minecraft.player.connection.sendCommand(command + " " + args);
		minecraft.gui.setScreen(back.get());
	}

	@Override
	public void onClose() {
		HdTextField.forget(key);
		minecraft.gui.setScreen(back.get());
	}

	private static String label(Entry e) {
		return e == null ? "…" : e.name();
	}

	/** Les blocs dont le nom affiché (ou l'identifiant) contient le texte, les plus courts d'abord. */
	private static List<Entry> search(String text) {
		String q = AtelierKit.fold(text).strip();
		if (q.isEmpty()) {
			return List.of();
		}
		List<Entry> out = new ArrayList<>();
		for (Entry e : all()) {
			if (e.folded().contains(q) || e.id().contains(q)) {
				out.add(e);
			}
		}
		out.sort(Comparator.comparingInt((Entry e) -> e.folded().startsWith(q) ? 0 : 1).thenComparingInt(e -> e.name().length()));
		return out.size() > MATCHES ? out.subList(0, MATCHES) : out;
	}

	private static List<Entry> all() {
		if (blocks == null) {
			List<Entry> list = new ArrayList<>();
			for (Block b : BuiltInRegistries.BLOCK) {
				String id = BuiltInRegistries.BLOCK.getKey(b).toString();
				String name = b.getName().getString();
				list.add(new Entry(id, name, AtelierKit.fold(name)));
			}
			blocks = list;
		}
		return blocks;
	}
}
