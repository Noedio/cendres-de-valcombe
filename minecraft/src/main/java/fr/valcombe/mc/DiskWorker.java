package fr.valcombe.mc;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Un fil à part pour les écritures et lectures lourdes sur le disque (instantané de carte, effacement d'un monde) :
 * le fil du serveur, qui fait avancer toutes les parties, ne les attend plus. Un seul fil, pour que les opérations
 * sur un même fichier se suivent dans l'ordre où elles ont été demandées.
 */
public final class DiskWorker {
	/** Une opération sur le disque, qui peut échouer. */
	@FunctionalInterface
	public interface Io<T> {
		T run() throws Exception;
	}

	private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor(r -> {
		Thread t = new Thread(r, "Valcombe disque");
		t.setDaemon(true);
		return t;
	});

	private DiskWorker() {
	}

	/** Lance l'opération sur le fil du disque ; son résultat (ou son erreur) arrive dans le futur rendu. */
	public static <T> CompletableFuture<T> supply(Io<T> io) {
		CompletableFuture<T> f = new CompletableFuture<>();
		EXECUTOR.execute(() -> {
			try {
				f.complete(io.run());
			} catch (Throwable e) {
				f.completeExceptionally(e);
			}
		});
		return f;
	}

	/**
	 * À l'arrêt du serveur : attend (seconds au plus) que les opérations déjà demandées soient faites. Le fil est un
	 * fil démon, que l'arrêt de Java couperait en pleine écriture d'un instantané.
	 */
	public static void drain(long seconds) {
		try {
			supply(() -> null).get(seconds, java.util.concurrent.TimeUnit.SECONDS);
		} catch (java.util.concurrent.TimeoutException e) {
			ValcombeMod.LOG.warn("Fil du disque : travail encore en cours après {} s, l'arrêt continue (un reste d'ancien monde "
				+ "partira au prochain démarrage)", seconds);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		} catch (java.util.concurrent.ExecutionException e) {
			// rien : l'opération vide ne peut pas échouer
		}
	}

	/** Lance une opération sans résultat ; une erreur est journalisée sous le nom what. */
	public static CompletableFuture<Void> run(String what, Io<?> io) {
		return supply(io).handle((r, e) -> {
			if (e != null) {
				ValcombeMod.LOG.warn("Fil du disque, " + what + " : échec", e instanceof java.util.concurrent.CompletionException
					&& e.getCause() != null ? e.getCause() : e);
			}
			return null;
		});
	}
}
