package fr.valcombe.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import net.fabricmc.loader.api.FabricLoader;

/** Réglages du mod côté joueur (config/valcombe-client.json), gardés par le profil du launcher. */
public final class ClientConfig {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static ClientConfig instance;

	/** Mode daltonien : des formes en plus des couleurs (camps, votes). */
	public boolean daltonien;

	/** Conteur : rôle et camp de chaque joueur au-dessus de lui (visible à travers les murs). */
	public boolean rolesAuDessus = true;

	/** Taille du texte des écrans : 0 normale, 1 grande, 2 très grande. */
	public int tailleTexte;

	/** Fond sonore de la nuit (discret). Désactivable : les cloches et signaux restent. */
	public boolean ambiance = true;

	/** Les réglages de départ ont été faits (PremierDepart) : ceux du joueur ne sont plus touchés. */
	public boolean departRegle;

	/** Le vocal vient d'être réglé pour ce joueur : le lui dire à sa prochaine connexion. */
	public boolean annoncerVocal;

	private ClientConfig() {
	}

	private static Path file() {
		return FabricLoader.getInstance().getConfigDir().resolve("valcombe-client.json");
	}

	public static ClientConfig get() {
		if (instance == null) {
			try {
				instance = Files.exists(file()) ? GSON.fromJson(Files.readString(file()), ClientConfig.class) : new ClientConfig();
			} catch (IOException | RuntimeException e) {
				instance = new ClientConfig();
			}
			if (instance == null) {
				instance = new ClientConfig();
			}
		}
		return instance;
	}

	public void save() {
		try {
			Files.writeString(file(), GSON.toJson(this));
		} catch (IOException e) {
			// réglage gardé pour la session seulement
		}
	}
}
