package fr.valcombe.client;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;

import fr.valcombe.client.hd.Hd;
import fr.valcombe.client.hd.HdScreen;
import fr.valcombe.client.hd.HdStyle;

import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/**
 * La réponse du serveur à un bouton d'un écran du mod (« Choix enregistré. », « On ne chuchote que de jour. ») :
 * affichée dans l'écran ouvert, en bas du panneau, au lieu d'une ligne (rouge) dans le chat qu'il cache. Sans écran
 * ouvert, elle va dans le chat comme avant.
 */
public final class Replies {
	private static String text = "";
	private static boolean error;
	private static long shownAt = -1;
	private static long stay;

	private Replies() {
	}

	static void receive(String json) {
		Minecraft mc = Minecraft.getInstance();
		StringBuilder all = new StringBuilder();
		boolean err = false;
		JsonElement root = JsonParser.parseString(json);
		if (!root.isJsonArray()) {
			return;
		}
		boolean onScreen = mc.gui.screen() instanceof HdScreen hs && hs.showsReplies();
		for (JsonElement e : root.getAsJsonArray()) {
			String t = ClientState.str(e.getAsJsonObject(), "t");
			boolean bad = ClientState.bool(e.getAsJsonObject(), "err");
			if (t == null || t.isBlank()) {
				continue;
			}
			if (mc.gui.screen() instanceof fr.valcombe.client.screen.EtabliScreen bench) {
				bench.say(t, bad);
			} else if (!onScreen && MapHand.hears()) {
				MapHand.say(t, bad);
			} else if (!onScreen && mc.player != null) {
				Component line = Component.literal(t);
				mc.player.sendSystemMessage(bad ? line.copy().withStyle(ChatFormatting.RED) : line);
			}
			all.append(all.length() == 0 ? "" : " ").append(t);
			err |= bad;
		}
		if (onScreen && all.length() > 0) {
			text = all.toString();
			error = err;
			shownAt = net.minecraft.util.Util.getMillis();
			stay = Math.min(9000, 3000 + 40L * text.length());
		}
	}

	/** Oublie la réponse (écran fermé, déconnexion). */
	public static void clear() {
		shownAt = -1;
	}

	/** Dessine la réponse en cours sous le panneau de l'écran (x, y, w : le panneau, en unités d'interface). */
	public static void draw(Hd hd, int x, int bottom, int w, int screenHeight) {
		if (shownAt < 0) {
			return;
		}
		long t = net.minecraft.util.Util.getMillis() - shownAt;
		if (t > stay + 500) {
			shownAt = -1;
			return;
		}
		float a = t < 150 ? t / 150f : t > stay ? 1 - (t - stay) / 500f : 1f;
		HdStyle style = HdStyle.FORT;
		int maxW = hd.px(w) - hd.u(30);
		List<String> lines = hd.wrap(style, text, maxW);
		if (lines.size() > 3) {
			lines = List.of(lines.get(0), lines.get(1), hd.ellipsize(style, lines.get(2) + " …", maxW));
		}
		int textW = 0;
		for (String l : lines) {
			textW = Math.max(textW, hd.width(style, l));
		}
		int pad = hd.u(7);
		int boxW = textW + 2 * pad;
		int boxH = lines.size() * hd.lineHeight(style) + 2 * pad - hd.u(2);
		int cx = hd.px(x + w / 2);
		// Juste sous le panneau s'il y a la place, sinon à cheval sur son bord bas.
		int top = Math.min(hd.px(bottom) + hd.u(4), hd.px(screenHeight) - boxH - hd.u(2));
		int x0 = cx - boxW / 2;
		int alpha = (int) (a * 235);
		int bg = error ? 0x5A1E2A : 0x1E1410;
		hd.fill(x0, top, x0 + boxW, top + boxH, alpha << 24 | bg);
		int line = Math.max(1, hd.u(0.75));
		hd.frame(x0, top, boxW, boxH, line, (int) (a * 255) << 24 | 0xD9B45A);
		int y = top + pad - hd.u(1);
		for (String l : lines) {
			hd.text(style, l, cx - hd.width(style, l) / 2, y, (int) (a * 255) << 24 | 0xF2E6C9);
			y += hd.lineHeight(style);
		}
	}
}
