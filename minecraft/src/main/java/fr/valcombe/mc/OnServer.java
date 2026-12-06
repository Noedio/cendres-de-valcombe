package fr.valcombe.mc;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Supplier;

import net.minecraft.server.MinecraftServer;

/**
 * Faire un travail sur le fil du serveur depuis un fil du serveur web (API d'administration, Atelier, tablette), en
 * l'attendant un temps borné. Si le temps passe, le travail est retiré de la file s'il n'a pas encore commencé : une
 * requête abandonnée par la page ne s'exécute pas plus tard, en double de celle que l'utilisateur relance.
 */
final class OnServer {
	/** Le serveur n'a pas pu faire le travail : il n'est pas prêt ({@link #notReady}) ou n'a pas répondu à temps. */
	static final class Busy extends RuntimeException {
		final boolean notReady;

		Busy(boolean notReady, String message) {
			super(message);
			this.notReady = notReady;
		}
	}

	private OnServer() {
	}

	/**
	 * Le résultat de {@code task}, calculé sur le fil du serveur. Une exception levée par le travail est relancée
	 * telle quelle si c'en est une d'exécution (une {@code GameException} reste une {@code GameException}).
	 */
	static <T> T call(MinecraftServer server, Supplier<T> task, int seconds) {
		if (server == null || !server.isRunning()) {
			throw new Busy(true, "Le serveur n'est pas prêt (démarrage ou arrêt en cours).");
		}
		CompletableFuture<T> future = server.submit(task);
		try {
			return future.get(seconds, TimeUnit.SECONDS);
		} catch (ExecutionException e) {
			Throwable cause = e.getCause();
			if (cause instanceof RuntimeException re) {
				throw re;
			}
			// Une Error (classe absente, pile débordée) devient une erreur ordinaire : la requête reçoit une réponse.
			throw new IllegalStateException(cause == null ? "erreur" : cause.toString(), cause);
		} catch (TimeoutException e) {
			// Pas encore commencé : il ne le sera pas (la tâche regarde si son résultat est déjà donné avant de partir).
			future.cancel(false);
			throw new Busy(false, "Le serveur n'a pas répondu à temps (il est très occupé) : réessayez.");
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			future.cancel(false);
			throw new Busy(false, "Requête interrompue.");
		}
	}
}
