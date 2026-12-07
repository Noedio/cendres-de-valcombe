package fr.valcombe.mc;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import fr.valcombe.net.ValcombeNet;
import fr.valcombe.session.Session;

import java.util.HashMap;
import java.util.Map;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;

/**
 * Envoie à chaque joueur équipé du mod client sa vue de la partie, quand elle change.
 * <p>
 * Une vue par joueur, de <b>sa</b> partie : celle du monde où il se trouve. Au hub ou dans un atelier, c'est sa table
 * d'attache (la partie où il est inscrit, assis, Conteur ou spectateur) ; s'il n'en a pas, une table vide (aucune
 * partie : le menu propose de s'inscrire). On ne reçoit jamais la vue d'une autre partie. Le champ {@code partie} dit
 * laquelle c'est ({@code id}, {@code nom}, {@code sorte}, {@code ici} : le joueur est dans son monde, {@code suspens} :
 * elle est en suspens et ses joueurs l'attendent au hub, {@code regarde} : il la regarde depuis le tableau des parties),
 * ou null. Hors des mondes de partie, le champ {@code parties} donne le tableau des parties du hub (voir
 * {@code Games.board}) : la fiche publique de chacune, et ce que ce joueur peut y faire.
 */
public final class ViewSync {
	private static final Gson GSON = new GsonBuilder().serializeNulls().create();

	private final Map<String, String> lastSent = new HashMap<>();
	/** Dernier Atelier envoyé à chaque opérateur (paquet à part, voir ValcombeNet.AtelierPayload). */
	private final Map<String, String> lastAtelier = new HashMap<>();
	/** Fin du minuteur (en secondes de serveur) annoncée à chaque joueur : le client le décompte lui-même. */
	private final Map<String, Long> lastTimerEnd = new HashMap<>();
	/** Joueurs déjà prévenus d'une vue trop grosse pour partir (une fois par connexion). */
	private final java.util.Set<String> tooBigTold = new java.util.HashSet<>();
	private int tick;
	/** Une table sans partie ni joueur : la vue de qui n'est à aucune partie (au hub, dans un atelier). */
	private final Session noTable = new Session(new NoTable());

	/** Vue de l'Atelier d'un opérateur, gardée jusqu'à une seconde (elle liste cartes, structures et créations). */
	private record Cached(int tick, int key, Map<String, Object> view) {
	}

	private final Map<String, Cached> atelierCache = new HashMap<>();

	public ViewSync() {
		noTable.modVersion = ValcombeMod.modVersion(); // le client y repère un serveur pas à jour, partie ou pas
	}

	public static boolean hasClientMod(ServerPlayer p) {
		return ServerPlayNetworking.canSend(p, ValcombeNet.ViewPayload.TYPE);
	}

	/** Mène-t-il la partie qu'il voit : opérateur, ou Conteur (élève) de sa partie ? */
	public static boolean isLeader(ServerPlayer p) {
		fr.valcombe.mc.games.GameRoom room = fr.valcombe.mc.games.Games.forPlayer(p);
		return room != null ? room.isLeader(p) : p.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER);
	}

	/** La partie que voit ce joueur : celle de son monde, sinon sa table d'attache, sinon aucune (null). */
	static fr.valcombe.mc.games.GameRoom seen(ServerPlayer p) {
		fr.valcombe.mc.games.GameRoom room = fr.valcombe.mc.games.Games.of(p);
		return room != null ? room : fr.valcombe.mc.games.Games.home(p.getScoreboardName());
	}

	/** La vue de la partie de ce joueur (voir la classe), avec le champ {@code partie}. */
	Map<String, Object> viewOf(ServerPlayer p) {
		String name = p.getScoreboardName();
		fr.valcombe.mc.games.GameRoom room = seen(p);
		Map<String, Object> view;
		if (room != null) {
			// Qui regarde depuis le tableau des parties ne voit jamais les rôles, même opérateur : vue de spectateur.
			view = room.session().view(name, room.isLeader(p) && !room.session().isWatcher(name));
			Map<String, Object> game = new java.util.LinkedHashMap<>();
			game.put("id", room.id());
			game.put("nom", room.name());
			game.put("sorte", room.kind().code());
			game.put("ici", room.here(p));
			game.put("suspens", room.suspended());
			game.put("regarde", room.session().isWatcher(name)); // dans les gradins : menu J, « Arrêter de regarder »
			view.put("partie", game);
		} else {
			view = noTable.view(name, p.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER));
			view.put("partie", null);
		}
		return view;
	}

	/** Appelé à chaque tick : synchronise toutes les 4 ticks (5 fois par seconde). */
	public void onTick(MinecraftServer server) {
		if (++tick % 4 != 0) {
			return;
		}
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			if (!hasClientMod(p)) {
				continue;
			}
			String name = p.getScoreboardName();
			Map<String, Object> view = viewOf(p);
			view.put("protocole", ValcombeNet.PROTOCOL);
			syncAtelier(p, name);
			fr.valcombe.mc.hub.Travel travel = ValcombeMod.travel();
			if (travel != null) {
				// Menu J, « Mondes » : les mondes où ce joueur peut aller, celui où il est, et s'il peut partir.
				view.put("mondes", travel.view(p));
			}
			if (fr.valcombe.mc.games.Games.current() != null && fr.valcombe.mc.games.Games.of(p) == null) {
				// Hors des mondes de partie (hub, ateliers) : le tableau des parties (menu J, « Parties »). Dans une partie, on
				// ne voit qu'elle.
				view.put("parties", fr.valcombe.mc.games.Games.board(p));
			}
			StructureWorkshop structures = ValcombeMod.structureWorkshop();
			if (structures != null && structures.isWorkshop(p.level())) {
				// Écran de l'atelier structures (pupitres) : les parcelles, celle qu'on a choisie, le dernier message.
				view.put("atelierStructures", structures.view(p));
			}
			MapWorkshop maps = ValcombeMod.mapWorkshop();
			if (maps != null) {
				// Menu « Mondes » d'un opérateur : les ateliers carte ouverts, et de quoi en ouvrir un (bibliothèque, village).
				Map<String, Object> list = maps.listView(p);
				if (list != null) {
					view.put("ateliersCarte", list);
				}
				if (maps.isAtelier(p.level())) {
					// Écran de l'atelier carte : compte des repères, ce qui manque, versions, parties où l'envoyer.
					view.put("atelierCarte", maps.view(p));
				}
			}
			String json = GSON.toJson(view);
			// Heure réelle, comme le décompte du client : un serveur qui ralentit fait glisser la fin, et la vue repart.
			String compared = comparable(name, view, System.currentTimeMillis() / 1000, json);
			if (!compared.equals(lastSent.get(name)) && fits(p, json, "la vue de la partie")) {
				lastSent.put(name, compared);
				ServerPlayNetworking.send(p, new ValcombeNet.ViewPayload(json));
			}
		}
	}

	/**
	 * L'Atelier en jeu d'un opérateur (cartes, structures, éditeur), dans son propre paquet et seulement quand il
	 * change : avant, il repartait avec la vue à chaque seconde du minuteur. Refait au plus une fois par seconde, sauf
	 * si l'opérateur vient d'agir (réponse, chantier, outil en main). Qui n'y a plus droit reçoit « null ».
	 */
	private void syncAtelier(ServerPlayer p, String name) {
		Workshop workshop = ValcombeMod.workshop();
		if (workshop == null || !Atelier.isOperator(p)) {
			atelierCache.remove(name);
			if (lastAtelier.remove(name) != null) {
				ServerPlayNetworking.send(p, new ValcombeNet.AtelierPayload("null"));
			}
			return;
		}
		int key = workshop.changeKey(p);
		Cached c = atelierCache.get(name);
		if (c != null && c.key() == key && tick - c.tick() < 20) {
			return;
		}
		c = new Cached(tick, key, workshop.gameView(p));
		atelierCache.put(name, c);
		String json = GSON.toJson(c.view());
		if (!json.equals(lastAtelier.get(name)) && fits(p, json, "l'Atelier")) {
			lastAtelier.put(name, json);
			ServerPlayNetworking.send(p, new ValcombeNet.AtelierPayload(json));
		}
	}

	/**
	 * Le texte qui sert à décider si la vue a changé. Le minuteur du Conteur y compte par sa fin, pas par ses
	 * secondes restantes : tant qu'il s'écoule normalement, la vue ne repart pas chaque seconde, le client le décompte
	 * lui-même. Une seconde d'écart est tolérée (le minuteur et l'horloge du serveur ne battent pas au même instant) ;
	 * un minuteur arrêté, prolongé ou passé change la fin et fait repartir la vue.
	 */
	@SuppressWarnings("unchecked")
	private String comparable(String name, Map<String, Object> view, long nowSeconds, String json) {
		if (!(view.get("timer") instanceof Map<?, ?> timer) || !(timer.get("left") instanceof Integer left)
			|| Boolean.TRUE.equals(timer.get("frozen"))) {
			lastTimerEnd.remove(name); // figé : ses secondes comptent telles quelles
			return json;
		}
		long end = nowSeconds + left;
		Long last = lastTimerEnd.get(name);
		if (last != null && Math.abs(last - end) <= 1 && lastSent.containsKey(name)) {
			end = last;
		}
		lastTimerEnd.put(name, end);
		Map<String, Object> copy = new java.util.LinkedHashMap<>(view);
		Map<String, Object> t = new java.util.LinkedHashMap<>((Map<String, Object>) timer);
		t.put("left", "fin " + end);
		copy.put("timer", t);
		return GSON.toJson(copy);
	}

	/**
	 * Un texte trop long pour un paquet déconnecterait le joueur : il n'est pas envoyé, le journal du serveur garde
	 * la taille, et le joueur est prévenu une fois.
	 */
	private boolean fits(ServerPlayer p, String json, String what) {
		if (json.length() <= ValcombeNet.MAX) {
			return true;
		}
		ValcombeMod.LOG.warn("{} de {} fait {} caractères, au-delà de {} : pas envoyée.", what, p.getScoreboardName(),
			json.length(), ValcombeNet.MAX);
		if (tooBigTold.add(p.getScoreboardName() + " " + what)) {
			p.sendSystemMessage(net.minecraft.network.chat.Component.literal("[Valcombe] " + what
				+ " est trop grosse pour vous être envoyée (bibliothèque très chargée) : prévenez l'hôte."));
		}
		return false;
	}

	public void forget(String name) {
		lastSent.remove(name);
		atelierCache.remove(name);
		lastAtelier.remove(name);
		lastTimerEnd.remove(name);
		tooBigTold.removeIf(k -> k.startsWith(name + " "));
	}

	/** L'hôte de la table vide : rien ne s'y passe, rien n'est montré ni annoncé. */
	private static final class NoTable implements fr.valcombe.session.Host {
		@Override
		public void announce(String text) {
		}

		@Override
		public void tell(String player, fr.valcombe.session.Msg msg) {
		}

		@Override
		public boolean online(String player) {
			return false;
		}

		@Override
		public void schedule(int ticks, Runnable r) {
		}

		@Override
		public void seatPlayers(java.util.List<String> players, String anchor) {
		}

		@Override
		public void nightEffects(java.util.List<String> players, boolean night, fr.valcombe.session.Settings settings) {
		}

		@Override
		public void endGame(java.util.List<String> players) {
		}
	}
}
