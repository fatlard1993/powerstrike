package justfatlard.powerstrike.gametest;

import java.util.HashSet;
import java.util.Objects;
import java.util.Set;

import justfatlard.pandorical.api.SwingStyle;
import justfatlard.pandorical.gametest.Smoke;
import justfatlard.powerstrike.Powerstrike;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * A player with Pandorical sees a Powerstrike tool swing heavy, and a plain one swing as it always has; and
 * the heavy swing is drawing only: a Powerstrike pickaxe that has taken its swing breaks stone at the same
 * rate, hits as hard and recovers as fast as a plain one.
 */
public final class HeavySwing implements FabricClientGameTest {

	@Override
	public void runTest(ClientGameTestContext context) {
		Smoke.run(context, Powerstrike.MOD_ID, session -> {
			session.onServer(server -> {
				ItemStack pickaxe = new ItemStack(Items.DIAMOND_PICKAXE);
				pickaxe.enchant(server.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Powerstrike.ENCHANTMENT), 1);
				session.player().setItemInHand(InteractionHand.MAIN_HAND, pickaxe);
				session.player().setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.DIAMOND_PICKAXE));
				sameAsPlain(session.player(), pickaxe);
			});
			session.waitTicks(5);
			SwingStyle enchanted = context.computeOnClient(client -> styleFor(client.player.getMainHandItem()));
			SwingStyle plain = context.computeOnClient(client -> styleFor(client.player.getOffhandItem()));
			if (!SwingStyle.HEAVY.equals(enchanted)) {
				throw new AssertionError("a Powerstrike pickaxe swings " + enchanted + " on the client, not heavy");
			}
			if (plain != null) {
				throw new AssertionError("a plain pickaxe swings " + plain + " on the client");
			}
		});
	}

	/**
	 * The pickaxe swung at stone takes the heavy swing and nothing else: every other part of it (its tool
	 * speeds, its attack damage and speed, its enchantments) is as it was, and it breaks stone at a plain
	 * pickaxe's rate. Player attributes only catch up with the held item on the next tick, so the item itself
	 * is compared, which is all the game reads them from.
	 */
	private static void sameAsPlain(ServerPlayer player, ItemStack pickaxe) {
		ServerLevel level = player.level();
		BlockPos stone = player.blockPosition().above(2).east(2);
		level.setBlockAndUpdate(stone, Blocks.STONE.defaultBlockState());
		ItemStack before = pickaxe.copy();
		player.gameMode.handleBlockBreakAction(stone, ServerboundPlayerActionPacket.Action.START_DESTROY_BLOCK,
			Direction.WEST, level.getMaxY(), 0);
		player.gameMode.handleBlockBreakAction(stone, ServerboundPlayerActionPacket.Action.ABORT_DESTROY_BLOCK,
			Direction.WEST, level.getMaxY(), 0);
		if (!pickaxe.hasNonDefault(DataComponents.ATTACK_ANIMATION)) {
			throw new AssertionError("the Powerstrike pickaxe swung at stone never took its heavy swing");
		}
		Set<DataComponentType<?>> types = new HashSet<>(before.getComponents().keySet());
		types.addAll(pickaxe.getComponents().keySet());
		for (DataComponentType<?> type : types) {
			if (type != DataComponents.ATTACK_ANIMATION && !Objects.equals(before.get(type), pickaxe.get(type))) {
				throw new AssertionError("the heavy swing changed the pickaxe's " + type + ": " + before.get(type) + " became " + pickaxe.get(type));
			}
		}
		float heavy = pickaxe.getDestroySpeed(Blocks.STONE.defaultBlockState());
		float plain = new ItemStack(Items.DIAMOND_PICKAXE).getDestroySpeed(Blocks.STONE.defaultBlockState());
		level.removeBlock(stone, false);
		if (heavy != plain) {
			throw new AssertionError("the swung Powerstrike pickaxe mines stone at " + heavy + ", a plain one at " + plain);
		}
	}

	/** Pandorical's client table, reached by name: its client classes are not on this mod's compile path. */
	private static SwingStyle styleFor(ItemStack stack) {
		try {
			return (SwingStyle) Class.forName("justfatlard.pandorical.client.animation.ClientSwingStyles")
				.getMethod("styleFor", ItemStack.class).invoke(null, stack);
		} catch (ReflectiveOperationException e) {
			throw new AssertionError("Pandorical's client swing styles can't be read", e);
		}
	}
}
