package justfatlard.powerstrike.gametest;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import justfatlard.better_trees.felling.Felling;
import justfatlard.pandorical.gametest.Smoke;
import justfatlard.powerstrike.Powerstrike;
import justfatlard.powerstrike.PowerstrikeConfig;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * With Better Trees installed, an enchanted axe on a log leaves it to Better Trees while Better Trees
 * is going to fell, and splits logs along their grain once the player has turned felling off.
 *
 * <p>With felling on: a bare 3x3x3 lump of logs with no crown, which Better Trees will not fell as a tree:
 * so the one log cut is all that goes, and a crack taking more would be the double felling this guards
 * against. With felling off: two trunks standing side by side, one struck from beside the other, the swing
 * driving into it: the crack splits the trunk struck up and down its grain and leaves the one beside it.
 *
 * <p>And a real tree: a dark oak, which stands on four logs and which Better Trees fells only once all four
 * are cut, taking the one log at each cut before that. The crack leaves each of those cuts alone too, and
 * splits the trunk once it lies on the ground, along the way it lies.
 */
public final class LeftToBetterTrees implements FabricClientGameTest {

	@Override
	public void runTest(ClientGameTestContext context) {
		Smoke.run(context, Powerstrike.MOD_ID, session -> {
			if (!FabricLoader.getInstance().isModLoaded("better-trees-justfatlard")) {
				throw new AssertionError("Better Trees is not loaded in the tests, so leaving logs to it is not being tested");
			}
			session.command("gamemode survival");
			session.waitTicks(2);
			session.onServer(server -> {
				PowerstrikeConfig config = Powerstrike.config();
				config.blocksAtFirstLevel = 8;
				config.deferLogsToBetterTrees = true;
				ServerLevel level = server.overworld();
				ServerPlayer player = session.player();
				BlockPos felled = player.blockPosition().offset(6, 14, 0);
				lump(level, felled);
				player.setItemInHand(InteractionHand.MAIN_HAND, axe(server.registryAccess()));
				player.gameMode.destroyBlock(felled);
				int gone = gone(level, felled);
				if (gone != 1) throw new AssertionError("with Better Trees felling, an enchanted axe took " + gone + " logs, not the one cut");
			});

			session.command("pandorical settings better-trees-justfatlard felling false");
			session.waitTicks(2);
			session.onServer(server -> {
				ServerLevel level = server.overworld();
				ServerPlayer player = session.player();
				BlockPos home = player.blockPosition();
				BlockPos struck = home.offset(6, 14, 8);
				BlockPos beside = struck.east();
				for (BlockPos at : BlockPos.betweenClosed(struck.offset(-3, -8, -2), struck.offset(3, 8, 2))) {
					level.setBlockAndUpdate(at.immutable(), Blocks.AIR.defaultBlockState());
				}
				for (int dy = -6; dy <= 6; dy++) {
					level.setBlockAndUpdate(struck.above(dy), Blocks.OAK_LOG.defaultBlockState());
					level.setBlockAndUpdate(beside.above(dy), Blocks.OAK_LOG.defaultBlockState());
				}
				// From the west, so the swing drives east, into the trunk beside.
				player.teleportTo(struck.getX() - 3.5, struck.getY() + 0.5 - player.getEyeHeight(), struck.getZ() + 0.5);
				player.lookAt(EntityAnchorArgument.Anchor.EYES, Vec3.atCenterOf(struck));
				ItemStack axe = axe(server.registryAccess());
				player.setItemInHand(InteractionHand.MAIN_HAND, axe);
				check(player.gameMode.destroyBlock(struck), "the trunk struck would not break");
				for (int dy = -6; dy <= 6; dy++) {
					boolean split = level.getBlockState(struck.above(dy)).isAir();
					check(split == (Math.abs(dy) <= 4), "with felling turned off, an enchanted axe " + (split ? "split" : "left")
						+ " the log " + dy + " up the trunk struck: it should split four up and four down its grain");
					check(level.getBlockState(beside.above(dy)).is(Blocks.OAK_LOG), "with felling turned off, an enchanted axe took the log "
						+ dy + " up the trunk beside the one struck: a log splits along its grain, not sideways");
				}
				check(axe.getDamageValue() == 9, "splitting nine logs wore the axe " + axe.getDamageValue() + " points, not nine");
				// Back on the ground, where the dark oak below is grown beside the player.
				player.teleportTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5);
			});
			session.command("pandorical settings reset better-trees-justfatlard felling");
			session.waitTicks(2);

			darkOak(session);
		});
	}

	/**
	 * A dark oak stands on four logs, and Better Trees fells it only once all four are cut; until then each
	 * cut takes its one log. The crack leaves every cut to it: a crack splitting the other feet or the trunk
	 * above would cut the tree down from under Better Trees, or leave its crown hanging. So each swing takes
	 * the one log, the fourth fells it whole, and the axe pays a point a swing. Then a swing at the trunk as
	 * it lies on the ground, logs now and not drops, takes the one log too.
	 */
	private static void darkOak(Smoke.Session session) {
		AtomicReference<BlockPos> corner = new AtomicReference<>();
		AtomicInteger standing = new AtomicInteger();
		session.onServer(server -> {
			BlockPos at = session.player().blockPosition().offset(12, 0, -20);
			server.getCommands().performPrefixedCommand(server.createCommandSourceStack(),
				"place feature minecraft:dark_oak %d %d %d".formatted(at.getX(), at.getY(), at.getZ()));
			corner.set(at);
		});
		session.waitTicks(20);
		session.onServer(server -> {
			ServerLevel level = server.overworld();
			BlockPos at = corner.get();
			int west = Integer.MAX_VALUE;
			int north = Integer.MAX_VALUE;
			int feet = 0;
			for (BlockPos pos : BlockPos.betweenClosed(at.offset(-1, 0, -1), at.offset(1, 0, 1))) {
				if (!level.getBlockState(pos).is(Blocks.DARK_OAK_LOG)) continue;
				feet++;
				west = Math.min(west, pos.getX());
				north = Math.min(north, pos.getZ());
			}
			BlockPos nw = new BlockPos(west, at.getY(), north);
			check(feet == 4, "the dark oak at " + at + " stands on " + feet + " logs, not four");
			for (BlockPos foot : new BlockPos[] {nw, nw.east(), nw.south(), nw.south().east()}) {
				check(level.getBlockState(foot).is(Blocks.DARK_OAK_LOG), "the dark oak at " + at
					+ " does not stand on a 2x2 trunk: " + foot + " holds " + level.getBlockState(foot));
			}
			corner.set(nw);
			standing.set(darkLogs(level, nw));

			PowerstrikeConfig config = Powerstrike.config();
			config.blocksAtFirstLevel = 8;
			config.deferLogsToBetterTrees = true;
			ServerPlayer player = session.player();
			// West of it, so it falls east, away from the player.
			player.teleportTo(nw.getX() - 2.5, nw.getY(), nw.getZ() + 1.0);
			player.setItemInHand(InteractionHand.MAIN_HAND, axe(server.registryAccess()));
			BlockPos[] cuts = {nw.east(), nw.south().east(), nw.south(), nw};
			for (int i = 0; i < cuts.length; i++) {
				check(player.gameMode.destroyBlock(cuts[i]), "the dark oak's foot at " + cuts[i] + " would not break");
				if (i < cuts.length - 1) {
					int left = darkLogs(level, nw);
					check(left == standing.get() - i - 1, "with " + (i + 1) + " of the dark oak's four feet cut by an enchanted axe, "
						+ left + " of its " + standing.get() + " logs stand, not " + (standing.get() - i - 1) + ": the crack took logs of a tree Better Trees owns");
					check(Felling.falling() == 0, "the dark oak at " + nw + " fell with " + (i + 1) + " of its four feet cut");
				}
			}
			check(Felling.falling() == 1, "the dark oak at " + nw + " did not fall when its fourth foot was cut, "
				+ darkLogs(level, nw) + " of its " + standing.get() + " logs standing");
			check(darkLogs(level, nw) == 0, "logs of the dark oak at " + nw + " stand after Better Trees felled it: " + darkLogs(level, nw));
			int worn = player.getMainHandItem().getDamageValue();
			check(worn == cuts.length, "four swings at the dark oak wore the axe " + worn + " points, not four: the crack broke blocks too");
		});
		session.waitTicks(80);

		// It lies east of the stump as logs now, which Better Trees leaves be: a fallen trunk is wood like any
		// other, and the crack splits it along the way it lies, the one cut and up to 8 more, with nothing
		// falling again.
		session.onServer(server -> {
			ServerLevel level = server.overworld();
			BlockPos nw = corner.get();
			check(Felling.falling() == 0, "the dark oak at " + nw + " never landed");
			BlockPos lying = nw.east(2);
			check(level.getBlockState(lying).is(Blocks.DARK_OAK_LOG), "no log lies beside the dark oak's stump at " + lying
				+ ": " + level.getBlockState(lying));
			int before = lyingLogs(level, nw);
			ServerPlayer player = session.player();
			player.setItemInHand(InteractionHand.MAIN_HAND, axe(server.registryAccess()));
			check(player.gameMode.destroyBlock(lying), "the lying log at " + lying + " would not break");
			int after = lyingLogs(level, nw);
			check(before - after > 1 && before - after <= 9, "a swing at the fallen dark oak's trunk took " + (before - after)
				+ " of its " + before + " lying logs, not the one cut and up to 8 more");
			check(Felling.falling() == 0, "the fallen dark oak fell again");
		});
	}

	/** The dark oak logs at or above a tree's foot, standing where it stood. */
	private static int darkLogs(ServerLevel level, BlockPos nw) {
		int found = 0;
		for (BlockPos pos : BlockPos.betweenClosed(nw.offset(-5, 0, -5), nw.offset(6, 20, 6))) {
			if (level.getBlockState(pos).is(Blocks.DARK_OAK_LOG)) found++;
		}
		return found;
	}

	/** The dark oak logs lying east of its stump. */
	private static int lyingLogs(ServerLevel level, BlockPos nw) {
		int found = 0;
		for (BlockPos pos : BlockPos.betweenClosed(nw.offset(2, -3, -6), nw.offset(24, 6, 7))) {
			if (level.getBlockState(pos).is(Blocks.DARK_OAK_LOG)) found++;
		}
		return found;
	}

	private static void check(boolean holds, String otherwise) {
		if (!holds) throw new AssertionError(otherwise);
	}

	private static ItemStack axe(net.minecraft.core.RegistryAccess registries) {
		ItemStack stack = new ItemStack(Items.IRON_AXE);
		stack.enchant(registries.lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Powerstrike.ENCHANTMENT), 1);
		return stack;
	}

	private static void lump(ServerLevel level, BlockPos centre) {
		for (BlockPos at : BlockPos.betweenClosed(centre.offset(-3, -3, -3), centre.offset(3, 3, 3))) {
			level.setBlockAndUpdate(at.immutable(), Blocks.AIR.defaultBlockState());
		}
		for (BlockPos at : BlockPos.betweenClosed(centre.offset(-1, -1, -1), centre.offset(1, 1, 1))) {
			level.setBlockAndUpdate(at.immutable(), Blocks.OAK_LOG.defaultBlockState());
		}
	}

	private static int gone(ServerLevel level, BlockPos centre) {
		int gone = 0;
		for (BlockPos at : BlockPos.betweenClosed(centre.offset(-1, -1, -1), centre.offset(1, 1, 1))) {
			if (level.getBlockState(at).isAir()) gone++;
		}
		return gone;
	}
}
