package fr.valcombe.mc;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.function.Predicate;

/**
 * Petit fichier de configuration qu'une coupure de courant ne doit pas abîmer : il est écrit à côté
 * puis mis en place d'un coup, et la version précédente reste en « .bak » pour le cas où la dernière
 * serait tout de même illisible. Public pour le registre des mondes ({@code fr.valcombe.mc.worlds}).
 */
public final class SafeFile {
	private SafeFile() {
	}

	public static Path backup(Path f) {
		return f.resolveSibling(f.getFileName() + ".bak");
	}

	private static void move(Path from, Path to) throws IOException {
		try {
			Files.move(from, to, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
		} catch (AtomicMoveNotSupportedException e) {
			Files.move(from, to, StandardCopyOption.REPLACE_EXISTING);
		}
	}

	/**
	 * Écrit le fichier sans jamais le laisser à moitié écrit ; l'ancien contenu devient la copie de secours. Le fichier
	 * reste en place à chaque instant : l'ancien est copié en « .bak », puis le nouveau le remplace d'un coup.
	 */
	public static void write(Path f, String text) throws IOException {
		Path tmp = staged(f, text.getBytes(StandardCharsets.UTF_8));
		if (Files.exists(f)) {
			Files.copy(f, backup(f), StandardCopyOption.REPLACE_EXISTING);
		}
		move(tmp, f);
	}

	/**
	 * Remplace le fichier d'un coup, sans copie de secours : pour les créations (rôles, cartes, structures…), qu'une
	 * coupure ou un disque plein ne doit jamais laisser à moitié écrites.
	 */
	public static void replace(Path f, String text) throws IOException {
		replace(f, text.getBytes(StandardCharsets.UTF_8));
	}

	public static void replace(Path f, byte[] data) throws IOException {
		move(staged(f, data), f);
	}

	/** Écrit les octets à côté du fichier, forcés sur le disque, et rend ce fichier temporaire. */
	private static Path staged(Path f, byte[] data) throws IOException {
		Files.createDirectories(f.toAbsolutePath().getParent());
		Path tmp = f.resolveSibling(f.getFileName() + ".tmp");
		try (java.nio.channels.FileChannel ch = java.nio.channels.FileChannel.open(tmp, java.nio.file.StandardOpenOption.CREATE,
			java.nio.file.StandardOpenOption.TRUNCATE_EXISTING, java.nio.file.StandardOpenOption.WRITE)) {
			java.nio.ByteBuffer buf = java.nio.ByteBuffer.wrap(data);
			while (buf.hasRemaining()) {
				ch.write(buf);
			}
			ch.force(true); // une coupure juste après le renommage ne laisse pas un fichier vide
		} catch (IOException e) {
			Files.deleteIfExists(tmp);
			throw e;
		}
		return tmp;
	}

	/** Le fichier, ou sa copie de secours, a-t-il déjà existé ? */
	public static boolean exists(Path f) {
		return Files.exists(f) || Files.exists(backup(f));
	}

	/**
	 * Le contenu du fichier s'il est lisible (valid), sinon celui de sa copie de secours ;
	 * null si aucun des deux ne l'est.
	 */
	public static String read(Path f, Predicate<String> valid) {
		for (Path p : new Path[] {f, backup(f)}) {
			try {
				if (Files.exists(p)) {
					String text = Files.readString(p, StandardCharsets.UTF_8);
					if (valid.test(text)) {
						return text;
					}
				}
			} catch (IOException | RuntimeException e) {
				// illisible : on essaie la copie de secours
			}
		}
		return null;
	}

	public static void delete(Path f) throws IOException {
		Files.deleteIfExists(f);
		Files.deleteIfExists(backup(f));
		Files.deleteIfExists(f.resolveSibling(f.getFileName() + ".tmp"));
	}
}
