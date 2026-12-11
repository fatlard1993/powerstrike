package justfatlard.powerstrike;

import justfatlard.better_trees.api.TreeFelling;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The one class naming Better Trees' types, loaded only once Better Trees is known to be installed, so
 * this mod runs without it.
 */
final class TreesBridge {
	private TreesBridge() {}

	static boolean fells(ServerPlayer player, BlockState state) {
		return TreeFelling.fells(player, state);
	}
}
