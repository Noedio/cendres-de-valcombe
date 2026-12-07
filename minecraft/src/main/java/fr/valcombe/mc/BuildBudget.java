package fr.valcombe.mc;

/**
 * Temps de pose commun à tous les chantiers du serveur (une file par partie, plus l'éditeur de carte et l'atelier
 * de structures) : sans lui, chaque file prenait ses 12 ms, et trois parties qui finissent ensemble faisaient
 * tomber tout le serveur sous 20 ticks par seconde. Le budget d'un tick se partage à parts égales entre les files
 * occupées (comptées au tick précédent) ; ce qu'une file laisse revient aux suivantes, et chacune garde un minimum
 * pour ne jamais rester bloquée.
 */
final class BuildBudget {
	/** Temps de pose de tous les chantiers ensemble, par tick. */
	static final long TOTAL_NANOS = 15_000_000L;
	/** Part minimale d'une file, même quand le budget du tick est épuisé. */
	static final long MIN_NANOS = 1_000_000L;
	/** Blocs réellement changés par tick, toutes files confondues. */
	static final int TOTAL_CHANGES = 8000;
	static final int MIN_CHANGES = 500;

	static final BuildBudget SERVER = new BuildBudget();

	private long tick = Long.MIN_VALUE;
	private long nanosLeft;
	private int changesLeft;
	private int busyLast;
	private int busyNow;
	private int served;

	/** La part d'une file occupée pour ce tick : temps (ns) et blocs. */
	record Slice(long nanos, int changes) {
	}

	/** Une file occupée demande sa part du tick ; elle rend ensuite ce qu'elle a consommé par {@link #spent}. */
	synchronized Slice take(long tickCount) {
		if (tickCount != tick) {
			tick = tickCount;
			nanosLeft = TOTAL_NANOS;
			changesLeft = TOTAL_CHANGES;
			busyLast = Math.max(busyNow, 1);
			busyNow = 0;
			served = 0;
		}
		busyNow++;
		int waiting = Math.max(1, busyLast - served);
		served++;
		return new Slice(Math.max(MIN_NANOS, nanosLeft / waiting), Math.max(MIN_CHANGES, changesLeft / waiting));
	}

	synchronized void spent(long nanos, int changes) {
		nanosLeft = Math.max(0, nanosLeft - nanos);
		changesLeft = Math.max(0, changesLeft - changes);
	}
}
