package fr.valcombe.session;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import fr.valcombe.rules.Rng;

import java.util.List;
import java.util.Random;

import org.junit.jupiter.api.Test;

/** La fiche de partie : numéro de format, reprise tout ou rien, rôles disparus. */
class SaveFormatTest {

	/** Une partie de huit joueurs fictifs arrivée au premier jour, et sa fiche. */
	private static String savedGame() {
		Random random = new Random(21);
		SessionTest.FakeHost h = new SessionTest.FakeHost();
		Session s = new Session(h, Rng.of(random));
		s.addBots(8);
		s.start("Conteur", Session.Mode.AUTO);
		s.startNight();
		SessionTest.pump(s, h, random);
		assertFalse(h.saved.isEmpty(), "partie enregistrée");
		return h.saved;
	}

	/** Une table qui attend des joueurs : la reprise ratée ne doit pas y toucher. */
	private static Session waitingTable() {
		Session s = new Session(new SessionTest.FakeHost(), Rng.of(new Random(3)));
		s.join("Témoin");
		return s;
	}

	private static void assertUntouched(Session s) {
		assertNull(s.game(), "aucune partie à moitié reprise");
		assertEquals(List.of("Témoin"), s.lobby(), "le salon n'a pas été vidé");
	}

	private static String withGame(String save, java.util.function.Consumer<JsonObject> change) {
		JsonObject o = JsonParser.parseString(save).getAsJsonObject();
		JsonObject game = JsonParser.parseString(o.get("game").getAsString()).getAsJsonObject();
		change.accept(game);
		o.addProperty("game", game.toString());
		return o.toString();
	}

	@Test
	void laFichePorteSonFormat() {
		JsonObject o = JsonParser.parseString(savedGame()).getAsJsonObject();
		assertEquals(Session.SAVE_FORMAT, o.get("format").getAsInt());
	}

	@Test
	void uneFicheSansFormatSeRelit() {
		JsonObject o = JsonParser.parseString(savedGame()).getAsJsonObject();
		o.remove("format"); // fiche écrite par la 0.14.0
		Session s = new Session(new SessionTest.FakeHost(), Rng.of(new Random(4)));
		s.restore(o.toString());
		assertNotNull(s.game());
		assertEquals(8, s.game().players().size());
	}

	@Test
	void uneFicheDUneVersionPlusRecenteEstRefuseeSansRienToucher() {
		JsonObject o = JsonParser.parseString(savedGame()).getAsJsonObject();
		o.addProperty("format", Session.SAVE_FORMAT + 1);
		Session s = waitingTable();
		IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> s.restore(o.toString()));
		assertTrue(e.getMessage().contains("plus récente"));
		assertUntouched(s);
	}

	@Test
	void unRoleDisparuRendLaFicheIllisibleSansRienToucher() {
		String broken = withGame(savedGame(), g -> {
			JsonArray seats = g.getAsJsonArray("seats");
			seats.get(0).getAsJsonObject().addProperty("role", "ROLE_DISPARU");
		});
		Session s = waitingTable();
		IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> s.restore(broken));
		assertTrue(e.getMessage().contains("n'existe plus"), e.getMessage());
		assertUntouched(s);
	}

	@Test
	void unEtatAbimeEstRefuseSansRienToucher() {
		JsonObject o = JsonParser.parseString(savedGame()).getAsJsonObject();
		o.addProperty("game", "{\"seats\": [");
		Session s = waitingTable();
		assertThrows(IllegalArgumentException.class, () -> s.restore(o.toString()));
		assertUntouched(s);
		assertThrows(IllegalArgumentException.class, () -> s.restore("pas du json"));
		assertThrows(IllegalArgumentException.class, () -> s.restore("{}"));
		assertUntouched(s);
	}

	@Test
	void unRoleDuScriptQuiNExistePlusEstSeulementRetire() {
		JsonObject o = JsonParser.parseString(savedGame()).getAsJsonObject();
		o.getAsJsonArray("script").add("ROLE_DISPARU");
		o.addProperty("misregister", "REGLAGE_DISPARU");
		Session s = new Session(new SessionTest.FakeHost(), Rng.of(new Random(5)));
		s.restore(o.toString());
		assertNotNull(s.game(), "la partie reprend");
		assertFalse(s.script().isEmpty());
	}
}
