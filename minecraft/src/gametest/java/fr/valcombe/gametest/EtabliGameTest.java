package fr.valcombe.gametest;

import static fr.valcombe.gametest.TestKit.waitFor;

import com.mojang.blaze3d.platform.InputConstants;

import fr.valcombe.client.ClientState;
import fr.valcombe.client.screen.AirScreen;
import fr.valcombe.client.screen.EtabliScreen;
import fr.valcombe.client.screen.SkyScreen;
import fr.valcombe.client.screen.atelier.StructureSheetPage;
import fr.valcombe.client.ui.WaxButton;
import fr.valcombe.mc.MapWorkshop;
import fr.valcombe.mc.ValcombeMod;
import fr.valcombe.mc.Village;
import fr.valcombe.mc.etabli.Plan;

import java.util.function.Function;
import java.util.function.Predicate;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.phys.Vec3;

/**
 * L'Établi, avec la vraie souris : une maison du catalogue sur sa parcelle (fenêtre posée, glissée, changée, retirée ;
 * toit, meubles, taille, étage ; tout annulé, au bloc près ; enregistrée), une parcelle vide où l'on part d'une maison nue,
 * puis une maison d'un village, dont les changements vont à toutes.
 */
public class EtabliGameTest implements FabricClientGameTest {
	private static final int LEFT = InputConstants.MOUSE_BUTTON_LEFT;

	private ClientGameTestContext ctx;
	private TestSingleplayerContext world;
	private String me;

	private static void check(boolean ok, String what) {
		if (!ok) {
			throw new AssertionError("Échec : " + what);
		}
		System.out.println("[valcombe-test] établi : " + what);
	}

	private void shot(String name) {
		WorldView.clearChat(ctx);
		ctx.waitTicks(6);
		System.out.println("[valcombe-test] capture : " + TestKit.capture(ctx, "valcombe-etabli-" + name));
	}

	private <T> T bench(Function<EtabliScreen, T> f) {
		return ctx.computeOnClient(mc -> f.apply((EtabliScreen) mc.gui.screen()));
	}

	private String etat() {
		return ctx.computeOnClient(mc -> mc.gui.screen() instanceof EtabliScreen s ? s.etat() : "écran " + mc.gui.screen());
	}

	private void move(double[] at) {
		double[] px = ctx.computeOnClient(mc -> new double[] {at[0] * mc.getWindow().getScreenWidth() / mc.gui.screen().width,
			at[1] * mc.getWindow().getScreenHeight() / mc.gui.screen().height});
		ctx.getInput().setCursorPos(px[0], px[1]);
		ctx.waitTicks(3);
	}

	private double[] at(Vec3 p) {
		return ctx.computeOnClient(mc -> ((AirScreen) mc.gui.screen()).onScreen(p));
	}

	private void click(double[] at) {
		move(at);
		ctx.getInput().pressMouse(LEFT);
		ctx.waitTicks(10);
	}

	private void drag(double[] from, double[] to, String name) {
		move(from);
		ctx.getInput().holdMouse(LEFT);
		ctx.waitTicks(2);
		move(new double[] {(from[0] + to[0]) / 2, (from[1] + to[1]) / 2});
		move(to);
		if (name != null) {
			shot(name);
		}
		ctx.getInput().releaseMouse(LEFT);
		ctx.waitTicks(10);
	}

	/** Une case de la rangée du bas. */
	private double[] tile(String nom) {
		double[] t = bench(s -> s.tile(nom));
		check(t != null, "case « " + nom + " »");
		return t;
	}

	private static WaxButton button(Minecraft mc, String key) {
		return mc.gui.screen() == null ? null : mc.gui.screen().children().stream().filter(c -> c instanceof WaxButton b && b.visible
			&& (b.getMessage().getString().startsWith(key) || b instanceof fr.valcombe.client.hd.HdButton k && key.equals(k.key()))).map(c -> (WaxButton) c).findFirst().orElse(null);
	}

	private void press(String label) {
		check(client(60, mc -> button(mc, label) != null), "bouton « " + label + " »");
		click(ctx.computeOnClient(mc -> {
			WaxButton b = button(mc, label);
			return new double[] {b.getX() + b.getWidth() / 2.0, b.getY() + b.getHeight() / 2.0};
		}));
	}

	private boolean client(int ticks, Predicate<Minecraft> ok) {
		return TestKit.waitClient(ctx, ticks, ok);
	}

	private void undo() {
		ctx.getInput().pressKey(InputConstants.KEY_BACKSPACE);
		ctx.waitTicks(8);
	}

	private ServerPlayer player(net.minecraft.server.MinecraftServer s) {
		return s.getPlayerList().getPlayerByName(me);
	}

	private Plan plan() {
		return bench(EtabliScreen::plan);
	}

	/** L'empreinte des blocs autour de là, sur le serveur, puis chez le joueur : ils doivent être les mêmes à la fin. */
	private int[] blocks(BlockPos c) {
		int server = world.getServer().computeOnServer(s -> hash(player(s).level(), c));
		return new int[] {server, ctx.computeOnClient(mc -> hash(mc.level, c))};
	}

	private static int hash(net.minecraft.world.level.Level level, BlockPos c) {
		int h = 0;
		for (BlockPos b : BlockPos.betweenClosed(c.offset(-9, -1, -9), c.offset(9, 22, 9))) {
			h = 31 * h + Block.getId(level.getBlockState(b));
		}
		return h;
	}

	private int count(BlockPos c, Predicate<Block> ok) {
		return world.getServer().computeOnServer(s -> {
			int n = 0;
			for (BlockPos b : BlockPos.betweenClosed(c.offset(-9, -1, -9), c.offset(9, 22, 9))) {
				n += ok.test(player(s).level().getBlockState(b).getBlock()) ? 1 : 0;
			}
			return n;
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
			try {
				ctx.getInput().resizeWindow(1600, 900);
				catalogue();
				village();
			} finally {
				ctx.getInput().resizeWindow(854, 480);
			}
		}
	}

	/** Le milieu de la face extérieure d'une case du mur nord : c'est elle que la caméra voit d'abord. */
	private static Vec3 nord(Plan p, int x, int y) {
		return new Vec3(x + 0.5, y + 0.5, p.z0());
	}

	/** Une case pleine du mur nord, au rez-de-chaussée, sans porte ni fenêtre à côté. */
	private int plein(Plan p, int not) {
		return world.getServer().computeOnServer(s -> {
			ServerLevel l = (ServerLevel) player(s).level();
			for (int x = p.x0() + 1; x < p.x1(); x++) {
				boolean ok = x != not;
				for (int y = 0; y < 3; y++) {
					ok &= l.getBlockState(new BlockPos(x, p.etages()[0] + y, p.z0())).isSolidRender()
						&& l.getBlockState(new BlockPos(x, p.etages()[0] + y, p.z0() - 1)).isAir();
				}
				if (ok) {
					return x;
				}
			}
			throw new AssertionError("Échec : pas de pan de mur libre au nord");
		});
	}

	private void catalogue() {
		String id = world.getServer().computeOnServer(s -> ValcombeMod.structures().list().stream().filter(d -> "maison".equals(d.repere))
			.findFirst().orElseThrow().id);
		ctx.setScreen(() -> new StructureSheetPage(id));
		ctx.waitTicks(20);
		shot("0-fiche");
		check(TestKit.pressHd(ctx, StructureSheetPage.EDIT), "« Modifier » sur la fiche de la structure");
		check(client(2400, mc -> mc.gui.screen() instanceof EtabliScreen), "l'établi s'ouvre sur sa parcelle");
		ctx.waitTicks(60);
		Plan p = plan();
		check(p.murs(), "ses murs sont reconnus : " + p);
		BlockPos c = new BlockPos((p.x0() + p.x1()) / 2, p.etages()[0], (p.z0() + p.z1()) / 2);
		int[] before = blocks(c);
		check(before[0] == before[1], "le joueur voit les blocs du serveur");
		shot("1-ouvert");

		// Une fenêtre : prise en bas, posée dans le mur.
		int y = p.etages()[0] + 1;
		int x = plein(p, -999);
		int glass = count(c, b -> b instanceof IronBarsBlock);
		drag(tile("Fenêtre"), at(nord(p, x, y)), "2-fenetre-apercu");
		check(count(c, b -> b instanceof IronBarsBlock) == glass + 2, "fenêtre ajoutée : " + etat());
		click(at(nord(p, x, y).add(0, 0, 0.5))); // une vitre est au milieu de sa case
		check(client(20, mc -> button(mc, "Retirer") != null), "un clic la choisit : " + etat());
		shot("3-fenetre-choisie");
		press("Changer");
		double[] vitre = bench(s -> s.tile(Blocks.STAINED_GLASS_PANE.red().getName().getString()));
		check(vitre != null, "des vitraux parmi les choix");
		move(vitre);
		shot("4-matiere-apercu");
		click(vitre);
		check(count(c, b -> b == Blocks.STAINED_GLASS_PANE.red()) >= 2, "la fenêtre devient un vitrail : " + etat());
		press("Retirer");
		check(count(c, b -> b instanceof IronBarsBlock) <= glass, "fenêtre retirée, mur refermé : " + etat());
		undo();
		undo();
		undo();
		int[] now = blocks(c);
		check(now[0] == before[0] && now[1] == before[0], "trois gestes annulés, au bloc près, chez le joueur aussi");

		// La porte, glissée d'un bloc le long du mur.
		int door = world.getServer().computeOnServer(s -> {
			for (int i = p.x0() + 1; i < p.x1(); i++) {
				if (player(s).level().getBlockState(new BlockPos(i, p.etages()[0], p.z0())).getBlock() instanceof DoorBlock) {
					return i;
				}
			}
			throw new AssertionError("Échec : pas de porte au nord");
		});
		drag(at(nord(p, door, y)), at(nord(p, door + 1, y)), "4b-porte-glissee");
		check(world.getServer().computeOnServer(s -> player(s).level().getBlockState(new BlockPos(door + 1, p.etages()[0], p.z0())).getBlock()
			instanceof DoorBlock && !(player(s).level().getBlockState(new BlockPos(door, p.etages()[0], p.z0())).getBlock() instanceof DoorBlock)),
			"la porte glisse d'un bloc : " + etat());
		undo();
		check(blocks(c)[0] == before[0], "et revient");

		// Un autre toit, d'un clic ; son aperçu au survol.
		double[] roof = tile("Toit plat");
		move(roof);
		shot("5-toit-apercu");
		check(blocks(c)[0] == before[0], "l'aperçu ne touche pas au monde");
		click(roof);
		check(blocks(c)[0] != before[0], "toit changé : " + etat());
		undo();

		// Plus large, plus haute.
		press("largeur+");
		press("largeur+");
		Plan wide = plan();
		check(wide.x1() - wide.x0() == p.x1() - p.x0() + 2, "deux blocs plus large : " + etat());
		press("etage+");
		check(client(40, mc -> ((EtabliScreen) mc.gui.screen()).plan().etages().length == p.etages().length + 1), "un étage de plus : " + etat());
		ctx.waitTicks(10);
		shot("6-agrandie");
		Plan tall = plan();
		int up = tall.etages()[tall.etages().length - 1];
		drag(tile("Balcon"), at(nord(tall, (tall.x0() + tall.x1()) / 2, up + 1)), null);
		ctx.waitTicks(6);
		shot("7-balcon");

		// Dedans : le toit se soulève, on meuble.
		press("Voir dedans");
		ctx.waitTicks(10);
		int[] inside = blocks(c);
		check(inside[0] != inside[1], "le toit se soulève pour ce joueur seul");
		int beds = count(c, b -> b instanceof BedBlock);
		drag(tile("Lit"), at(new Vec3((tall.x0() + tall.x1()) / 2 + 0.5, up, (tall.z0() + tall.z1()) / 2 + 0.5)), "8-lit-apercu");
		check(count(c, b -> b instanceof BedBlock) == beds + 2, "un lit à l'étage : " + etat());
		int[] placed = blocks(c);
		Vec3 bed = new Vec3((tall.x0() + tall.x1()) / 2 + 0.5, up + 0.5, (tall.z0() + tall.z1()) / 2 + 0.5);
		drag(at(bed), at(new Vec3(tall.x0() + 2.5, up, tall.z0() + 4.5)), "8b-lit-deplace");
		check(blocks(c)[0] != placed[0] && count(c, b -> b instanceof BedBlock) == beds + 2, "le lit glisse ailleurs : " + etat());
		drag(tile("Bibliothèque"), at(new Vec3(tall.x0() + 2.5, up, tall.z1() - 0.5)), null);
		drag(tile("Tapis"), at(new Vec3(tall.x1() - 2.5, up, (tall.z0() + tall.z1()) / 2 + 0.5)), null);
		shot("9-dedans");
		while (ctx.computeOnClient(mc -> button(mc, "Voir dehors") == null)) {
			press("Étage du dessous");
		}
		ctx.waitTicks(6);
		shot("10-rez-de-chaussee");
		press("Voir dehors");
		ctx.waitTicks(10);
		now = blocks(c);
		check(now[0] == now[1], "le toit retombe, chaque bloc à sa place");
		shot("11-fini");
		press("Enregistrer");
		check(waitFor(ctx, world, 100, s -> ValcombeMod.structureWorkshop().parcel(id).etat().equals("modifiee")), "enregistrée");
		check(client(40, mc -> mc.gui.screen() == null), "et refermé");
		ctx.runOnClient(mc -> ClientState.send("vc structures originale " + id)); // le village qui suit part des maisons du mod
		ctx.waitTicks(60);

		// Une parcelle vide : la maison nue.
		ctx.runOnClient(mc -> ClientState.send("vc structures nouvelle petite Cabane"));
		ctx.waitTicks(100);
		String neuve = world.getServer().computeOnServer(s -> ValcombeMod.structureWorkshop().parcels().stream()
			.filter(n -> n.nom().equals("Cabane")).findFirst().orElseThrow().id());
		ctx.runOnClient(mc -> {
			mc.gui.setScreen(null);
			EtabliScreen.open(neuve);
		});
		check(client(200, mc -> mc.gui.screen() instanceof EtabliScreen), "l'établi s'ouvre sur une parcelle vide");
		ctx.waitTicks(20);
		click(tile("Maison nue"));
		check(client(40, mc -> ((EtabliScreen) mc.gui.screen()).plan().murs()), "une maison nue pour commencer : " + etat());
		ctx.waitTicks(10);
		shot("12-maison-nue");
		ctx.getInput().pressKey(InputConstants.KEY_ESCAPE);
		check(client(40, mc -> mc.gui.screen() == null), "Échap referme");
	}

	private static MapWorkshop mw() {
		return ValcombeMod.mapWorkshop();
	}

	private void village() {
		String name = "Établi essai " + System.currentTimeMillis() % 100000;
		ctx.runOnClient(mc -> ClientState.send("vc atelier carte village 8 petite gothique oui " + name));
		check(waitFor(ctx, world, 200, s -> mw().ateliers().stream().anyMatch(e -> e.nom().equals(name))), "atelier carte créé");
		String atelier = world.getServer().computeOnServer(s -> mw().ateliers().stream().filter(e -> e.nom().equals(name)).findFirst()
			.orElseThrow().id());
		String map = world.getServer().computeOnServer(s -> ValcombeMod.worlds().find(atelier).carte());
		try {
			check(waitFor(ctx, world, 3000, s -> mw().idle(atelier) && player(s).level() == ValcombeMod.worlds().level(atelier)), "village bâti");
			check(client(100, mc -> mc.gui.screen() instanceof SkyScreen), "vu du ciel");
			ctx.waitTicks(80);
			Village.Batiment front = world.getServer().computeOnServer(s -> mw().marks(atelier).batiments().stream()
				.filter(b -> b.repere().equals("maison")).max(java.util.Comparator.comparingInt(b -> b.pieds()[2] * 1000 + b.pieds()[0])).orElseThrow());
			BlockPos feet = new BlockPos(front.pieds()[0], front.pieds()[1], front.pieds()[2]);
			int[] before = blocks(feet);
			shot("19-ciel");
			click(at(Vec3.atCenterOf(feet).add(0, 5, 0)));
			press("Modifier");
			check(client(60, mc -> mc.gui.screen() instanceof EtabliScreen), "« Modifier » ouvre l'établi");
			ctx.waitTicks(20);
			check(plan().murs(), "murs reconnus : " + plan());
			shot("20-village");
			click(tile("Toit plat"));
			check(blocks(feet)[0] != before[0], "toit changé : " + etat());
			press("Terminé");
			check(client(20, mc -> button(mc, "Toutes les maisons") != null), "pour elle, ou pour toutes ?");
			shot("21-garder-pour");
			press("Toutes les maisons");
			check(waitFor(ctx, world, 200, s -> !fr.valcombe.mc.games.Games.main().host().busy()), "posées");
			check(client(40, mc -> mc.gui.screen() instanceof SkyScreen), "retour à la vue du ciel");
			ctx.waitTicks(30);
			shot("22-toutes");
			undo();
			ctx.waitTicks(30);
			undo();
			ctx.waitTicks(30);
			int[] now = blocks(feet);
			check(now[0] == before[0] && now[1] == before[0], "deux « Annuler » rendent le village d'avant, au bloc près");
		} finally {
			ctx.setScreen(() -> null);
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
