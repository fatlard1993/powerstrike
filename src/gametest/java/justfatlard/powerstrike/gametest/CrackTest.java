package justfatlard.powerstrike.gametest;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import justfatlard.pandorical.gametest.Smoke;
import justfatlard.powerstrike.Crack;
import justfatlard.powerstrike.Powerstrike;
import justfatlard.powerstrike.PowerstrikeConfig;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SwingAnimationType;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * An enchanted pickaxe mined through the player's own break, the way a finished swing breaks a block,
 * with the player placed and looking so the swing goes the way each case needs:
 *
 * <ul>
 * <li>a straight seam of iron ore in stone, struck along it, cracks exactly the level's length on in a
 * line the way the swing went (iron ore being harder than a log, four fifths of it: 4 at level I, 9 at
 * III), its deepslate kind included and nothing behind the face struck, while the
 * stone and the coal beside it stay; a point of durability goes per block, each block's raw iron lies
 * where that block stood, and the preview's plan is the crack that broke</li>
 * <li>the same seam struck across, with the face behind it stone, follows the vein both ways rather
 * than filling a sphere: an ore beside the block hit and one in front of the face stay</li>
 * <li>solid stone with branching at its most: the crack runs its full length straight in and branches,
 * but never past the level's count, never farther than its length, and never back out of the face;
 * solid obsidian struck the same way cracks a fifth as far and far fewer blocks</li>
 * <li>a Powerstrike tool swung at a block is given the whack swing, and loses it with the enchantment,
 * while a tool swinging some way of its own keeps it</li>
 * <li>a pickaxe in dirt, the wrong tool, breaks only the one; a nearly worn pickaxe stops a point short
 * of breaking</li>
 * </ul>
 */
public final class CrackTest implements FabricClientGameTest {

	@Override
	public void runTest(ClientGameTestContext context) {
		Smoke.run(context, Powerstrike.MOD_ID, session -> {
			session.command("gamemode survival");
			session.waitTicks(2);
			session.onServer(server -> {
				ServerLevel level = server.overworld();
				ServerPlayer player = session.player();
				PowerstrikeConfig config = Powerstrike.config();
				config.blocksAtFirstLevel = 8;
				config.blocksPerLevel = 12;
				config.lengthAtFirstLevel = 5;
				config.lengthPerLevel = 3;
				config.branchingAtFirstLevel = 0.2;
				config.branchingPerLevel = 0.2;
				config.spareTool = true;
				config.naturalOnly = true;

				config.fullHardness = 2.0;
				BlockPos home = player.blockPosition();
				BlockPos base = home.offset(6, 14, 0);

				along(level, player, server.registryAccess(), base.offset(0, 0, 20), 1, 4);
				along(level, player, server.registryAccess(), base.offset(0, 0, 28), 3, 9);
				across(level, player, server.registryAccess(), config, base.offset(0, 0, 38));
				int stone = bounded(level, player, server.registryAccess(), config, base.offset(24, 0, -30), Blocks.STONE, Items.IRON_PICKAXE, 11, 32);
				int obsidian = bounded(level, player, server.registryAccess(), config, base.offset(-30, 0, -30), Blocks.OBSIDIAN, Items.DIAMOND_PICKAXE, 2, 6);
				check(obsidian * 2 < stone, "a level III strike into obsidian broke " + obsidian + " blocks to stone's " + stone
					+ ": the harder the block, the less a blow carries");
				player.teleportTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5);

				swing(level, player, server.registryAccess(), base.offset(0, 0, -16));
				aimed(level, player, base.offset(-12, 0, -16));

				// The wrong tool: a pickaxe in a patch of dirt.
				BlockPos dirt = base.offset(8, 0, 0);
				ore(level, dirt, Blocks.DIRT);
				player.setItemInHand(InteractionHand.MAIN_HAND, pickaxe(server.registryAccess(), 3));
				player.gameMode.destroyBlock(dirt);
				check(count(level, dirt, 1) == 1, "a pickaxe in dirt broke " + count(level, dirt, 1) + " blocks, not just the one hit");

				// Nearly worn: four left, so the block hit and two more, and one point is kept.
				BlockPos worn = base.offset(8, 0, 8);
				ore(level, worn, Blocks.IRON_ORE);
				ItemStack tired = pickaxe(server.registryAccess(), 3);
				tired.setDamageValue(tired.getMaxDamage() - 4);
				player.setItemInHand(InteractionHand.MAIN_HAND, tired);
				player.gameMode.destroyBlock(worn);
				check(!tired.isEmpty() && tired.getMaxDamage() - tired.getDamageValue() == 1,
					"a pickaxe with four points left ended with " + (tired.getMaxDamage() - tired.getDamageValue()) + ", not one");
				check(count(level, worn, 1) == 3, "a pickaxe with four points left broke " + count(level, worn, 1) + " blocks, not three");
			});
		});
	}

	/**
	 * A seam of iron ore running east through stone, from three blocks west of {@code hit} to sixteen east,
	 * one of it deepslate iron ore and a coal ore touching it, struck from the west: the crack runs east
	 * along it exactly {@code length} blocks.
	 */
	private static void along(ServerLevel level, ServerPlayer player, net.minecraft.core.RegistryAccess registries,
			BlockPos hit, int enchantment, int length) {
		fill(level, hit.offset(-8, -3, -3), hit.offset(18, 3, 3), Blocks.AIR);
		fill(level, hit.offset(0, -2, -2), hit.offset(18, 2, 2), Blocks.STONE);
		for (int dx = -3; dx <= 16; dx++) level.setBlockAndUpdate(hit.east(dx), Blocks.IRON_ORE.defaultBlockState());
		level.setBlockAndUpdate(hit.east(3), Blocks.DEEPSLATE_IRON_ORE.defaultBlockState());
		level.setBlockAndUpdate(hit.east(2).above(), Blocks.COAL_ORE.defaultBlockState());
		aim(player, hit, Vec3.atCenterOf(hit).add(-6, 0, 0));
		ItemStack pickaxe = pickaxe(registries, enchantment);
		player.setItemInHand(InteractionHand.MAIN_HAND, pickaxe);
		player.setShiftKeyDown(false);

		Set<BlockPos> planned = new HashSet<>(Crack.plan(level, player, hit, level.getBlockState(hit), pickaxe, enchantment));
		check(player.gameMode.destroyBlock(hit), "the block hit would not break");
		String what = "a level " + enchantment + " strike along a seam of ore";
		for (int dx = -3; dx <= 16; dx++) {
			boolean broken = level.getBlockState(hit.east(dx)).isAir();
			boolean crack = dx >= 0 && dx <= length;
			check(broken == crack, what + " " + (broken ? "broke" : "left") + " the ore " + dx + " east of the block hit: the crack should run 0 to "
				+ length + " east, along the swing, and nothing west");
		}
		check(level.getBlockState(hit.east(2).above()).is(Blocks.COAL_ORE), what + " took the coal ore beside it");
		for (int dx = 0; dx <= length + 1; dx++) {
			check(level.getBlockState(hit.east(dx).above()).is(dx == 2 ? Blocks.COAL_ORE : Blocks.STONE)
				&& level.getBlockState(hit.east(dx).below()).is(Blocks.STONE)
				&& level.getBlockState(hit.east(dx).north()).is(Blocks.STONE)
				&& level.getBlockState(hit.east(dx).south()).is(Blocks.STONE), what + " broke the stone round the seam " + dx + " east");
		}
		check(pickaxe.getDamageValue() == length + 1, (length + 1) + " blocks cost the pickaxe " + pickaxe.getDamageValue() + " durability");

		Set<BlockPos> broke = new HashSet<>();
		for (int dx = 1; dx <= length; dx++) broke.add(hit.east(dx));
		check(planned.equals(broke), "the preview planned " + planned.size() + " blocks, " + planned + ", not the " + broke.size() + " the strike broke");

		// Each block's raw iron lies where that block stood, not gathered anywhere.
		List<ItemEntity> drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(hit).inflate(20));
		for (int dx = -1; dx <= length + 1; dx++) {
			BlockPos at = hit.east(dx);
			int raw = 0;
			for (ItemEntity item : drops) {
				if (item.blockPosition().equals(at) && item.getItem().is(Items.RAW_IRON)) raw += item.getItem().getCount();
			}
			int expected = dx >= 0 && dx <= length ? 1 : 0;
			check(raw == expected, raw + " raw iron lay in the block " + dx + " east of the block hit, not " + expected
				+ ": a broken block's drops land where it stood");
			}
		for (ItemEntity item : drops) item.discard();
	}

	/**
	 * A seam of iron ore running east and west, struck from the south into stone: the crack cannot go on
	 * north, so it follows the seam both ways at level I: its seven blocks (iron ore being harder than a log)
	 * are three each way and a fourth on one side, as far as its length of four. An iron ore on top
	 * of the block hit and one in front of the face struck are of the kind and touching it, and stay.
	 */
	private static void across(ServerLevel level, ServerPlayer player, net.minecraft.core.RegistryAccess registries,
			PowerstrikeConfig config, BlockPos hit) {
		fill(level, hit.offset(-10, -3, -4), hit.offset(10, 3, 4), Blocks.AIR);
		fill(level, hit.offset(-9, -2, -3), hit.offset(9, 2, 0), Blocks.STONE);
		for (int dx = -8; dx <= 8; dx++) level.setBlockAndUpdate(hit.east(dx), Blocks.IRON_ORE.defaultBlockState());
		level.setBlockAndUpdate(hit.above(), Blocks.IRON_ORE.defaultBlockState());
		level.setBlockAndUpdate(hit.south(), Blocks.IRON_ORE.defaultBlockState());
		aim(player, hit, Vec3.atCenterOf(hit).add(0, 0, 6));
		player.setItemInHand(InteractionHand.MAIN_HAND, pickaxe(registries, 1));
		double branching = config.branchingAtFirstLevel;
		config.branchingAtFirstLevel = 0;
		try {
			check(player.gameMode.destroyBlock(hit), "the block hit would not break");
		} finally {
			config.branchingAtFirstLevel = branching;
		}
		int fourth = 0;
		for (int dx = -8; dx <= 8; dx++) {
			boolean broken = level.getBlockState(hit.east(dx)).isAir();
			if (Math.abs(dx) == 4) {
				if (broken) fourth++;
				continue;
			}
			check(broken == (Math.abs(dx) <= 3), "a strike across a seam " + (broken ? "broke" : "left") + " the ore " + dx
				+ " east of the block hit: it should follow the seam three each way and a fourth on one side");
		}
		check(fourth == 1, "a strike across a seam broke " + fourth + " of the ores four either side, not one");
		check(level.getBlockState(hit.above()).is(Blocks.IRON_ORE), "a strike across a seam took the lone ore on top of the block hit");
		check(level.getBlockState(hit.south()).is(Blocks.IRON_ORE), "a strike across a seam took the ore in front of the face struck");
	}

	/**
	 * A solid block of {@code block} struck from the west at level III with branching at its most: the crack
	 * runs {@code length} straight in, splits, and stays inside {@code budget}, its length and the face
	 * struck. The preview plans the same branches the strike breaks. Returns how many blocks broke.
	 */
	private static int bounded(ServerLevel level, ServerPlayer player, net.minecraft.core.RegistryAccess registries,
			PowerstrikeConfig config, BlockPos hit, Block block, net.minecraft.world.item.Item tool, int length, int budget) {
		String what = "a level III strike into " + block.getName().getString();
		int reach = 11;
		BlockPos low = hit.offset(0, -reach - 1, -reach - 1);
		BlockPos high = hit.offset(reach + 2, reach + 1, reach + 1);
		fill(level, hit.offset(-8, -reach - 1, -reach - 1), hit.offset(-1, reach + 1, reach + 1), Blocks.AIR);
		fill(level, low, high, block);
		aim(player, hit, Vec3.atCenterOf(hit).add(-6, 0, 0));
		ItemStack pickaxe = new ItemStack(tool);
		pickaxe.enchant(registries.lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Powerstrike.ENCHANTMENT), 3);
		player.setItemInHand(InteractionHand.MAIN_HAND, pickaxe);
		double first = config.branchingAtFirstLevel;
		double per = config.branchingPerLevel;
		config.branchingAtFirstLevel = 1;
		config.branchingPerLevel = 1;
		Set<BlockPos> planned;
		try {
			planned = new HashSet<>(Crack.plan(level, player, hit, level.getBlockState(hit), pickaxe, 3));
			check(player.gameMode.destroyBlock(hit), what + ": the block hit would not break");
		} finally {
			config.branchingAtFirstLevel = first;
			config.branchingPerLevel = per;
		}
		Set<BlockPos> broke = new HashSet<>();
		for (BlockPos at : BlockPos.betweenClosed(low, high)) {
			if (level.getBlockState(at).isAir()) broke.add(at.immutable());
		}
		check(broke.size() <= budget + 1, what + " broke " + broke.size() + " blocks, more than the one hit and " + budget);
		for (int dx = 0; dx <= length; dx++) {
			check(broke.contains(hit.east(dx)), what + " did not run straight in to " + dx + " blocks: " + broke.size() + " broken");
		}
		check(!broke.contains(hit.east(length + 1)), what + " ran on past its length of " + length);
		int off = 0;
		for (BlockPos at : broke) {
			int dx = at.getX() - hit.getX();
			int far = Math.max(Math.abs(dx), Math.max(Math.abs(at.getY() - hit.getY()), Math.abs(at.getZ() - hit.getZ())));
			check(dx >= 0, what + " broke " + at + ", back out of the face struck");
			check(far <= length, what + " broke " + at + ", " + far + " from the block hit, past its length of " + length);
			if (at.getY() != hit.getY() || at.getZ() != hit.getZ()) off++;
		}
		check(off > 0, what + " with branching at its most never branched off its line");
		int count = broke.size();
		broke.remove(hit);
		check(planned.equals(broke), what + ": the preview planned " + planned.size() + " blocks and the strike broke " + broke.size()
			+ ": they draw one crack");
		return count;
	}

	/**
	 * A Powerstrike pickaxe swung at a block takes the whack swing; with the enchantment gone, the next
	 * swing takes it off again; a plain pickaxe given a stab of its own keeps the stab.
	 */
	private static void swing(ServerLevel level, ServerPlayer player, net.minecraft.core.RegistryAccess registries, BlockPos at) {
		ore(level, at, Blocks.STONE);
		ItemStack pickaxe = pickaxe(registries, 1);
		player.setItemInHand(InteractionHand.MAIN_HAND, pickaxe);
		AttackBlockCallback.EVENT.invoker().interact(player, level, InteractionHand.MAIN_HAND, at, Direction.UP);
		SwingAnimation swing = pickaxe.get(DataComponents.ATTACK_ANIMATION);
		check(pickaxe.hasNonDefault(DataComponents.ATTACK_ANIMATION) && swing != null && swing.type() == SwingAnimationType.WHACK
			&& swing.duration() == 10, "a Powerstrike pickaxe swung at a block swings " + swing + ", not a whack of 10 ticks");
		pickaxe.remove(DataComponents.ENCHANTMENTS);
		AttackBlockCallback.EVENT.invoker().interact(player, level, InteractionHand.MAIN_HAND, at, Direction.UP);
		check(!pickaxe.hasNonDefault(DataComponents.ATTACK_ANIMATION), "a pickaxe that lost Powerstrike still swings "
			+ pickaxe.get(DataComponents.ATTACK_ANIMATION));
		ItemStack stabbing = new ItemStack(Items.IRON_PICKAXE);
		SwingAnimation stab = new SwingAnimation(SwingAnimationType.STAB, 5);
		stabbing.set(DataComponents.ATTACK_ANIMATION, stab);
		player.setItemInHand(InteractionHand.MAIN_HAND, stabbing);
		AttackBlockCallback.EVENT.invoker().interact(player, level, InteractionHand.MAIN_HAND, at, Direction.UP);
		check(stab.equals(stabbing.get(DataComponents.ATTACK_ANIMATION)), "a plain pickaxe's own stab became " + stabbing.get(DataComponents.ATTACK_ANIMATION));
	}

	/**
	 * The way a swing drives: straight on into a wall; along the floor, not down into it, for a block at
	 * the player's feet seen over its top at a slant, as the lower block of a tunnel's face is once the
	 * upper is mined; and down only for a block looked down on steeply.
	 */
	private static void aimed(ServerLevel level, ServerPlayer player, BlockPos at) {
		fill(level, at.offset(-4, -2, -2), at.offset(4, 4, 2), Blocks.AIR);
		fill(level, at.offset(0, -2, -2), at.offset(2, 0, 2), Blocks.STONE);
		aim(player, at, Vec3.atCenterOf(at).add(-3, 0, 0));
		check(Crack.swing(player, at) == Direction.EAST, "a level swing at a wall drives " + Crack.swing(player, at) + ", not east into it");
		aim(player, at, Vec3.atCenterOf(at).add(-1.5, 1.6, 0));
		check(Crack.swing(player, at) == Direction.EAST, "a swing looking down at a slant (" + Math.round(player.getXRot())
			+ " degrees) over the block's top drives " + Crack.swing(player, at) + ", not on east along the floor");
		aim(player, at, Vec3.atCenterOf(at).add(-0.3, 2.2, 0));
		check(Crack.swing(player, at) == Direction.DOWN, "a swing looking steeply down (" + Math.round(player.getXRot())
			+ " degrees) at the floor drives " + Crack.swing(player, at) + ", not down");
		fill(level, at.offset(-4, -2, -2), at.offset(4, 4, 2), Blocks.AIR);
	}

	/** Puts the player's eye at {@code eye}, looking at the middle of {@code at}. */
	private static void aim(ServerPlayer player, BlockPos at, Vec3 eye) {
		player.teleportTo(eye.x, eye.y - player.getEyeHeight(), eye.z);
		player.lookAt(EntityAnchorArgument.Anchor.EYES, Vec3.atCenterOf(at));
	}

	private static ItemStack pickaxe(net.minecraft.core.RegistryAccess registries, int enchantment) {
		ItemStack stack = new ItemStack(Items.IRON_PICKAXE);
		stack.enchant(registries.lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Powerstrike.ENCHANTMENT), enchantment);
		return stack;
	}

	private static void fill(ServerLevel level, BlockPos from, BlockPos to, Block block) {
		for (BlockPos at : BlockPos.betweenClosed(from, to)) level.setBlockAndUpdate(at.immutable(), block.defaultBlockState());
	}

	/** A 3x3x3 cube of one block, centred on {@code centre}, with air round it. */
	private static void ore(ServerLevel level, BlockPos centre, Block block) {
		fill(level, centre.offset(-3, -3, -3), centre.offset(3, 3, 3), Blocks.AIR);
		fill(level, centre.offset(-1, -1, -1), centre.offset(1, 1, 1), block);
	}

	private static int count(ServerLevel level, BlockPos centre, int half) {
		int gone = 0;
		for (BlockPos at : BlockPos.betweenClosed(centre.offset(-half, -half, -half), centre.offset(half, half, half))) {
			if (level.getBlockState(at).isAir()) gone++;
		}
		return gone;
	}

	private static void check(boolean holds, String otherwise) {
		if (!holds) throw new AssertionError(otherwise);
	}
}
