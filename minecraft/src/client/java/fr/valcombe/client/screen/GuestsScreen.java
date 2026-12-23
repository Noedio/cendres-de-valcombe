package fr.valcombe.client.screen;

import com.google.gson.JsonObject;

import fr.valcombe.client.ClientState;
import fr.valcombe.client.hd.Faces;
import fr.valcombe.client.hd.Hd;
import fr.valcombe.client.hd.HdList;
import fr.valcombe.client.hd.HdScreen;
import fr.valcombe.client.hd.HdStyle;

import java.util.ArrayList;
import java.util.List;

/**
 * Les invités d'un atelier, pour un opérateur : qui peut y construire (mode créatif, WorldEdit) en plus des opérateurs.
 * À gauche, les invités ; à droite, les joueurs présents sur le serveur, qu'on invite d'un clic sans taper leur nom.
 * « Un absent… » ouvre une boîte de saisie pour les autres. Retirer demande deux clics. La liste suit les vues du
 * serveur : une invitation faite ailleurs (launcher, autre opérateur) apparaît ici.
 */
public class GuestsScreen extends HdScreen {
	private final String id;
	private final String nom;
	/** L'invité et le joueur présent choisis, ou null. */
	private String guest;
	private String present;
	/** Le retrait armé (premier clic), ou null. */
	private String armed;
	/** Les joueurs présents tels qu'affichés : l'écran se refait quand quelqu'un arrive ou part. */
	private List<String> shown = List.of();

	public GuestsScreen(String id, String nom) {
		super("Invités de l'atelier");
		this.id = id;
		this.nom = nom;
	}

	@Override
	protected int[] panelSize() {
		return new int[] {360, 230};
	}

	private JsonObject destination() {
		for (JsonObject d : WorldsScreen.destinations()) {
			if (id.equals(ClientState.str(d, "id"))) {
				return d;
			}
		}
		return null;
	}

	private List<String> guests() {
		List<String> g = WorldsScreen.guests(destination());
		return g == null ? List.of() : g;
	}

	/** Invité dans tous les ateliers à la fois : son invitation se retire partout, pas seulement ici. */
	private boolean everywhere(String who) {
		JsonObject d = destination();
		if (d == null || !d.has("invitesPartout")) {
			return false;
		}
		for (var e : d.getAsJsonArray("invitesPartout")) {
			if (e.getAsString().equalsIgnoreCase(who)) {
				return true;
			}
		}
		return false;
	}

	/** Les joueurs connectés qu'on peut encore inviter : ni soi-même, ni un invité. */
	private List<String> others() {
		List<String> out = new ArrayList<>();
		if (minecraft == null || minecraft.getConnection() == null) {
			return out;
		}
		String me = minecraft.getUser().getName();
		List<String> already = guests();
		for (var info : minecraft.getConnection().getOnlinePlayers()) {
			String who = info.getProfile().name();
			if (!who.equalsIgnoreCase(me) && already.stream().noneMatch(who::equalsIgnoreCase)) {
				out.add(who);
			}
		}
		out.sort(String.CASE_INSENSITIVE_ORDER);
		return out;
	}

	private int half() {
		return (pw - 28 - 10) / 2;
	}

	private HdList<String> list(int x, List<String> names, String chosen, String key, String empty) {
		HdList<String> l = new HdList<String>(x, py + 58, half(), ph - 58 - 74, 18, n -> n).items(names).key(key).empty(empty);
		l.row((hd, who, i, rx, ry, rw, rh, hovered, selected) -> {
			if (selected || hovered) {
				hd.fill(rx, ry, rx + rw, ry + rh, selected ? 0xFF7A2433 : 0x307A2433);
			}
			int face = rh - hd.u(4);
			Faces.draw(hd, who, rx + hd.u(3), ry + hd.u(2), face, -1);
			int tx = rx + face + hd.u(8);
			String text = who + (key.endsWith("invites") && everywhere(who) ? " (tous les ateliers)" : "");
			hd.text(HdStyle.TEXTE, hd.ellipsize(HdStyle.TEXTE, text, rx + rw - tx - hd.u(3)), tx,
				ry + (rh - hd.lineHeight(HdStyle.TEXTE)) / 2, selected ? Hd.LIGHT : Hd.INK);
		});
		l.select(names.indexOf(chosen));
		return l;
	}

	@Override
	protected void build() {
		List<String> g = guests();
		shown = others();
		if (guest != null && !g.contains(guest)) {
			guest = null;
		}
		if (present != null && !shown.contains(present)) {
			present = null;
		}
		int x2 = px + 14 + half() + 10;
		int by = py + ph - 68;
		addRenderableWidget(list(px + 14, g, guest, "atelier.invites", "Personne : seuls les opérateurs y construisent.")).onSelect(who -> {
			guest = who;
			armed = null;
			rebuildSoon();
		});
		addRenderableWidget(list(x2, shown, present, "atelier.presents", "Aucun autre joueur connecté.")).onSelect(who -> {
			present = who;
			rebuildSoon();
		});
		boolean ready = guest != null && guest.equals(armed);
		boolean all = guest != null && everywhere(guest);
		var remove = button(px + 14, by, half(), ready ? "Confirmer le retrait" : "Retirer", () -> {
			if (!guest.equals(armed)) {
				armed = guest;
				rebuildSoon();
				return;
			}
			armed = null;
			send("vc atelier retirer " + guest + " " + (all ? "tous" : id));
		}).key("retirer").tooltip(guest == null ? "Choisis d'abord un invité dans la liste." : ready ? "Second clic : " + guest
			+ (all ? " ne pourra plus construire dans aucun atelier où il n'est pas invité à part." : " ne pourra plus construire ici.")
			: "Retirer l'invitation de " + guest + ".");
		if (guest == null) {
			remove.disabled();
		}
		var invite = button(x2, by, half(), present == null ? "Inviter" : "Inviter " + present, () -> send("vc atelier inviter " + present + " " + id))
			.key("inviter").tooltip(present == null ? "Choisis d'abord un joueur présent dans la liste." : present
				+ " pourra construire ici, en mode créatif et avec WorldEdit.");
		if (present == null) {
			invite.disabled();
		} else {
			invite.primary();
		}
		button(px + 14, py + ph - 26, 140, "Un joueur absent…", () -> minecraft.gui.setScreen(new TextInputScreen(
			"Inviter dans l'atelier", "Le nom du joueur qui pourra construire dans « " + nom + " » (mode créatif, WorldEdit).",
			() -> new GuestsScreen(id, nom)).hint("Nom du joueur…").max(16).submit("Inviter",
				who -> "vc atelier inviter " + who.strip().split("\\s+")[0] + " " + id)))
			.tooltip("Inviter quelqu'un qui n'est pas connecté : il verra l'atelier à sa prochaine venue.");
		button(px + pw - 104, py + ph - 26, 90, "Retour", this::onClose);
	}

	@Override
	public void tick() {
		super.tick();
		if (!others().equals(shown)) {
			rebuildSoon();
		}
	}

	@Override
	protected void drawHd(Hd hd) {
		int n = guests().size();
		hd.text(HdStyle.FORT, hd.ellipsize(HdStyle.FORT, nom, hd.px(pw - 28)), hd.px(px + 14), hd.px(py + 12), Hd.WINE);
		hd.text(HdStyle.PETIT, "Qui peut y construire, en plus des opérateurs.", hd.px(px + 14), hd.px(py + 26), Hd.INK_SOFT);
		hd.text(HdStyle.FORT, n == 0 ? "Invités" : "Invités (" + n + ")", hd.px(px + 14), hd.px(py + 43), Hd.INK);
		hd.text(HdStyle.FORT, "Joueurs présents", hd.px(px + 14 + half() + 10), hd.px(py + 43), Hd.INK);
	}

	@Override
	public void onClose() {
		minecraft.gui.setScreen(new WorldsScreen(id));
	}
}
