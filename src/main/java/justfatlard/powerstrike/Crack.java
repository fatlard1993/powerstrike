package justfatlard.powerstrike;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import justfatlard.pandorical.api.PandoricalApi;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.Tool;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;

/**
 * The crack a Powerstrike swing drives through the blocks beyond the one it broke, and breaking them.
 *
 * <p><b>The shape.</b> The crack starts at the block hit and runs on through connected blocks of the same
 * kind, one step at a time, never more than the level's length in steps from it and never more than the
 * level's count of blocks:
 *
 * <ul>
 * <li><b>Stone, ore, dirt and the rest</b> crack in the direction of the swing: into the face the player's
 * line of sight entered the block by, snapped to that face, so a swing at a wall drives into the wall and a
 * swing looking steeply down at the floor drives down; a top or bottom face seen at a slant drives on the
 * way the player faces instead. Each step goes straight on while the block ahead is of the same kind.
 * Where it is not, the crack turns along the vein: to the neighbouring block of the kind (any of the 26,
 * so a vein running corner to corner is followed) that best carries on, a block with more of the vein
 * beyond it first, then the one most along the swing, then a face before an edge before a corner; and if
 * the vein also runs the opposite way from there, the crack runs both ways along it, as a crack meeting a
 * seam does. It never turns back on itself, nor comes back out of the face that was struck.</li>
 * <li><b>Branches.</b> At each block the crack may split off sideways, at an angle onward, with a chance
 * that is the level's branching at the block hit and fades to none at the crack's full length. A branch
 * walks as the crack does, and may itself split.</li>
 * <li><b>Logs</b> split along the grain instead: both ways along the log's axis from the block hit, up
 * and down a standing trunk or along a lying one, only into logs of the kind lying the same way, and
 * never sideways, so a trunk splits without taking the one beside it.</li>
 * </ul>
 *
 * <p><b>Density.</b> The harder the block hit, the less a blow carries: a block up to the server's full
 * hardness (2 by default: dirt, stone, logs) cracks the level's whole count and length, and a harder one
 * both times the square root of how much harder it is not, so ores and deepslate (3) crack to about four
 * fifths, deepslate ores (4.5) two thirds, ancient debris (30) a quarter and obsidian (50) a fifth.
 * A block nothing can break is never part of a crack.
 *
 * <p>The crack itself goes first and its branches after, each breadth first, nearest steps first: so the
 * crack runs its length before a branch takes from the count, a count reached partway leaves branches
 * near the block hit rather than one long one, and a grain split both ways goes evenly both ways. Every chance is drawn from a hash of the block hit, the swing and the block in
 * question, never from the order things happen in: the preview and the strike draw the same crack, and a
 * block refused partway changes nothing about the rest.
 *
 * <p><b>Breaking.</b> Every block is broken through {@code ServerPlayerGameMode.destroyBlock}, the call a
 * player's own finished swing makes. So everything that guards a break guards each one of these (Fabric's
 * break events, which spawn-lock and kragle answer, adventure mode's rules, operator blocks), and
 * everything a break pays out is paid per block, by the game: the drops where the block stood, with the
 * tool's own Fortune or Silk Touch; the experience; a point of durability, which Unbreaking may spare; and
 * the game's own hunger for a broken block. A block a guard refuses stays, and the crack does not run
 * past it.
 *
 * <p>All of this runs on the server thread, inside one tick; the static state is only ever set for the
 * length of one {@link #afterBreak}.
 */
public final class Crack {
	private Crack() {}

	/** Blocks a crack may take when the server keeps to natural ones. */
	public static final TagKey<Block> NATURAL = TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath(Powerstrike.MOD_ID, "natural"));
	/** Blocks a crack never takes, whatever the settings. */
	public static final TagKey<Block> NEVER = TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath(Powerstrike.MOD_ID, "never"));

	private static final boolean BETTER_TREES = FabricLoader.getInstance().isModLoaded("better-trees-justfatlard");

	/** Set while a crack is breaking, so the breaks it makes do not each start a crack of their own. */
	private static boolean breaking = false;

	/** The level of Powerstrike on a tool, 0 for none. */
	public static int levelOf(ServerLevel level, ItemStack tool) {
		if (tool.isEmpty()) return 0;
		return level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).get(Powerstrike.ENCHANTMENT)
			.map(holder -> EnchantmentHelper.getItemEnchantmentLevel(holder, tool))
			.orElse(0);
	}

	/**
	 * Whether this player's swings strike through at all: every one does, sneaking or not, except a fake
	 * player's, one in creative or spectating, and one held at the gate.
	 */
	static boolean wanted(ServerPlayer player) {
		if (player instanceof FakePlayer || player.isSpectator() || player.isCreative()) return false;
		return !PandoricalApi.isHeld(player);
	}

	/**
	 * What counts as the same material as the block hit: the same block, or a block sharing one of its
	 * families. A family is any block tag under {@code powerstrike-justfatlard:family/}, so the stone and
	 * deepslate kinds of an ore count together, as do a log and its wood, or dirt and grass; and, unless
	 * the server says otherwise, each {@code c:ores/<metal>} tag, which pairs another mod's ores the
	 * same way. A datapack adds a family by adding a tag.
	 */
	record Kind(Block block, Set<TagKey<Block>> families) {
		static Kind of(BlockState state, PowerstrikeConfig config) {
			return new Kind(state.getBlock(), state.tags().filter(tag -> isFamily(tag, config)).collect(Collectors.toSet()));
		}

		boolean matches(BlockState state) {
			if (state.getBlock() == block) return true;
			for (TagKey<Block> family : families) if (state.is(family)) return true;
			return false;
		}

		private static boolean isFamily(TagKey<Block> tag, PowerstrikeConfig config) {
			Identifier id = tag.location();
			if (id.getNamespace().equals(Powerstrike.MOD_ID)) return id.getPath().startsWith("family/");
			return config.conventionOreFamilies && id.getNamespace().equals("c") && id.getPath().startsWith("ores/");
		}
	}

	/** Whether a crack may take this block at all, with this tool: the tool has to be the one for it. */
	static boolean takes(BlockState state, ItemStack tool, PowerstrikeConfig config) {
		if (state.isAir() || state.is(NEVER)) return false;
		if (config.skipBlockEntities && state.hasBlockEntity()) return false;
		if (config.naturalOnly && !state.is(NATURAL)) return false;
		return tool.getDestroySpeed(state) > 1.0F && (!state.requiresCorrectToolForDrops() || tool.isCorrectToolForDrops(state));
	}

	/** Set once a Better Trees without its felling check has been met and said so. */
	private static boolean treesTooOld = false;

	/**
	 * When Better Trees will fell the tree this log stands in, it is that mod's business, and two fellings
	 * is one too many. It is asked rather than assumed, so with felling off (for the server or for this
	 * player), sneaking, or no axe in hand, the crack takes logs as it takes anything else; and a log lying
	 * on its side, a fallen trunk or a branch, is never Better Trees' to fell. A Better Trees too old to be
	 * asked gets every log left to it, as before there was a question to ask.
	 */
	static boolean leftToTrees(ServerPlayer player, BlockState state, PowerstrikeConfig config) {
		if (!BETTER_TREES || !config.deferLogsToBetterTrees || !state.is(BlockTags.LOGS)) return false;
		try {
			return TreesBridge.fells(player, state);
		} catch (LinkageError tooOld) {
			if (!treesTooOld) {
				treesTooOld = true;
				Powerstrike.LOGGER.warn("Better Trees is too old to say when it fells a tree, so every log is left to it", tooOld);
			}
			return true;
		}
	}

	/** How steeply a player looks down (or up) before a swing at a top (or bottom) face drives down (or up). */
	static final float STEEP = 60.0F;

	/**
	 * The way the swing drives into the block: in through the face the player's line of sight enters it
	 * by. A sight line that misses the block (the player turned away as it broke) falls back on the face
	 * nearest the player's eye. A top or bottom face counts only for a steep look: at a slant over a
	 * block's top, as at the lower block of a tunnel's face once the upper is mined, the swing drives on
	 * the way the player faces instead of down into the floor.
	 */
	public static Direction swing(ServerPlayer player, BlockPos origin) {
		Vec3 eye = player.getEyePosition();
		Vec3 centre = Vec3.atCenterOf(origin);
		Vec3 far = eye.add(player.getLookAngle().scale(eye.distanceTo(centre) + 2));
		BlockHitResult hit = Shapes.block().clip(eye, far, origin);
		Direction into = hit != null ? hit.getDirection().getOpposite() : Direction.getApproximateNearest(centre.subtract(eye));
		if (into.getAxis() == Direction.Axis.Y && Math.abs(player.getXRot()) < STEEP) return player.getDirection();
		return into;
	}

	/** The axis a log splits along, or null for a block with no grain. */
	static Direction.Axis grain(BlockState state) {
		if (!state.is(BlockTags.LOGS) || !state.hasProperty(BlockStateProperties.AXIS)) return null;
		return state.getValue(BlockStateProperties.AXIS);
	}

	/**
	 * After a player broke a block with their own swing, and the tool has paid for it and it has dropped:
	 * break the rest of the crack.
	 *
	 * @param state the block as it was before it broke
	 */
	public static void afterBreak(ServerLevel level, ServerPlayer player, BlockPos origin, BlockState state) {
		if (breaking || !wanted(player)) return;
		ItemStack tool = player.getMainHandItem();
		int enchantment = levelOf(level, tool);
		if (enchantment <= 0) return;
		PowerstrikeConfig config = Powerstrike.config();
		if (!takes(state, tool, config) || leftToTrees(player, state, config)) return;

		breaking = true;
		try {
			List<BlockPos> cracked = walk(level, origin, state, swing(player, origin), tool, config, enchantment, at -> {
				if (tool.isEmpty() || player.getMainHandItem() != tool) return Step.STOP;
				if (config.spareTool && wouldBreak(tool)) return Step.STOP;
				if (!level.mayInteract(player, at)) return Step.SKIP;
				if (!player.gameMode.destroyBlock(at)) return Step.SKIP;
				if (config.exhaustionPerBlock > 0) player.causeFoodExhaustion((float) config.exhaustionPerBlock);
				return Step.TAKEN;
			});
			if (!cracked.isEmpty()) Strike.split(level, origin, state);
		} catch (RuntimeException e) {
			Powerstrike.LOGGER.warn("A crack at {} stopped partway", origin, e);
		} finally {
			breaking = false;
		}
	}

	enum Step { TAKEN, SKIP, STOP }

	/** Whether one more block would take the tool's last point of durability, or more. */
	static boolean wouldBreak(ItemStack tool) {
		if (!tool.isDamageableItem()) return false;
		return tool.getMaxDamage() - tool.getDamageValue() <= cost(tool);
	}

	/** What breaking one block costs the tool, before Unbreaking. */
	private static int cost(ItemStack tool) {
		Tool component = tool.get(DataComponents.TOOL);
		return component == null ? 1 : Math.max(1, component.damagePerBlock());
	}

	/** A step between neighbouring blocks, each part -1, 0 or 1. */
	private record Heading(int x, int y, int z) {
		static Heading of(Direction direction) {
			return new Heading(direction.getStepX(), direction.getStepY(), direction.getStepZ());
		}

		int dot(Heading other) {
			return x * other.x + y * other.y + z * other.z;
		}

		int size() {
			return Math.abs(x) + Math.abs(y) + Math.abs(z);
		}

		Heading opposite() {
			return new Heading(-x, -y, -z);
		}

		Heading plus(Heading other) {
			return new Heading(Integer.signum(x + other.x), Integer.signum(y + other.y), Integer.signum(z + other.z));
		}

		BlockPos from(BlockPos pos) {
			return pos.offset(x, y, z);
		}
	}

	private static final List<Heading> NEIGHBOURS = new ArrayList<>();
	private static final List<Heading> FACES = new ArrayList<>();
	static {
		for (int x = -1; x <= 1; x++) for (int y = -1; y <= 1; y++) for (int z = -1; z <= 1; z++) {
			if (x == 0 && y == 0 && z == 0) continue;
			Heading heading = new Heading(x, y, z);
			NEIGHBOURS.add(heading);
			if (heading.size() == 1) FACES.add(heading);
		}
	}

	/**
	 * A block the crack will try next: where, which way it is running there, how many steps out, and how
	 * many splits from the crack itself (0 for the crack, 1 for a branch off it), in the order reached.
	 */
	private record Front(BlockPos at, Heading heading, int depth, int split, long order) {}

	/** The crack before its branches, then nearer before farther, then first reached first. */
	private static final Comparator<Front> NEXT = Comparator.comparingInt(Front::split)
		.thenComparingInt(Front::depth).thenComparingLong(Front::order);

	/**
	 * Everything a crack needs to know to walk, fixed when it starts: what it may break, which way the
	 * swing went, and the hash its chances are drawn from.
	 */
	private static final class Walk {
		final ServerLevel level;
		final BlockPos origin;
		final Kind kind;
		final Direction.Axis grain;
		final Heading swing;
		final ItemStack tool;
		final PowerstrikeConfig config;
		final int length;
		final double branching;
		final long seed;
		final Set<BlockPos> claimed = new HashSet<>();
		final PriorityQueue<Front> fronts = new PriorityQueue<>(NEXT);
		long reached = 0;

		void add(BlockPos at, Heading heading, int depth, int split) {
			fronts.add(new Front(at, heading, depth, split, reached++));
		}

		Walk(ServerLevel level, BlockPos origin, BlockState state, Direction swing, ItemStack tool, PowerstrikeConfig config, int length, double branching) {
			this.level = level;
			this.origin = origin;
			this.kind = Kind.of(state, config);
			this.grain = grain(state);
			this.swing = Heading.of(swing);
			this.tool = tool;
			this.config = config;
			this.length = length;
			this.branching = branching;
			this.seed = mix(origin.asLong() * 31 + swing.ordinal());
		}

		/** Whether the crack can go into this block: unclaimed, loaded, the kind, breakable, and in front. */
		boolean open(BlockPos pos) {
			if (claimed.contains(pos)) return false;
			if (grain == null && behind(pos)) return false;
			if (!level.hasChunkAt(pos)) return false;
			BlockState state = level.getBlockState(pos);
			if (!kind.matches(state) || !takes(state, tool, config) || state.getDestroySpeed(level, pos) < 0) return false;
			return grain == null || state.hasProperty(BlockStateProperties.AXIS) && state.getValue(BlockStateProperties.AXIS) == grain;
		}

		/** Back out through the face that was struck, toward the player. */
		boolean behind(BlockPos pos) {
			return (pos.getX() - origin.getX()) * swing.x + (pos.getY() - origin.getY()) * swing.y
				+ (pos.getZ() - origin.getZ()) * swing.z < 0;
		}

		/** A number in [0, 1) fixed by the crack, the block and what it is drawn for. */
		double chance(BlockPos pos, long salt) {
			return (mix(seed ^ mix(pos.asLong() + salt)) >>> 11) * 0x1.0p-53;
		}

		/** Where the crack runs on from a block it took, running {@code heading}, {@code depth} steps out. */
		void onward(BlockPos from, Heading heading, int depth, int split) {
			if (depth >= length) return;
			BlockPos ahead = heading.from(from);
			if (open(ahead)) {
				add(ahead, heading, depth + 1, split);
			} else if (grain == null) {
				turn(from, heading, depth, split);
			}
			if (grain == null) branch(from, heading, depth, split);
		}

		/** The block ahead is not of the kind: the crack follows the vein instead, both ways if it runs both. */
		private void turn(BlockPos from, Heading heading, int depth, int split) {
			List<Heading> ways = new ArrayList<>();
			for (Heading way : NEIGHBOURS) {
				if (way.dot(heading) >= 0 && open(way.from(from))) ways.add(way);
			}
			if (ways.isEmpty()) return;
			ways.sort(Comparator
				.comparing((Heading way) -> !open(way.from(way.from(from))))
				.thenComparing(way -> -way.dot(swing))
				.thenComparingInt(Heading::size)
				.thenComparingDouble(way -> chance(way.from(from), 1)));
			Heading best = ways.get(0);
			add(best.from(from), best, depth + 1, split);
			if (ways.contains(best.opposite())) add(best.opposite().from(from), best.opposite(), depth + 1, split);
		}

		/** Now and then the crack splits: off to one side, and on at an angle from there. */
		private void branch(BlockPos from, Heading heading, int depth, int split) {
			double odds = branching * (1 - (double) depth / length);
			if (odds <= 0 || chance(from, 2) >= odds) return;
			List<Heading> sides = new ArrayList<>();
			for (Heading side : FACES) {
				if (side.dot(heading) == 0 && open(side.from(from))) sides.add(side);
			}
			if (sides.isEmpty()) return;
			Heading side = sides.get((int) (chance(from, 3) * sides.size()));
			add(side.from(from), heading.plus(side), depth + 1, split + 1);
		}
	}

	/**
	 * The blocks of the crack, in the order they go, each handed to {@code step} as it is reached: a block
	 * the step takes is cracked onward from, one it skips is not reached past, and a stop ends the crack.
	 *
	 * <p>Nothing here loads a chunk: a position in an unloaded one is passed over.
	 */
	static List<BlockPos> walk(ServerLevel level, BlockPos origin, BlockState state, Direction swing, ItemStack tool,
			PowerstrikeConfig config, int enchantment, Function<BlockPos, Step> step) {
		double density = density(state.getDestroySpeed(level, origin), config);
		int budget = (int) Math.round(config.blocks(enchantment) * density);
		int length = (int) Math.round(config.length(enchantment) * density);
		List<BlockPos> taken = new ArrayList<>();
		if (budget <= 0 || length <= 0) return taken;

		Walk walk = new Walk(level, origin, state, swing, tool, config, length, config.branching(enchantment));
		walk.claimed.add(origin);
		if (walk.grain != null) {
			Direction up = Direction.fromAxisAndDirection(walk.grain, Direction.AxisDirection.POSITIVE);
			for (Heading way : List.of(Heading.of(up), Heading.of(up.getOpposite()))) {
				if (walk.open(way.from(origin))) walk.add(way.from(origin), way, 1, 0);
			}
		} else {
			walk.onward(origin, walk.swing, 0, 0);
		}

		while (!walk.fronts.isEmpty() && taken.size() < budget) {
			Front front = walk.fronts.poll();
			if (!walk.open(front.at())) continue;
			walk.claimed.add(front.at());
			Step result = step.apply(front.at());
			if (result == Step.STOP) break;
			if (result == Step.SKIP) continue;
			taken.add(front.at());
			walk.onward(front.at(), front.heading(), front.depth(), front.split());
		}
		return taken;
	}

	/**
	 * How much of the level's crack a blow at a block this hard carries: all of it up to the server's full
	 * hardness, and past that the square root of how many times harder it is, so the falling off is smooth
	 * and never quite reaches nothing. A block nothing can break carries none.
	 */
	static double density(float hardness, PowerstrikeConfig config) {
		if (hardness < 0) return 0;
		if (hardness <= config.fullHardness) return 1;
		return Math.sqrt(config.fullHardness / hardness);
	}

	/** SplitMix64's finaliser: spreads a long's bits so neighbouring blocks draw unrelated chances. */
	private static long mix(long z) {
		z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
		z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
		return z ^ (z >>> 31);
	}

	/** What leftover state a world leaves behind when the server stops, which should be none; cleared regardless. */
	static void reset() {
		breaking = false;
	}

	/** The blocks a crack would take, without breaking any: the preview's, and the tests'. */
	public static List<BlockPos> plan(ServerLevel level, ServerPlayer player, BlockPos origin, BlockState state, ItemStack tool, int enchantment) {
		PowerstrikeConfig config = Powerstrike.config();
		if (!takes(state, tool, config) || leftToTrees(player, state, config)) return List.of();
		// The tool as it will be once the block hit and each block planned have been paid for.
		ItemStack worn = tool.copy();
		if (worn.isDamageableItem()) worn.setDamageValue(worn.getDamageValue() + cost(worn));
		return walk(level, origin, state, swing(player, origin), tool, config, enchantment, at -> {
			if (config.spareTool && wouldBreak(worn)) return Step.STOP;
			if (!level.mayInteract(player, at)) return Step.SKIP;
			if (worn.isDamageableItem()) worn.setDamageValue(worn.getDamageValue() + cost(worn));
			return Step.TAKEN;
		});
	}
}
