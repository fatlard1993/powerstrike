package justfatlard.powerstrike;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBundlePacket;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

/**
 * When a player starts mining with a Powerstrike tool, the blocks the crack will take with this one are
 * shown to them alone: a mote of gold dust on each outside face of the crack, so the way it runs reads at
 * a glance. Particles every client draws, vanilla or not, sent as one bundle.
 *
 * <p>The crack is drawn by the same walk the strike makes, from the same swing and the same hashed
 * chances, so the branches shown are the branches that break.
 *
 * <p>It is the plan as the server sees it when the swing starts; a guard (glue, a locked area) that
 * refuses a block at the break is not asked here, so the outline can promise a block that stays.
 */
final class Preview {
	private Preview() {}

	private static final DustParticleOptions MOTE = new DustParticleOptions(0xFFC83C, 0.75F);

	static void show(ServerLevel level, ServerPlayer player, BlockPos origin) {
		if (!Powerstrike.preview.get(player) || !Crack.wanted(player) || !level.hasChunkAt(origin)) return;
		ItemStack tool = player.getMainHandItem();
		int enchantment = Crack.levelOf(level, tool);
		if (enchantment <= 0) return;
		BlockState state = level.getBlockState(origin);
		List<BlockPos> plan = Crack.plan(level, player, origin, state, tool, enchantment);
		if (plan.isEmpty()) return;

		Set<BlockPos> crack = new HashSet<>(plan);
		crack.add(origin);
		List<Packet<? super ClientGamePacketListener>> motes = new ArrayList<>();
		for (BlockPos pos : crack) {
			for (Direction face : Direction.values()) {
				if (crack.contains(pos.relative(face))) continue;
				double x = pos.getX() + 0.5 + face.getStepX() * 0.52;
				double y = pos.getY() + 0.5 + face.getStepY() * 0.52;
				double z = pos.getZ() + 0.5 + face.getStepZ() * 0.52;
				motes.add(new ClientboundLevelParticlesPacket(MOTE, false, false, x, y, z, 0, 0, 0, 0, 1));
			}
		}
		player.connection.send(new ClientboundBundlePacket(motes));
	}
}
