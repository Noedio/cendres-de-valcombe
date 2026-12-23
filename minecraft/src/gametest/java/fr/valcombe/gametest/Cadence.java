package fr.valcombe.gametest;

import java.util.function.IntConsumer;
import java.util.function.BooleanSupplier;

import net.minecraft.util.Util;

/**
 * Le temps des tests en jeu. Minecraft attend 50 ms entre deux ticks : une série de tests passe l'essentiel de sa durée
 * à dormir. Ici l'horloge de Minecraft ({@link Util#getNanos}, dont dépendent les ticks du client, ceux du serveur et les
 * animations des écrans) avance {@link #SPEED} fois plus vite. Le jeu fait exactement les mêmes ticks, sans dormir entre eux.
 * <p>
 * Ce qui prend du vrai temps (disque, requêtes HTTP, tâches de fond) n'accélère pas : une attente d'une condition
 * ({@link #await}) ne renonce donc qu'une fois ses ticks passés <em>et</em> le vrai temps qu'ils auraient pris à vitesse
 * normale. Un test n'échoue pas parce que le jeu va vite.
 */
public final class Cadence {
	/** Réglée par {@code -Pvitesse=} (voir build.gradle) ; 1 : la vitesse d'une vraie partie. */
	static final int SPEED = Math.max(1, Integer.getInteger("valcombe.tests.vitesse", 1));
	private static final long TICK_NANOS = 50_000_000L;

	/** À vitesse accélérée, une image dessinée tous les tant de ticks. */
	private static final int TICKS_PER_FRAME = 4;
	private static int sinceFrame;
	private static volatile boolean drawAll;

	private Cadence() {
	}

	/** Accélère l'horloge du jeu, sans saut : elle repart de l'heure qu'elle donnait. */
	static void install() {
		if (SPEED == 1) {
			return;
		}
		long real = System.nanoTime();
		long game = Util.getNanos();
		Util.setTimeSource(() -> game + (System.nanoTime() - real) * SPEED);
	}

	/** Pendant qu'on prépare une capture, chaque image est dessinée : les tronçons ne se bâtissent qu'au dessin. */
	static void drawEveryFrame(boolean on) {
		drawAll = on;
	}

	/** Le client vient de faire un tick. */
	public static void ticked() {
		sinceFrame++;
	}

	/**
	 * Vrai si cette image ne doit pas être dessinée. Le jeu fait au plus un tick par image : une fois l'horloge accélérée,
	 * c'est le dessin qui retient les ticks. Les captures dessinent leur propre image, elles n'en dépendent pas.
	 */
	public static boolean skipFrame() {
		if (SPEED == 1 || drawAll || sinceFrame >= TICKS_PER_FRAME) {
			sinceFrame = 0;
			return false;
		}
		return true;
	}

	/**
	 * Attend une condition, regardée tous les {@code step} ticks, au plus {@code ticks} ticks et au moins le vrai temps
	 * qu'ils prennent dans une vraie partie.
	 */
	static boolean await(int ticks, int step, IntConsumer waitTicks, BooleanSupplier cond) {
		long start = System.nanoTime();
		for (int done = 0; done < ticks || System.nanoTime() - start < ticks * TICK_NANOS; done += step) {
			if (cond.getAsBoolean()) {
				return true;
			}
			waitTicks.accept(step);
		}
		return cond.getAsBoolean();
	}

	/**
	 * Laisse passer ces ticks et le vrai temps qu'ils prennent dans une vraie partie : pour ce qui dépend du chargement
	 * des tronçons ou d'une tâche de fond, sans condition à regarder.
	 */
	static void settle(int ticks, IntConsumer waitTicks) {
		await(ticks, 1, waitTicks, () -> false);
	}
}
