package fr.valcombe.gametest;

import static fr.valcombe.gametest.TestKit.waitFor;

import com.mojang.blaze3d.platform.InputConstants;

import fr.valcombe.client.ClientState;
import fr.valcombe.client.MapHand;
import fr.valcombe.client.screen.EtabliScreen;
import fr.valcombe.client.screen.SkyScreen;
import fr.valcombe.client.ui.WaxButton;
import fr.valcombe.mc.MapWorkshop;
import fr.valcombe.mc.ValcombeMod;
import fr.valcombe.mc.ValcombeUi;
import fr.valcombe.mc.Village;
import fr.valcombe.mc.worlds.WorldManager;

import java.util.Set;
import java.util.function.Predicate;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * La vue du ciel de l'atelier carte, avec la vraie souris et le vrai clavier : glisser un trône et une maison, tourner,
 * changer de modèle (une maison, puis toutes), retirer, retoucher une maison bloc par bloc et l'appliquer aux autres,
 * poser une structure, changer le nombre de joueurs et le style ; et tout annuler.
 */
public class MapHandGameTest implements FabricClientGameTest {
	private static final int S = WorldManager.SURFACE_Y;
	private static final int LEFT = InputConstants.MOUSE_BUTTON_LEFT;
	private static final int RIGHT = InputConstants.MOUSE_BUTTON_RIGHT;

	private ClientGameTestContext ctx;
	private TestSingleplayerContext world;
	private String me;
	private String atelier;

	private static void check(boolean ok, String what) {
		if (!ok) {
			throw new AssertionError("Échec : " + what);
		}
		System.out.println("[valcombe-test] main : " + what);
	}

	private void shot(String name) {
		WorldView.clearChat(ctx);
		ctx.waitTicks(4);
		System.out.println("[valcombe-test] capture : " + TestKit.capture(ctx, "valcombe-main-" + name));
	}

	private static MapWorkshop mw() {
		return ValcombeMod.mapWorkshop();
	}

	private static ServerPlayer player(MinecraftServer s, String name) {
		return s.getPlayerList().getPlayerByName(name);
	}

	private ServerLevel level() {
		return ValcombeMod.worlds().level(atelier);
	}

	private Village marks() {
		return mw().marks(atelier);
	}

	private BlockPos seat(int i) {
		return marks().markerPos(new Village.Hit(Village.Mark.SEAT, i));
	}

	private BlockPos house(int i) {
		return marks().markerPos(new Village.Hit(Village.Mark.HOUSE, i));
	}

	private <T> T sky(java.util.function.Function<SkyScreen, T> f) {
		return ctx.computeOnClient(mc -> f.apply((SkyScreen) mc.gui.screen()));
	}

	/** Amène la souris là, en unités d'interface. */
	private void move(double[] at) {
		double[] px = ctx.computeOnClient(mc -> new double[] {at[0] * mc.getWindow().getScreenWidth() / mc.gui.screen().width,
			at[1] * mc.getWindow().getScreenHeight() / mc.gui.screen().height});
		ctx.getInput().setCursorPos(px[0], px[1]);
		ctx.waitTicks(3);
	}

	private double[] at(Vec3 p) {
		return sky(s -> s.onScreen(p));
	}

	/** Glisse d'un point à l'autre, bouton gauche tenu ; name : une capture en chemin, ou null. */
	private void drag(double[] from, double[] to, int turn, String name) {
		move(from);
		ctx.getInput().holdMouse(LEFT);
		ctx.waitTicks(2);
		move(new double[] {(from[0] + to[0]) / 2, (from[1] + to[1]) / 2});
		move(to);
		if (turn != 0) {
			ctx.getInput().scroll(turn);
			ctx.waitTicks(3);
		}
		if (name != null) {
			check(client(60, mc -> MapHand.previewReady()), "ses blocs suivent la souris : " + said());
			shot(name);
		}
		ctx.getInput().releaseMouse(LEFT);
		ctx.waitTicks(8);
	}

	private void click(double[] at) {
		move(at);
		ctx.getInput().pressMouse(LEFT);
		ctx.waitTicks(8);
	}

	/** Clique sur ce bouton de la vue du ciel, à la souris. */
	private void press(String label) {
		check(client(60, mc -> button(mc, label) != null), "bouton « " + label + " »");
		click(ctx.computeOnClient(mc -> {
			WaxButton b = button(mc, label);
			return new double[] {b.getX() + b.getWidth() / 2.0, b.getY() + b.getHeight() / 2.0};
		}));
	}

	private static WaxButton button(Minecraft mc, String label) {
		return mc.gui.screen() == null ? null : mc.gui.screen().children().stream().filter(c -> c instanceof WaxButton b && b.visible
			&& b.getMessage().getString().startsWith(label)).map(c -> (WaxButton) c).findFirst().orElse(null);
	}

	private void undo() {
		ctx.getInput().pressKey(InputConstants.KEY_BACKSPACE);
		ctx.waitTicks(6);
	}

	/** Combien de blocs d'or autour de la place : la marque d'une retouche. */
	private int gold() {
		return world.getServer().computeOnServer(s -> {
			int n = 0;
			BlockPos c = marks().center();
			for (BlockPos b : BlockPos.betweenClosed(c.offset(-60, 0, -60), c.offset(60, 14, 60))) {
				n += level().getBlockState(b).is(net.minecraft.world.level.block.Blocks.GOLD_BLOCK) ? 1 : 0;
			}
			return n;
		});
	}

	private long named(String nom) {
		return world.getServer().computeOnServer(s -> marks().batiments().stream().filter(b -> b.nom().equals(nom)).count());
	}

	private boolean client(int ticks, Predicate<Minecraft> ok) {
		for (int i = 0; i < ticks; i += 2) {
			if (ctx.computeOnClient(ok::test)) {
				return true;
			}
			ctx.waitTicks(2);
		}
		return false;
	}

	private String said() {
		return ctx.computeOnClient(mc -> "tient " + MapHand.heldName() + ", vise " + MapHand.hoverName() + ", dit « " + MapHand.lastSaid() + " »");
	}

	/** Les chantiers de blocs sont finis. */
	private void settled() {
		ctx.waitTicks(4);
		check(waitFor(ctx, world, 400, s -> !fr.valcombe.mc.games.Games.main().host().busy()), "blocs posés");
	}

	/** L'empreinte des blocs de l'atelier autour de la place. */
	private int blocks() {
		return world.getServer().computeOnServer(s -> {
			int h = 0;
			BlockPos c = marks().center();
			for (BlockPos b : BlockPos.betweenClosed(c.offset(-60, -2, -60), c.offset(60, 16, 60))) {
				h = 31 * h + level().getBlockState(b).hashCode();
			}
			return h;
		});
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		ctx = context;
		try (TestSingleplayerContext w = ctx.worldBuilder().adjustSettings(o -> o.setAllowCommands(true)).create()) {
			world = w;
			ctx.waitTicks(60);
			me = ctx.computeOnClient(mc -> mc.player.getGameProfile().name());
			world.getServer().runCommand("op " + me);
			world.getServer().runCommand("gamemode creative " + me);
			ctx.waitTicks(40);
			String name = "Main essai " + System.currentTimeMillis() % 100000;
			ctx.runOnClient(mc -> ClientState.send("vc atelier carte village 8 petite gothique oui " + name));
			check(waitFor(ctx, world, 200, s -> mw().ateliers().stream().anyMatch(e -> e.nom().equals(name))), "atelier créé");
			atelier = world.getServer().computeOnServer(s -> mw().ateliers().stream().filter(e -> e.nom().equals(name)).findFirst()
				.orElseThrow().id());
			String map = world.getServer().computeOnServer(s -> ValcombeMod.worlds().find(atelier).carte());
			try {
				ctx.getInput().resizeWindow(1600, 900); // des captures assez grandes pour juger de l'aperçu
				run(map);
			} finally {
				ctx.getInput().resizeWindow(854, 480);
				world.getServer().runOnServer(s -> {
					if (ValcombeMod.worlds().find(atelier) != null && !ValcombeMod.worlds().busy(atelier)) {
						ValcombeMod.worlds().delete(atelier);
					}
					if (ValcombeMod.maps().exists(map)) {
						ValcombeMod.maps().delete(map);
					}
				});
				ctx.waitTicks(40);
			}
		}
	}

	private void run(String map) {
		var server = world.getServer();
		check(waitFor(ctx, world, 3000, s -> mw().idle(atelier) && player(s, me).level() == level()), "village bâti, joueur dans l'atelier");
		Cadence.settle(40, ctx::waitTicks);
		check(server.computeOnServer(s -> {
			var inv = player(s, me).getInventory();
			int tools = 0;
			for (int i = 0; i < inv.getContainerSize(); i++) {
				tools += ValcombeUi.mapTool(inv.getItem(i)) == null ? 0 : 1;
			}
			return tools == 1 && ValcombeUi.mapTool(player(s, me).getMainHandItem()) == ValcombeUi.MapTool.HAND;
		}), "un seul outil à l'entrée, la main, déjà tenue");
		check(client(100, mc -> mc.gui.screen() instanceof SkyScreen), "la vue du ciel s'ouvre d'elle-même");
		ctx.waitTicks(80); // les vignettes arrivent
		shot("1-ciel");

		// Un trône, glissé, tourné en route ; annulé, rétabli.
		BlockPos seat = server.computeOnServer(s -> seat(2));
		BlockPos there = new BlockPos(8, S + 1, 7);
		drag(at(Vec3.atCenterOf(seat)), at(Vec3.atBottomCenterOf(there)), 1, null);
		check(waitFor(ctx, world, 40, s -> !seat(2).equals(seat)), "trône glissé : " + said());
		BlockPos landed = server.computeOnServer(s -> seat(2));
		check(landed.closerThan(there, 2), "là où l'on a lâché : " + landed);
		float turned = server.computeOnServer(s -> marks().seatYaw(2));
		undo();
		check(waitFor(ctx, world, 40, s -> seat(2).equals(seat)), "Retour arrière annule : " + said());
		ctx.getInput().holdShift();
		ctx.waitTicks(3);
		undo();
		ctx.getInput().releaseShift();
		check(waitFor(ctx, world, 40, s -> seat(2).equals(landed) && marks().seatYaw(2) == turned), "avec Maj, rétablit : " + said());

		// Une maison du devant, glissée : tout le bâtiment suit, elle garde son numéro.
		int before = blocks();
		Village.Batiment front = server.computeOnServer(s -> marks().batiments().stream().filter(b -> b.repere().equals("maison"))
			.max(java.util.Comparator.comparingInt(b -> b.pieds()[2] * 1000 + b.pieds()[0])).orElseThrow());
		int[] f = front.pieds();
		BlockPos feet = new BlockPos(f[0], f[1], f[2]);
		int number = server.computeOnServer(s -> marks().markerAt(feet, Village.Mark.HOUSE, 0).index());
		Vec3 roof = Vec3.atCenterOf(feet).add(0, 5, 0);
		drag(at(roof), at(Vec3.atBottomCenterOf(feet.offset(-17, 0, -3))), 0, "2-maison-glissee");
		check(waitFor(ctx, world, 60, s -> !house(number).equals(feet)), "maison déplacée, même numéro : " + said());
		settled();
		undo();
		check(waitFor(ctx, world, 60, s -> house(number).equals(feet)), "annulé : la maison revient : " + said());
		settled();
		check(blocks() == before, "au bloc près");

		// Un clic la choisit : ses boutons sont à côté d'elle.
		ctx.waitTicks(20);
		click(at(roof));
		check(client(40, mc -> button(mc, "Modifier") != null), "un clic la choisit : " + said());
		move(new double[] {200, 60});
		shot("3-maison-choisie");
		press("Tourner");
		check(waitFor(ctx, world, 60, s -> marks().batiments().stream().anyMatch(b -> b.pieds()[0] == f[0] && b.pieds()[2] == f[2]
			&& b.tour() == (front.tour() + 1) % 4)), "tournée d'un quart : " + said());
		settled();
		undo();
		settled();
		check(blocks() == before, "annulé, au bloc près");

		// Un autre modèle : pour elle, puis pour toutes.
		press("Changer");
		check(sky(s -> s.tile("Trône")) == null, "la rangée du bas ne montre plus que des maisons");
		click(sky(s -> s.tile("Maison du port")));
		check(waitFor(ctx, world, 60, s -> marks().batiments().stream().filter(b -> b.nom().equals("Maison du port")).count() == 1),
			"une maison changée : " + said());
		settled();
		press("Toutes les maisons");
		click(sky(s -> s.tile("Maison du port")));
		check(waitFor(ctx, world, 60, s -> marks().batiments().stream().filter(b -> b.nom().equals("Maison du port")).count() == 8),
			"toutes les maisons changées : " + said());
		settled();
		ctx.waitTicks(20);
		shot("4-toutes-changees");
		undo();
		settled();
		undo();
		settled();
		check(named("Maison du port") == 0 && blocks() == before, "deux gestes annulés, au bloc près");

		// Retirée, puis rendue à son rang.
		click(at(roof));
		press("Retirer");
		check(waitFor(ctx, world, 60, s -> marks().houseCount() == 7), "retirée : " + said());
		settled();
		undo();
		check(waitFor(ctx, world, 60, s -> marks().houseCount() == 8 && house(number).equals(feet)), "annulé : elle retrouve son rang");
		settled();
		check(blocks() == before, "au bloc près, encore");

		// Retouchée bloc par bloc, puis appliquée à toutes.
		ctx.waitTicks(20);
		click(at(roof));
		press("Modifier");
		check(client(60, mc -> mc.gui.screen() instanceof EtabliScreen), "« Modifier » la met sur l'établi");
		press("À pied");
		check(client(40, mc -> mc.gui.screen() == null), "on descend devant elle");
		ctx.waitTicks(20);
		shot("5-devant-la-maison");
		server.runOnServer(s -> {
			for (int y = 8; y < 12; y++) {
				level().setBlock(feet.above(y), net.minecraft.world.level.block.Blocks.GOLD_BLOCK.defaultBlockState(), 3);
			}
		});
		ctx.waitTicks(10);
		ctx.getInput().pressMouse(RIGHT);
		check(client(60, mc -> mc.gui.screen() instanceof EtabliScreen), "clic droit : retour à l'établi");
		press("Terminé");
		check(client(40, mc -> button(mc, "Toutes les maisons") != null), "pour elle seule, ou pour toutes ?");
		ctx.waitTicks(10);
		shot("6-garder-pour");
		press("Toutes les maisons");
		check(waitFor(ctx, world, 60, s -> !mw().idle(atelier) || gold() > 4), "la retouche part vers les autres : " + said());
		settled();
		check(gold() == 32, "les huit maisons ont leur flèche d'or : " + gold());
		ctx.waitTicks(20);
		shot("7-toutes-retouchees");

		// Les pieds sur terre, devant la même maison : clic droit, les mêmes boutons.
		int golden = blocks();
		ctx.getInput().pressKey(InputConstants.KEY_ESCAPE);
		check(client(40, mc -> mc.gui.screen() == null && MapHand.hoverName() != null), "au sol, la main éclaire ce qu'on a devant soi");
		ctx.getInput().pressMouse(RIGHT);
		check(client(40, mc -> mc.gui.screen() instanceof SkyScreen s && s.isNear() && button(mc, "Tourner") != null), "clic droit : ses boutons");
		ctx.waitTicks(10);
		shot("7b-au-sol");
		press("Tourner");
		settled();
		check(blocks() != golden, "tournée depuis le sol : " + said());
		settled();
		undo();
		settled();
		check(blocks() == golden, "annulé, au bloc près");
		press("Changer");
		check(sky(s -> s.tile("Maison du port")) != null, "les modèles s'affichent en bas");
		ctx.waitTicks(20);
		shot("7c-au-sol-changer");
		ctx.getInput().pressKey(InputConstants.KEY_ESCAPE);
		ctx.waitTicks(4);
		ctx.getInput().pressKey(InputConstants.KEY_ESCAPE);
		check(client(40, mc -> mc.gui.screen() == null), "Échap referme");
		ctx.setScreen(SkyScreen::new);
		ctx.waitTicks(20);

		// Une structure du catalogue, glissée depuis la rangée du bas.
		var def = server.computeOnServer(s -> ValcombeMod.structures().list().stream().filter(d -> d.id.equals("puits")).findFirst()
			.orElse(ValcombeMod.structures().list().get(0)));
		double[] tile = sky(s -> s.tile(def.nom));
		drag(tile, at(Vec3.atBottomCenterOf(feet.offset(-14, 0, -4))), 0, "8-structure");
		check(waitFor(ctx, world, 60, s -> marks().batiments().stream().anyMatch(b -> b.nom().equals(def.nom))), "structure posée : " + said());
		settled();

		// Deux joueurs de plus : le village entier s'adapte ; « Annuler » rend celui d'avant.
		int rich = blocks();
		press("+");
		check(waitFor(ctx, world, 1200, s -> mw().idle(atelier) && marks() != null && marks().seatCount() == 9), "neuf joueurs : " + said());
		Cadence.settle(40, ctx::waitTicks);
		press("+");
		check(waitFor(ctx, world, 1200, s -> mw().idle(atelier) && marks() != null && marks().seatCount() == 10 && marks().houseCount() == 10),
			"dix joueurs, dix maisons : " + said());
		Cadence.settle(40, ctx::waitTicks);
		shot("9-dix-joueurs");
		press("Annuler");
		check(waitFor(ctx, world, 1200, s -> mw().idle(atelier) && marks() != null && marks().seatCount() == 9), "annulé : neuf joueurs");
		settled();
		press("Annuler");
		check(waitFor(ctx, world, 1200, s -> mw().idle(atelier) && marks() != null && marks().seatCount() == 8), "annulé : huit joueurs");
		Cadence.settle(40, ctx::waitTicks);
		check(gold() == 32 && blocks() == rich, "le village d'avant, retouches comprises");
		press("Port");
		check(waitFor(ctx, world, 1200, s -> mw().idle(atelier) && marks() != null && marks().theme().equals("port")), "le style change : " + said());
		Cadence.settle(40, ctx::waitTicks);
		shot("10-style-port");

		press("Terminé");
		check(waitFor(ctx, world, 200, s -> ValcombeMod.maps().list().stream().anyMatch(d -> d.id.equals(map) && "port".equals(d.theme))),
			"« Terminé » enregistre la carte");
		ctx.setScreen(() -> null);
	}
}
