package fr.valcombe.client.screen;

import com.google.gson.JsonObject;

import fr.valcombe.client.ClientConfig;
import fr.valcombe.client.ClientState;
import fr.valcombe.client.hd.BookButton;
import fr.valcombe.client.hd.Hd;
import fr.valcombe.client.hd.HdButton;
import fr.valcombe.client.hd.HdStyle;
import fr.valcombe.client.hd.HdTabs;
import fr.valcombe.client.hd.HdToggle;
import fr.valcombe.client.hd.HdToken;
import fr.valcombe.client.ui.Theme;
import fr.valcombe.rules.Role;

import java.util.ArrayList;
import java.util.List;


/**
 * Pupitre du Conteur, un livre à lui : page de gauche le grimoire (ou les inscrits), page de droite les actions, rangées
 * par moment de la partie (mise en place, nuit, jour, parole, fin), un signet par moment. Quand les actions ne tiennent pas en hauteur (petite fenêtre, journée chargée), elles se resserrent,
 * puis leur colonne défile à la molette.
 */
public class StorytellerScreen extends BookScreen {
	/** Une action de la colonne ; on non nul en fait un interrupteur (« libellé : oui/non »). */
	private record Entry(String label, Runnable run, boolean gap, Boolean on) {
		Entry(String label, Runnable run, boolean gap) {
			this(label, run, gap, null);
		}
	}

	private static final String[] THEMES = {"gothique", "monastere", "port"};
	private static final String[] THEME_NAMES = {"gothique", "monastère", "port"};
	private static final String[] TABS = {"Partie", "Nuit", "Jour", "Parole", "Fin"};
	/** Texte de tête (bluffs, orateur, note de partie) et avertissement de répartition. */
	private static final HdStyle HEAD = HdStyle.TEXTE.size(10);
	private static final int HEAD_LINES = 3;
	private static int theme;
	/** Onglet choisi ; -1 : celui du moment de la partie. */
	private static int tab = -1;
	/** Action dangereuse en attente d'un second clic (arrêt, victoire). */
	private static String armed;
	/** Première action montrée quand la colonne défile. */
	private int first;

	// Mise en page calculée par build(), reprise par drawHd() et la molette (unités d'interface).
	private int colX;
	private int colTop;
	private int colBottom;
	private int colShown;
	private int colTotal;
	/** Haut du texte de tête ; vrai si le mode du Conteur tient sur la ligne de la phase. */
	private int headTop;
	private boolean modeInline;
	/** Minuteur en cours de l'onglet Jour (une ligne au-dessus de la colonne), ou null. */
	private JsonObject dayTimer;
	/** Barre fixe sous la colonne (Pause, Ma voix à tous) : elle ne défile pas avec les actions. */
	private final List<Entry> bar = new ArrayList<>();
	/** Hauteur de la ligne du minuteur, en unités. */
	private static final int TIMER_H = 34;

	public StorytellerScreen() {
		super("Pupitre du Conteur");
	}

	@Override
	protected Chapter chapter() {
		return null;
	}

	/** Pendant la partie, les signets prennent la place du titre. */
	@Override
	protected boolean titled() {
		return lobby();
	}

	/** L'emblème d'une action du Conteur. */
	private static String icon(String label) {
		String[][] table = {
			{"Quitter le rôle", "voyageur"}, {"Devenir", "e_livre"}, {"Ajouter", "e_masque"}, {"Retirer", "e_masque"}, {"Mélanger", "e_ancre"},
			{"Lancer le vote", "e_main"}, {"Lancer", "e_etoile"}, {"Figures", "e_bouclier"}, {"Imposer", "e_masque"}, {"Distribution", "e_masque"},
			{"Réglages", "e_cle"}, {"Durées", "e_lanterne"}, {"Accueillir", "voyageur"}, {"Ordre", "e_lune"}, {"Rôles trompeurs", "mouchard"},
			{"Journal", "e_livre"}, {"Note", "e_plume"}, {"Reprendre", "e_soleil"}, {"Mettre", "e_lanterne"}, {"Convoquer", "e_corbeau"},
			{"Renvoyer", "e_corbeau"}, {"Faire tomber", "e_lune"}, {"Nuit", "e_lune"}, {"Étape", "e_lune"}, {"Passer", "e_lune"},
			{"Annuler", "e_main"}, {"Vote", "e_main"}, {"Rassembler", "e_cloche"}, {"Discussion", "commere"}, {"Prolonger", "e_lanterne"},
			{"Clore les", "e_main"}, {"Ouvrir", "e_epee"}, {"Fermer", "e_epee"}, {"Gracier", "e_coeur"}, {"Exécuter", "e_epee"}, {"Clore", "e_soleil"},
			{"Donner", "e_cloche"}, {"Tour", "e_cloche"}, {"Temps", "e_lanterne"}, {"Arrêter", "e_cloche"},
			{"Victoire du bien", "e_soleil"}, {"Victoire du mal", "goule"},
		};
		String l = label.replace("Confirmer : ", "");
		for (String[] t : table) {
			if (l.startsWith(t[0])) {
				return t[1];
			}
		}
		return "e_etoile";
	}

	private static int currentTab() {
		if (tab >= 0) {
			return tab;
		}
		return switch (ClientState.phase()) {
			case "NIGHT", "READY" -> 1; // avant la première nuit : remise des rôles, puis la nuit à faire tomber
			case "DAY" -> 2;
			default -> 0;
		};
	}

	/** Bouton à confirmer : le premier clic l'arme, le second lance la commande. */
	private Entry confirm(String label, String command, boolean gap) {
		boolean ready = command.equals(armed);
		return new Entry(ready ? "Confirmer : " + label : label, () -> {
			if (ready) {
				armed = null;
				send(command);
			} else {
				armed = command;
				rebuildSoon();
			}
		}, gap);
	}

	/** Bord gauche et largeur de la zone de gauche (grimoire, inscrits, textes). */
	private int leftX() {
		return lx;
	}

	private int leftW() {
		return cw;
	}

	private static boolean lobby() {
		return ClientState.phase().equals("LOBBY");
	}

	private int contentTop() {
		return top - 1;
	}

	private static String modeLabel(JsonObject v) {
		return "HUMAIN".equals(ClientState.str(v, "mode")) ? "Conteur humain" : "Conteur automatique";
	}

	private static String phaseLine(JsonObject v) {
		return phaseLabel() + (ClientState.bool(v, "suspended") ? " (en suspens)" : ClientState.bool(v, "paused") ? " (en pause)" : "");
	}

	@Override
	protected void buildPages() {
		JsonObject v = view();
		boolean lobby = lobby();
		boolean isSt = ClientState.bool(v, "isStoryteller");
		boolean paused = ClientState.bool(v, "paused");
		String phase = ClientState.phase();
		colX = rx;
		dayTimer = null;
		bar.clear();

		List<Entry> col = new ArrayList<>();
		if (lobby) {
			col.add(new Entry(isSt ? "Quitter le rôle de Conteur" : "Devenir le Conteur", () -> send("vc conteur"), false));
			col.add(new Entry("Ajouter 1 joueur fictif", () -> send("vc bots 1"), false));
			col.add(new Entry("Ajouter 4 joueurs fictifs", () -> send("vc bots 4"), false));
			col.add(new Entry("Retirer les fictifs", () -> send("vc bots retirer"), false));
			col.add(new Entry("Mélanger les places", () -> send("vc melanger"), false));
			col.add(new Entry("Lancer (automatique)", () -> send("vc lancer auto"), true));
			col.add(new Entry("Lancer (Conteur humain)", () -> send("vc lancer humain"), false));
			col.add(new Entry("Figures neutres…", () -> minecraft.gui.setScreen(new FiguresScreen()), false));
			col.add(new Entry("Imposer des rôles…", () -> minecraft.gui.setScreen(new DistributionScreen()), false));
			col.add(new Entry("Réglages de la nuit…", () -> minecraft.gui.setScreen(new SettingsScreen()), true));
			col.add(new Entry("Durées et minuteurs…", () -> minecraft.gui.setScreen(new DurationsScreen()), false));
			int half = (cw - 4) / 2;
			button(lx, bottom - 37, cw, "Éditer le script", () -> minecraft.gui.setScreen(new ScriptScreen()));
			// Un nouveau village est envoyé à la partie : son monde est remis à neuf, puis le village y est bâti. Un second
			// clic le confirme.
			String build = "vc carte construire " + THEMES[theme];
			boolean ready = build.equals(armed);
			button(lx, bottom - 16, half, ready ? "Confirmer" : "Nouveau village", () -> {
				if (!ready) {
					armed = build;
					rebuildSoon();
					return;
				}
				armed = null;
				send(build);
				onClose();
			}).tooltip(ready ? "Le monde de la partie est remis à neuf, puis le village " + THEME_NAMES[theme] + " y est bâti."
				: "Remet le monde de la partie à neuf et y bâtit un village du thème choisi, à la place de la carte actuelle "
					+ "(second clic pour confirmer).");
			button(lx + cw - half, bottom - 16, half, "Thème : " + THEME_NAMES[theme], () -> {
				theme = (theme + 1) % THEMES.length;
				rebuildSoon();
			});
		} else {
			int t = currentTab();
			// Onglets : un par moment de la partie.
			addRenderableWidget(new HdTabs(px + 20, py - 12, pw - 40, 17, List.of(TABS), t).onChange(i -> {
				tab = i;
				armed = null;
				first = 0;
				rebuildSoon();
			}));
			// En suspens (joueurs au hub, horloge gelée) : le même bouton reprend la partie et rappelle ses joueurs.
			boolean suspended = ClientState.bool(v, "suspended");
			String pause = suspended ? "Reprendre la partie en suspens" : paused ? "Reprendre la partie" : "Mettre en pause";
			String pauseCmd = suspended ? "vc partie reprendre" : "vc pause";
			switch (t) {
				case 0 -> {
					boolean over = ClientConfig.get().rolesAuDessus;
					col.add(new Entry("Rôles affichés", () -> {
						ClientConfig.get().rolesAuDessus = !over;
						ClientConfig.get().save();
						rebuildSoon();
					}, false, over));
					col.add(new Entry("Accueillir un voyageur", () -> minecraft.gui.setScreen(new TextInputScreen(
						"Accueillir un voyageur", "Le nom du joueur connecté qui rejoint la partie, puis son camp.",
						StorytellerScreen::new).hint("Nom du joueur…").max(16)
						.submit("Camp du bien", who -> "vc voyageur " + who + " bien")
						.submit("Camp du mal", who -> "vc voyageur " + who + " mal")), false));
					col.add(new Entry("Réglages de la nuit…", () -> minecraft.gui.setScreen(new SettingsScreen()), false));
					col.add(new Entry("Durées et minuteurs…", () -> minecraft.gui.setScreen(new DurationsScreen()), false));
					col.add(new Entry("Ordre de réveil…", () -> minecraft.gui.setScreen(new OrderScreen()), false));
					if ("HUMAIN".equals(ClientState.str(v, "mode"))) {
						String pol = ClientState.str(ClientState.obj(v, "policies"), "misregister");
						String next = "HASARD".equals(pol) ? "toujours" : "TOUJOURS".equals(pol) ? "jamais" : "hasard";
						// Espion, Reclus... : leur rôle peut apparaître autre qu'il n'est ; le Conteur choisit quand.
						col.add(new Entry("Rôles trompeurs : " + ("TOUJOURS".equals(pol) ? "toujours" : "JAMAIS".equals(pol) ? "jamais" : "au hasard"),
							() -> send("vc consigne enregistrement " + next), false));
					}
					col.add(new Entry("Journal de la partie…", () -> minecraft.gui.setScreen(new ChronicleScreen("journal")), true));
					String gameNote = ClientState.str(v, "gameNote");
					col.add(new Entry("Note de partie", () -> minecraft.gui.setScreen(new TextInputScreen("Note de partie",
							"Ta note de Conteur pour cette partie, gardée dans le journal. La nouvelle remplace l'ancienne.",
						StorytellerScreen::new).initial(gameNote).hint("La note…").submit("Noter", text -> "vc note partie " + text)), false));
					col.add(new Entry(pause, () -> send(pauseCmd), true));
					if (!suspended) {
						// Tout le monde au hub, la partie reprendra là où elle en est (second clic pour confirmer).
						col.add(confirm("Mettre en suspens", "vc partie suspendre", false));
					}
				}
				case 1 -> {
					if (phase.equals("READY") && "HUMAIN".equals(ClientState.str(v, "mode"))) {
						col.add(new Entry("Distribution des rôles…", () -> minecraft.gui.setScreen(new DistributionScreen()), false));
						// Remise des rôles : le Conteur reçoit chaque joueur dans la salle de convocation.
						int left = v.has("unbriefed") ? v.getAsJsonArray("unbriefed").size() : 0;
						String here = ClientState.str(v, "summoned");
						// Le nombre de joueurs à recevoir entre parenthèses, comme sur la tablette : le libellé tient sur le bouton.
						col.add(new Entry(left > 0 ? "Convoquer le suivant (" + left + ")" : "Convoquer le suivant",
							() -> send("vc convoquer suivant"), false));
						if (here != null && !here.isEmpty()) {
							col.add(new Entry("Renvoyer " + here + " au village", () -> send("vc convoquer fin"), false));
						}
					}
					if (!phase.equals("NIGHT")) {
						col.add(new Entry("Faire tomber la nuit", () -> {
							send("vc nuit");
							tab = -1;
						}, false));
					} else {
						col.add(new Entry("Nuit pas à pas…", () -> minecraft.gui.setScreen(new NightScreen()), false));
						col.add(new Entry("Étape précédente", () -> send("vc precedent"), false));
						col.add(new Entry(ClientState.bool(v, "waitingNext") ? "Étape suivante" : "Passer l'étape",
							() -> send("vc suivant"), ClientState.bool(v, "waitingNext")));
						col.add(new Entry("Ordre de réveil…", () -> minecraft.gui.setScreen(new OrderScreen()), false));
					}
					col.add(new Entry(pause, () -> send(pauseCmd), true));
				}
				case 2 -> {
					if (phase.equals("DAY") && ClientState.bool(v, "dayOver")) {
						// Crépuscule : la journée est close, il ne reste qu'à faire tomber la nuit.
						col.add(new Entry("Faire tomber la nuit", () -> {
							send("vc nuit");
							tab = -1;
						}, false));
						bar.add(new Entry(pause, () -> send(pauseCmd), false));
					} else if (phase.equals("DAY")) {
						boolean open = ClientState.bool(v, "nominationsOpen");
						JsonObject vote = ClientState.obj(v, "vote");
						JsonObject today = ClientState.obj(v, "today");
						// Bloc « Vote en cours » en tête (son titre est dans la tête du pupitre) : ce qui presse est en haut.
						if (vote != null) {
							if ("DEFENSE".equals(ClientState.str(vote, "stage"))) {
								col.add(new Entry("Lancer le vote", () -> send("vc voter"), false));
							}
							col.add(new Entry("Annuler le vote", () -> send("vc vote annuler"), false));
						}
						if (ClientState.bool(v, "waitingNextVote")) {
							col.add(new Entry("Vote suivant", () -> send("vc voter"), false));
						}
						col.add(new Entry("Rassembler le village", () -> send("vc rassembler"), !col.isEmpty()));
						String here = ClientState.str(v, "summoned");
						if (here != null && !here.isEmpty()) {
							col.add(new Entry("Renvoyer " + here + " au village", () -> send("vc convoquer fin"), false));
						}
						col.add(new Entry("Discussion libre (5 min)", () -> send("vc discussion 5"), false));
						col.add(new Entry("Prolonger d'une minute", () -> send("vc prolonger 1"), false));
						if (ClientState.bool(v, "council")) {
							if (!ClientState.bool(v, "councilVoting")) {
								col.add(new Entry(open ? "Clore les accusations et voter" : "Ouvrir le Conseil",
									() -> send("vc nominations " + (open ? "fermer" : "ouvrir")), true));
							}
						} else {
							col.add(new Entry(open ? "Fermer les nominations" : "Ouvrir les nominations",
								() -> send("vc nominations " + (open ? "fermer" : "ouvrir")), true));
						}
						// Le minuteur tient en une ligne au-dessus de la colonne (temps restant et ses trois gestes).
						dayTimer = ClientState.obj(v, "timer");
						String block = ClientState.str(today, "block");
						if (block != null && !block.isEmpty() && vote == null) {
							col.add(new Entry("Gracier " + block, () -> send("vc gracier"), false));
						}
						col.add(new Entry(block != null && !block.isEmpty() ? "Exécuter et clore le jour" : "Clore la journée",
							() -> send("vc finjour"), true));
						boolean all = ClientState.bool(v, "broadcast");
						bar.add(new Entry(paused ? "Reprendre" : suspended ? "Reprendre" : "Pause", () -> send(pauseCmd), false));
						bar.add(new Entry("Ma voix à tous", () -> send("vc diffusion"), false, all));
					} else {
						col.add(new Entry("Clore la journée", () -> send("vc finjour"), false));
						bar.add(new Entry(pause, () -> send(pauseCmd), false));
					}
				}
				case 3 -> {
					JsonObject speech = ClientState.obj(v, "speech");
					int secs = speech == null ? 45 : ClientState.num(speech, "seconds", 45);
					col.add(new Entry("Donner la parole au suivant", () -> send("vc parole suivant"), false));
					col.add(new Entry("Tour de table", () -> send("vc parole tour"), false));
					col.add(new Entry("Temps : " + secs + " s  (+15)", () -> send("vc parole duree " + Math.min(180, secs + 15)), true));
					col.add(new Entry("Temps : " + secs + " s  (−15)", () -> send("vc parole duree " + Math.max(15, secs - 15)), false));
					col.add(new Entry("Arrêter le temps de parole", () -> send("vc parole stop"), true));
				}
				default -> {
					col.add(new Entry("Journal de la partie…", () -> minecraft.gui.setScreen(new ChronicleScreen("journal")), false));
					col.add(confirm("Victoire du bien", "vc victoire bien", true));
					col.add(confirm("Victoire du mal", "vc victoire mal", false));
					col.add(confirm("Arrêter sans révéler", "vc arreter", true));
				}
			}
		}

		int colStart = contentTop();
		if (dayTimer != null) {
			// Le minuteur : son libellé (dessiné par drawHd), puis passer, prolonger, arrêter sur une rangée.
			int third = (cw - 8) / 3;
			int ty = colStart + 14;
			button(colX, ty, third, "Passer", () -> send("vc minuteur passer")).style(HdStyle.PETIT)
				.tooltip("Passer à la suite sans attendre la fin du minuteur.");
			button(colX + third + 4, ty, third, "+30 s", () -> send("vc minuteur prolonger 30")).style(HdStyle.PETIT)
				.tooltip("Trente secondes de plus.");
			button(colX + cw - third, ty, third, "Arrêter", () -> send("vc minuteur arreter")).style(HdStyle.PETIT)
				.tooltip("Arrêter le minuteur (le temps ne compte plus).");
			colStart += TIMER_H;
		}
		layoutColumn(col, colStart);
		if (!bar.isEmpty()) {
			int by = bottom - 34;
			for (int i = 0; i < bar.size(); i++) {
				Entry e = bar.get(i);
				// « Ma voix à tous » porte un interrupteur : il lui faut plus de place qu'à la pause.
				int small = (cw - 4) * 2 / 5;
				int w = bar.size() == 1 ? cw : i == 0 ? small : cw - 4 - small;
				int bx = i == 0 ? colX : colX + small + 4;
				if (e.on() != null) {
					addRenderableWidget(new HdToggle(bx, by, w, 18, e.label(), e.on(), e.run()));
				} else {
					button(bx, by, w, e.label(), e.run());
				}
			}
		}
		link(colX + cw / 2 - 40, bottom - 13, 80, "Retour", () -> {
			armed = null;
			minecraft.gui.setScreen(new MainScreen());
		});

		// Ligne de la phase : le mode du Conteur la suit s'il y tient, sinon il passe dessous.
		int lw = leftW();
		modeInline = StorytellerKit.textWidth(HdStyle.FORT, phaseLine(v)) + 10
			+ StorytellerKit.textWidth(HdStyle.PETIT, modeLabel(v)) <= lw;
		headTop = contentTop() + (modeInline ? 17 : 29);
		if (lobby && isSt) {
			// Au salon, chaque inscrit est un bouton : un premier clic propose de l'exclure, un second l'exclut.
			List<String> names = strings(v, "lobby");
			int[] l = lobbyLayout(v, lw, names.size());
			for (int i = 0; i < Math.min(names.size(), l[4]); i++) {
				if (i == l[4] - 1 && names.size() > l[4]) {
					break; // la dernière case dit « et N autres »
				}
				String name = names.get(i);
				String cmd = "vc exclure " + name;
				boolean ready = cmd.equals(armed);
				// Hauteur 12 pour un pas de 13 : les boutons de deux rangées ne se chevauchent pas.
				addRenderableWidget(new HdButton(leftX() + (i / l[1]) * l[3], l[0] + (i % l[1]) * 13, l[3] - 4, 12,
					ready ? "Exclure " + name + " ?" : name, () -> {
						if (!ready) {
							armed = cmd;
							rebuildSoon();
							return;
						}
						armed = null;
						send(cmd);
					})).style(HdStyle.PETIT).key("inscrit:" + name)
					.tooltip(ready ? "Second clic : " + name + " quitte le salon." : "Un clic pour proposer d'exclure " + name + " du salon.");
			}
		}
		if (!lobby && isSt) {
			// Le grimoire occupe la place entre le texte de tête (et l'avertissement) et l'aide du bas.
			int from = headTop + headHeight(v, lw) + warnHeight(v, lw) + 4;
			for (HdToken t : Grimoire.hdTokens(leftX() - 2, from, lw + 4, bottom - 11 - from, 28, 10,
					name -> minecraft.gui.setScreen(new SeatScreen(name)))) {
				token(t);
			}
		}
	}

	/**
	 * Place les actions dans la colonne de droite. Taille normale (boutons de 18, écarts entre les groupes) si
	 * elles tiennent ; sinon resserrées ; sinon la colonne montre ce qui tient et défile à la molette (les actions
	 * hors de la fenêtre restent dans l'écran, cachées).
	 */
	private void layoutColumn(List<Entry> col, int top) {
		colTop = top;
		colBottom = bottom - 16 - (bar.isEmpty() ? 0 : 21);
		int avail = colBottom - colTop;
		int n = col.size();
		int gaps = 0;
		for (int i = 1; i < n; i++) {
			gaps += col.get(i).gap() ? 1 : 0;
		}
		int step;
		int h;
		int gap;
		boolean scroll = false;
		if (n * 19 + gaps * 6 <= avail) {
			gap = 6;
			step = Math.min(24, (avail - gaps * gap) / Math.max(1, n));
			h = step;
		} else if (n * 17 + gaps * 3 <= avail) {
			gap = 3;
			step = Math.min(19, (avail - gaps * gap) / n);
			h = step;
		} else {
			// Serrées, sans écarts.
			gap = 0;
			step = 16;
			h = 16;
			scroll = (n - 1) * step + h > avail;
		}
		int w = scroll ? cw - 6 : cw;
		colTotal = n;
		colShown = scroll ? Math.max(1, (avail - h) / step + 1) : n;
		first = scroll ? Math.max(0, Math.min(first, n - colShown)) : 0;
		int y = colTop;
		for (int i = 0; i < n; i++) {
			Entry e = col.get(i);
			if (e.gap() && i > 0) {
				y += gap;
			}
			HdButton b = e.on() != null ? addRenderableWidget(new HdToggle(colX, y, w, h - 1, e.label(), e.on(), e.run()))
				: addRenderableWidget(BookButton.gesture(colX, y, w, h, icon(e.label()), e.label(), null, e.run()));
			if (e.on() == null && StorytellerKit.textWidth(HdStyle.BOUTON, e.label()) > w - h - 8) {
				b.tooltip(e.label()); // libellé raccourci (« … ») : lisible en entier au survol
			}
			if (i < first || i >= first + colShown) {
				b.visible = false; // hors de la fenêtre : ni dessinée ni cliquable, mais toujours dans l'écran
			} else {
				y += step;
			}
		}
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double dx, double dy) {
		if (colShown < colTotal && dy != 0 && mouseX >= colX && mouseX < colX + cw
				&& mouseY >= colTop && mouseY < colBottom) {
			first = Math.max(0, Math.min(colTotal - colShown, first - (int) Math.signum(dy)));
			rebuildWidgets();
			return true;
		}
		return super.mouseScrolled(mouseX, mouseY, dx, dy);
	}

	/** Vote en cours, bluffs, orateur et note de partie : ce que le Conteur garde sous les yeux. */
	private static String headText(JsonObject v) {
		JsonObject vote = ClientState.obj(v, "vote");
		String head = "";
		if (vote != null && currentTab() == 2) {
			head = "Vote en cours : " + ClientState.str(vote, "nominee") + ", accusé par " + ClientState.str(vote, "nominator")
				+ ". " + fr.valcombe.rules.Accord.n(ClientState.num(vote, "count", 0), "main levée", "mains levées") + ", " + ClientState.num(vote, "threshold", 0)
				+ " pour exécuter" + ("DEFENSE".equals(ClientState.str(vote, "stage")) ? " (défense en cours)." : ".") + "\n";
		}
		StringBuilder bl = new StringBuilder(head + "Bluffs : ");
		for (String b : strings(v, "bluffs")) {
			bl.append(Role.valueOf(b).displayName).append(", ");
		}
		String text = bl.length() > head.length() + 9 ? bl.substring(0, bl.length() - 2) : bl.toString();
		JsonObject speech = ClientState.obj(v, "speech");
		// L'orateur se lit dans l'onglet Parole, la note de partie dans l'onglet Partie : le cercle garde sa place.
		if (speech != null && currentTab() == 3) {
			String who = ClientState.str(speech, "speaker");
			List<String> queue = strings(speech, "queue");
			text += "\nParole : " + (who == null ? "personne" : who)
				+ (queue.isEmpty() ? "" : ". Demandent la parole : " + String.join(", ", queue));
		}
		String note = ClientState.str(v, "gameNote");
		if (note != null && !note.isEmpty() && currentTab() == 0) {
			text += "\nNote : " + note;
		}
		return text;
	}

	/** Avertissement de répartition, avant la première nuit seulement. */
	private static String warning(JsonObject v) {
		String warn = ClientState.str(v, "distWarning");
		return warn != null && !warn.isEmpty() && ClientState.phase().equals("READY") ? warn : null;
	}

	private static int headHeight(JsonObject v, int width) {
		return StorytellerKit.textHeight(HEAD, headText(v), width, HEAD_LINES);
	}

	private static int warnHeight(JsonObject v, int width) {
		String warn = warning(v);
		return warn == null ? 0 : StorytellerKit.textHeight(HEAD, warn, width, HEAD_LINES) + 2;
	}

	@Override
	protected void drawHd(Hd hd) {
		JsonObject v = view();
		boolean lobby = lobby();
		int lw = leftW();
		int top = contentTop();
		// Phase de la partie, et mode du Conteur à sa suite (ou dessous si la ligne est trop courte).
		String phase = hd.ellipsize(HdStyle.FORT, phaseLine(v), hd.px(lw));
		int pw0 = hd.text(HdStyle.FORT, phase, hd.px(lx), hd.px(top), Hd.WINE);
		if (modeInline) {
			int baseShift = hd.lineHeight(HdStyle.FORT) - hd.lineHeight(HdStyle.PETIT);
			hd.text(HdStyle.PETIT, modeLabel(v), hd.px(lx) + pw0 + hd.u(10), hd.px(top) + baseShift * 2 / 3, Hd.INK_SOFT);
		} else {
			hd.text(HdStyle.PETIT, modeLabel(v), hd.px(lx), hd.px(top + 14), Hd.INK_SOFT);
		}
		if (lobby) {
			drawLobby(hd, v, lx, lw, headTop);
		} else if (!ClientState.bool(v, "isStoryteller")) {
			hd.paragraph(HEAD, "Le grimoire n'est visible que du Conteur. Devenez Conteur avant de lancer la partie.",
				hd.px(lx), hd.px(headTop), hd.px(Math.min(lw, 200)), Hd.INK_SOFT);
		} else {
			int maxH = HEAD_LINES * hd.lineHeight(HEAD);
			int h = hd.paragraph(HEAD, headText(v), hd.px(lx), hd.px(headTop), hd.px(lw), Hd.INK, maxH);
			String warn = warning(v);
			if (warn != null) {
				hd.paragraph(HEAD, warn, hd.px(lx), hd.px(headTop) + h + hd.u(2), hd.px(lw), Theme.BLOOD, maxH);
			}
			hd.text(HdStyle.PETIT, "Un clic sur un jeton : la fiche du joueur.", hd.px(lx), hd.px(bottom - 9), Hd.INK_SOFT);
		}
		if (dayTimer != null) {
			JsonObject t = dayTimer;
			boolean frozen = ClientState.bool(t, "held") || ClientState.bool(t, "frozen");
			int s = ClientState.liveSeconds(t, "left");
			String state = ClientState.bool(t, "held") ? "attend le Conteur" : String.format("%d:%02d", s / 60, s % 60)
				+ (frozen && s > 0 ? " (arrêté)" : "");
			String label = hd.ellipsize(HdStyle.FORT, ClientState.str(t, "kind") + " : " + state, hd.px(cw));
			hd.text(HdStyle.FORT, label, hd.px(colX), hd.px(contentTop()), s <= 10 && !frozen ? Theme.BLOOD : Hd.WINE);
		}
		// Ascenseur de la colonne d'actions quand elle défile.
		StorytellerKit.rail(hd, colX + cw - 4, colTop, colBottom - colTop, first, colShown, colTotal);
	}

	/** Place des inscrits au salon : haut de la liste, rangées, colonnes, largeur d'une colonne, cases, haut de l'état. */
	private int[] lobbyLayout(JsonObject v, int lw, int count) {
		String status = ClientState.str(v, "lobbyStatus");
		int statusH = status == null ? 0 : StorytellerKit.textHeight(HEAD, status, lw, HEAD_LINES);
		int statusTop = bottom - 42 - statusH;
		int top = headTop + 16;
		int rows = Math.max(1, (statusTop - 4 - top) / 13);
		int cols = Math.max(1, (count + rows - 1) / rows);
		cols = Math.min(cols, Math.max(1, lw / 56));
		return new int[] {top, rows, cols, lw / cols, rows * cols, statusTop};
	}

	/** Salon : les inscrits en colonnes, puis l'état de la partie à lancer, au-dessus des boutons du bas. */
	private void drawLobby(Hd hd, JsonObject v, int lx, int lw, int y) {
		List<String> names = strings(v, "lobby");
		boolean buttons = ClientState.bool(v, "isStoryteller");
		hd.text(HdStyle.FORT, "Inscrits (" + names.size() + ")" + (buttons && !names.isEmpty() ? " : un clic pour exclure" : " :"),
			hd.px(lx), hd.px(y), Hd.INK);
		String status = ClientState.str(v, "lobbyStatus");
		int[] l = lobbyLayout(v, lw, names.size());
		int statusTop = l[5];
		int top = l[0];
		int rowH = 13;
		int rows = l[1];
		int colW = l[3];
		int capacity = l[4];
		HdStyle st = HEAD;
		for (int i = 0; i < Math.min(names.size(), capacity); i++) {
			int x = lx + (i / rows) * colW;
			int ry = top + (i % rows) * rowH;
			boolean last = i == capacity - 1 && names.size() > capacity;
			if (buttons && !last) {
				continue; // un bouton par inscrit (build)
			}
			String text = last ? "et " + (names.size() - capacity + 1) + " autres" : names.get(i);
			int lineY = hd.px(ry);
			int mid = lineY + hd.lineHeight(st) / 2;
			hd.disc(hd.px(x) + hd.u(2), mid, Math.max(1, hd.u(1.5)), Hd.BRONZE);
			hd.text(st, hd.ellipsize(st, text, hd.px(colW - 10)), hd.px(x + 6), lineY, last ? Hd.INK_SOFT : Hd.WINE);
		}
		if (status != null) {
			hd.paragraph(HEAD, status, hd.px(lx), hd.px(statusTop), hd.px(lw),
				ClientState.bool(v, "lobbyReady") ? Hd.BRONZE_INK : Theme.BLOOD, HEAD_LINES * hd.lineHeight(HEAD));
		}
	}
}
