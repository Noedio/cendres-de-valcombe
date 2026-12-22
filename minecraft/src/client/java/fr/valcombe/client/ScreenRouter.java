package fr.valcombe.client;

import com.google.gson.JsonObject;

import fr.valcombe.client.screen.GuessScreen;
import fr.valcombe.client.screen.MainScreen;
import fr.valcombe.client.screen.PromptScreen;
import fr.valcombe.client.screen.StorytellerScreen;
import fr.valcombe.client.screen.SheetsScreen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

/** Ouvre le bon écran selon la demande du serveur ou l'invite en cours. */
public final class ScreenRouter {
	private ScreenRouter() {
	}

	public static void open(String which) {
		Minecraft mc = Minecraft.getInstance();
		if (which.startsWith("objet:")) {
			// Outil « Carte : main » : le menu de l'objet visé (sorte, numéro, nom affiché)
			String[] parts = which.split(":", 4);
			if (parts.length == 4) {
				mc.gui.setScreen(new fr.valcombe.client.screen.ObjectScreen(parts[1], Integer.parseInt(parts[2]), parts[3]));
			}
			return;
		}
		if (which.startsWith("structures:")) {
			// Pupitre de l'atelier structures : l'écran de l'atelier sur cette parcelle (vide : celui de l'accueil)
			mc.gui.setScreen(new fr.valcombe.client.screen.StructuresWorkshopScreen(which.substring("structures:".length())));
			return;
		}
		if (which.startsWith("parties:")) {
			// Tableau des parties du hub : la fiche cliquée, dans l'écran « Parties »
			mc.gui.setScreen(new fr.valcombe.client.screen.PartiesScreen(which.substring("parties:".length())));
			return;
		}
		if (which.startsWith("seat:")) {
			// Bâton du Conteur : la ligne du grimoire du joueur visé
			mc.gui.setScreen(new fr.valcombe.client.screen.SeatScreen(which.substring(5)));
			return;
		}
		Screen s = switch (which) {
			case "storyteller" -> new StorytellerScreen();
			case "atelier" -> fr.valcombe.client.screen.atelier.AtelierPage.open();
			case "sheets" -> new SheetsScreen();
			case "revelation" -> new fr.valcombe.client.screen.RevealScreen();
			case "mondes" -> new fr.valcombe.client.screen.WorldsScreen();
			case "parties" -> new fr.valcombe.client.screen.PartiesScreen();
			case "atelier-carte" -> new fr.valcombe.client.screen.MapWorkshopScreen();
			case "atelier-carte-ouvrir" -> new fr.valcombe.client.screen.MapWorkshopOpenScreen();
			case "prompt" -> ClientState.obj(ClientState.view(), "prompt") != null ? promptScreen() : new MainScreen();
			default -> new MainScreen();
		};
		mc.gui.setScreen(s);
	}

	/** L'écran de l'invite en cours : prêter un rôle (Jongleur, Bavard), ou l'écran des invites. */
	private static Screen promptScreen() {
		JsonObject p = ClientState.obj(ClientState.view(), "prompt");
		return p != null && "guess".equals(ClientState.str(p, "type")) ? new GuessScreen() : new PromptScreen();
	}

	/** Le temps de se réveiller devant sa table avant que l'écran du pouvoir ne s'ouvre, en ticks. */
	private static final int WAKE_TICKS = 36;
	private static int openIn;

	static void tick() {
		if (openIn > 0 && --openIn == 0 && Minecraft.getInstance().gui.screen() == null
				&& ClientState.obj(ClientState.view(), "prompt") != null) {
			Minecraft.getInstance().gui.setScreen(promptScreen());
		}
	}

	/** Nouvelle invite : on l'affiche (sauf si le joueur est déjà dans un autre écran du mod). */
	static void onPromptChanged(JsonObject prompt, boolean sameType) {
		Minecraft mc = Minecraft.getInstance();
		boolean guess = prompt != null && "guess".equals(ClientState.str(prompt, "type"));
		if (prompt == null) {
			openIn = 0;
			if (mc.gui.screen() instanceof PromptScreen || mc.gui.screen() instanceof GuessScreen) {
				mc.gui.setScreen(null);
			}
			return;
		}
		if ("vote".equals(ClientState.str(prompt, "type"))) {
			// Un vote se joue sur la place, sans écran devant : la touche de la main (ou la plume) suffit, l'affichage en jeu
			// dit tout. Le menu J ouvre toujours l'écran du vote pour qui le préfère ; s'il est ouvert, il suit le vote.
			if (mc.gui.screen() instanceof PromptScreen ps) {
				if (sameType) {
					ps.rebuild();
				} else {
					mc.gui.setScreen(null);
				}
			}
			return;
		}
		if (mc.gui.screen() instanceof GuessScreen && guess) {
			return; // même invite : les hypothèses en cours sont gardées
		}
		if (mc.gui.screen() instanceof PromptScreen ps && !guess) {
			ps.rebuild();
			return;
		}
		if (mc.gui.screen() == null && !sameType && NightTable.shown()) {
			openIn = WAKE_TICKS; // le réveil d'abord : sa chambre, la bougie, l'objet de son pouvoir
			return;
		}
		if (mc.gui.screen() == null || mc.gui.screen() instanceof MainScreen || mc.gui.screen() instanceof PromptScreen
			|| mc.gui.screen() instanceof GuessScreen) {
			mc.gui.setScreen(promptScreen());
		}
	}
}
