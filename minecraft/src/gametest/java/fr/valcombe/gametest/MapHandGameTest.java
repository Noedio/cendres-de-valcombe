package fr.valcombe.gametest;

import static fr.valcombe.gametest.TestKit.waitFor;

import com.mojang.blaze3d.platform.InputConstants;

import fr.valcombe.client.ClientState;
import fr.valcombe.client.MapHand;
import fr.valcombe.client.screen.PaletteScreen;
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
 * La main de l'atelier carte, avec la vraie souris et le vrai clavier : prendre un trône de loin, le tourner à la molette,
 * le poser ; déplacer une maison bâtie d'un seul geste (le terrain revient, elle garde son numéro) ; retirer ; annuler et
 * rétablir ; la palette, le cercle de trônes et une structure du catalogue.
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

	/** Se tient là, en vol, et regarde ce point. */
	private void look(Vec3 from, Vec3 to) {
		Vec3 d = to.subtract(from.add(0, 1.62, 0));
		float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
		float pitch = (float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z)));
		world.getServer().runOnServer(s -> {
			ServerPlayer p = player(s, me);
			p.getAbilities().flying = true;
			p.onUpdateAbilities();
			p.teleportTo(level(), from.x, from.y, from.z, Set.of(), yaw, pitch, false);
		});
		ctx.waitTicks(12);
	}

	private void click(int button) {
		ctx.getInput().pressMouse(button);
		ctx.waitTicks(8);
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

	private void take(String tile) {
		look(new Vec3(0.5, S + 14, 60.5), new Vec3(0.5, S + 60, 90));
		click(RIGHT);
		check(client(40, mc -> mc.gui.screen() instanceof PaletteScreen), "clic droit dans le vide : la palette s'ouvre");
		check(ctx.computeOnClient(mc -> ((PaletteScreen) mc.gui.screen()).grid().open(tile)), "« " + tile + " » est dans la palette");
		check(client(20, mc -> tile.equals(MapHand.heldName()) && mc.gui.screen() == null), "« " + tile + " » en main, écran fermé");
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
		check(client(60, mc -> MapHand.active()), "la main du mod est prête");

		// Un trône, pris et reposé de loin, tourné à la molette.
		BlockPos seat = server.computeOnServer(s -> seat(0));
		Vec3 far = new Vec3(0.5, S + 13, 24.5);
		look(far, Vec3.atCenterOf(seat).add(0, 1, 0));
		check(client(20, mc -> "Trône 1".equals(MapHand.hoverName())), "le trône 1 s'éclaire à plus de vingt blocs : " + said());
		shot("trone-vise");
		click(RIGHT);
		check("Trône 1".equals(ctx.computeOnClient(mc -> MapHand.heldName())), "un clic droit le prend : " + said());
		BlockPos there = new BlockPos(2, S + 1, 8);
		look(far, Vec3.atBottomCenterOf(there));
		ctx.getInput().scroll(1);
		ctx.waitTicks(4);
		shot("trone-porte");
		click(RIGHT);
		check(waitFor(ctx, world, 40, s -> seat(0).equals(there)), "un second le pose là où l'on vise : " + said());
		float turned = server.computeOnServer(s -> marks().seatYaw(0));
		check(Math.abs(turned / 45 - Math.round(turned / 45)) < 0.01, "tourné d'un cran de molette : " + turned);
		ctx.getInput().pressKey(InputConstants.KEY_BACKSPACE);
		check(waitFor(ctx, world, 40, s -> seat(0).equals(seat)), "Retour arrière annule : " + said());
		ctx.getInput().holdShift();
		ctx.waitTicks(3);
		ctx.getInput().pressKey(InputConstants.KEY_BACKSPACE);
		ctx.waitTicks(3);
		ctx.getInput().releaseShift();
		check(waitFor(ctx, world, 40, s -> seat(0).equals(there) && marks().seatYaw(0) == turned),
			"Maj + Retour arrière rétablit, angle compris : " + said());

		// Une maison bâtie par le générateur, déplacée d'un bloc.
		int before = blocks();
		Village.Batiment house = server.computeOnServer(s -> marks().batiments().stream().filter(b -> b.repere().equals("maison"))
			.skip(3).findFirst().orElseThrow());
		int[] f = house.pieds();
		BlockPos feet = new BlockPos(f[0], f[1], f[2]);
		int number = server.computeOnServer(s -> marks().markerAt(feet, Village.Mark.HOUSE, 0).index());
		Vec3 out = new Vec3(Math.signum(f[0]), 0, Math.signum(f[2]));
		Vec3 view = Vec3.atCenterOf(feet).add(out.x * 16, 15, out.z * 16);
		look(view, Vec3.atCenterOf(feet).add(0, 2, 0));
		check(client(20, mc -> house.nom().equals(MapHand.hoverName())), "la maison s'éclaire : " + said());
		shot("maison-visee");
		click(RIGHT);
		check(client(60, mc -> MapHand.previewReady()), "ses blocs suivent la main : " + said());
		BlockPos plot = feet.offset((int) out.x * 26, 0, (int) out.z * 26);
		Vec3 above = Vec3.atCenterOf(feet).add(out.x * 4, 24, out.z * 4);
		look(above, Vec3.atBottomCenterOf(plot));
		ctx.getInput().scroll(1);
		ctx.waitTicks(4);
		shot("maison-portee");
		click(RIGHT);
		check(waitFor(ctx, world, 60, s -> house(number).equals(plot)), "maison reposée, même numéro : " + said());
		settled();
		check(server.computeOnServer(s -> level().getBlockState(feet.above(3)).isAir() && !level().getBlockState(feet.below()).isAir()),
			"le terrain est revenu où elle était");
		ctx.waitTicks(20);
		look(above.add(out.x * 6, 0, 0), Vec3.atBottomCenterOf(feet).add(out.x * 13, 0, out.z * 13));
		shot("maison-deplacee");
		ctx.getInput().pressKey(InputConstants.KEY_BACKSPACE);
		check(waitFor(ctx, world, 60, s -> house(number).equals(feet)), "annulé : la maison revient : " + said());
		settled();
		check(blocks() == before, "au bloc près");

		// Retirée d'un clic gauche, puis rendue.
		look(view, Vec3.atCenterOf(feet).add(0, 2, 0));
		click(LEFT);
		check(waitFor(ctx, world, 60, s -> marks().houseCount() == 7), "clic gauche la retire : " + said());
		settled();
		ctx.getInput().pressKey(InputConstants.KEY_BACKSPACE);
		check(waitFor(ctx, world, 60, s -> marks().houseCount() == 8 && house(number).equals(feet)), "annulé : elle retrouve son rang");
		settled();
		check(blocks() == before, "au bloc près, encore");

		// La palette, et le cercle de trônes en deux clics.
		look(new Vec3(0.5, S + 14, 60.5), new Vec3(0.5, S + 60, 90));
		click(RIGHT);
		check(client(40, mc -> mc.gui.screen() instanceof PaletteScreen), "la palette s'ouvre");
		ctx.waitTicks(60);
		shot("palette");
		ctx.setScreen(() -> null);
		take("Cercle de trônes");
		look(new Vec3(0.5, S + 22, 14.5), Vec3.atBottomCenterOf(new BlockPos(3, S + 1, 5)));
		click(RIGHT);
		look(new Vec3(0.5, S + 22, 14.5), Vec3.atBottomCenterOf(new BlockPos(9, S + 1, 9)));
		ctx.getInput().scroll(1);
		ctx.getInput().scroll(1);
		ctx.waitTicks(4);
		shot("cercle");
		click(RIGHT);
		check(waitFor(ctx, world, 40, s -> marks().seatCount() == 10), "dix trônes posés d'un coup : " + said());
		ctx.getInput().pressKey(InputConstants.KEY_BACKSPACE);
		check(waitFor(ctx, world, 40, s -> marks().seatCount() == 8), "un seul geste à annuler : " + said());

		// Une structure du catalogue, reprise après un enregistrement.
		var def = server.computeOnServer(s -> ValcombeMod.structures().list().stream().filter(d -> d.id.equals("puits")).findFirst()
			.orElse(ValcombeMod.structures().list().get(0)));
		take(def.nom);
		check(client(60, mc -> MapHand.previewReady()), "son aperçu arrive");
		look(above, Vec3.atBottomCenterOf(plot));
		shot("structure");
		click(RIGHT);
		check(waitFor(ctx, world, 60, s -> marks().batiments().stream().anyMatch(b -> b.nom().equals(def.nom))), "structure posée : " + said());
		settled();
		click(LEFT);
		check(ctx.computeOnClient(mc -> MapHand.heldName() == null), "clic gauche vide la main");
		ctx.runOnClient(mc -> ClientState.send("vc atelier carte enregistrer"));
		check(waitFor(ctx, world, 200, s -> ValcombeMod.maps().list().stream().anyMatch(d -> d.id.equals(map) && d.batiments != null
			&& d.batiments.stream().anyMatch(b -> b.nom().equals(def.nom)))), "la carte enregistrée sait encore ce qu'on peut reprendre");
	}
}
