package justfatlard.powerstrike.gametest;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

import justfatlard.pandorical.api.PandoricalApi;
import justfatlard.pandorical.gametest.Pictures;
import justfatlard.powerstrike.Powerstrike;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerConnection;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * The pictures for the readme: a seam of iron ore across a rock face, struck with a Powerstrike III
 * pickaxe, the gold motes tracing the crack that will run along it; and the same face once the
 * block gives, the seam split out along its length.
 */
public final class Showcase implements FabricClientGameTest {
	private static final long SEED = 20261218L;
	/** The seam, as steps across and up the face from the block struck. */
	private static final int[][] SEAM = {{-4, -1}, {-3, -1}, {-2, -1}, {-2, 0}, {-1, 0}, {0, 0}, {1, 0}, {1, 1}, {2, 1}, {3, 1}};

	@Override
	public void runTest(ClientGameTestContext context) {
		// Only a picture comes of this, so without -Ppictures its world is not built at all.
		if (!Pictures.wanted()) return;
		try (TestSingleplayerContext world = Pictures.world(context, SEED)) {
			TestServerContext server = world.getServer();
			TestServerConnection connection = world.getConnection();
			server.waitFor(s -> PandoricalApi.isAvailable(connection.getServerPlayer()));
			Pictures.stage(context, server, Pictures.MORNING);

			BlockPos lawn = server.computeOnServer(s -> {
				BlockPos spawn = connection.getServerPlayer().blockPosition();
				BlockPos flat = Pictures.flattest(s.overworld(), spawn, "minecraft:plains", 600, 16);
				return flat == null ? spawn : flat;
			});
			Pictures.look(server, Vec3.atBottomCenterOf(lawn).add(0, 4, -8), Vec3.atBottomCenterOf(lawn));
			Pictures.settle(context, connection);

			// A face of stone looking north, with the seam across it; the block struck is at eye height.
			BlockPos hit = server.computeOnServer(s -> {
				ServerLevel level = s.overworld();
				BlockPos ground = Pictures.ground(level, lawn.getX(), lawn.getZ());
				Pictures.clearAround(level, ground, 10, 10);
				BlockPos face = ground.south(3);
				for (BlockPos at : BlockPos.betweenClosed(face.offset(-7, -1, 0), face.offset(7, 5, 4))) {
					level.setBlockAndUpdate(at.immutable(), Blocks.STONE.defaultBlockState());
				}
				BlockPos struck = face.above(2);
				for (int[] step : SEAM) {
					level.setBlockAndUpdate(struck.offset(-step[0], step[1], 0), Blocks.IRON_ORE.defaultBlockState());
				}
				return struck;
			});
			server.runCommand("gamemode survival @a");
			server.runOnServer(s -> {
				ServerPlayer player = connection.getServerPlayer();
				ItemStack pickaxe = new ItemStack(Items.IRON_PICKAXE);
				pickaxe.enchant(s.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Powerstrike.ENCHANTMENT), 3);
				player.getInventory().setItem(0, pickaxe);
				player.getInventory().setSelectedSlot(0);
			});
			Vec3 eye = Vec3.atBottomCenterOf(hit.north(5)).add(0, -2, 0);
			Pictures.look(server, eye, Vec3.atCenterOf(hit).add(0, 0, -0.5));
			Pictures.settle(context, connection);

			// Mining started, as the first swing at a block starts it, a few times over so the motes are thick.
			for (int swing = 0; swing < 3; swing++) {
				server.runOnServer(s -> {
					ServerPlayer player = connection.getServerPlayer();
					AttackBlockCallback.EVENT.invoker().interact(player, s.overworld(), InteractionHand.MAIN_HAND, hit, Direction.NORTH);
				});
				context.waitTicks(2);
			}
			// Straight away rather than through Pictures.shoot, which waits a second on the world first:
			// a mote is gone in about one.
			Path shot = context.takeScreenshot(TestScreenshotOptions.of("crack").withSize(Pictures.WIDTH, Pictures.HEIGHT)
				.disableCounterPrefix());
			keep(shot, "crack");

			// And struck through: the seam gone from the face, its iron where each block stood.
			server.runOnServer(s -> connection.getServerPlayer().gameMode.destroyBlock(hit));
			context.waitTicks(10);
			Pictures.shoot(context, connection, "cracked");
		}
	}

	/** Into the mod's screenshots/ folder, as Pictures.shoot keeps its own. */
	private static void keep(Path shot, String name) {
		// The test runs in <mod>/build/run/clientGameTest.
		Path folder = Path.of("").toAbsolutePath().getParent().getParent().getParent().resolve("screenshots");
		try {
			Files.createDirectories(folder);
			Files.copy(shot, folder.resolve(name + ".png"), StandardCopyOption.REPLACE_EXISTING);
		} catch (IOException e) {
			throw new AssertionError("could not keep the picture " + name + " in " + folder, e);
		}
	}
}
