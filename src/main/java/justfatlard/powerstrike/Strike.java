package justfatlard.powerstrike;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwingAnimationType;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.block.sounds.BlockSoundSet;
import net.minecraft.world.level.block.state.BlockState;

/**
 * What a Powerstrike swing sounds and looks like: every swing at a block lands as a hard hit, and the
 * crack going is a heavy split. Mining takes as long as it ever did; only the blow is heavier.
 *
 * <p>All of it is the server's, so every client hears it, vanilla or not, and so does anyone nearby:
 * <ul>
 * <li><b>A hard hit</b>, once a swing ({@link #SWING_TICKS} ticks) while a player mines with the tool and
 * once as they start: the block's own hit sound, louder and lower than the game plays it, a strong attack
 * on top, and a light grunt, a pillager's mutter pitched up and kept quiet, from the player.</li>
 * <li><b>The split</b>, when the crack goes: the block's break sound, loud and low, with the bang of a
 * zombie bashing a wooden door under it.</li>
 * <li><b>The swing</b>: a Powerstrike tool carries the {@code minecraft:attack_animation} component as a
 * whack of {@link #SWING_TICKS} ticks, the game's own heavier, slower swing, so a vanilla client draws a
 * blow rather than a tap.</li>
 * </ul>
 */
final class Strike {
	private Strike() {}

	/** How long one swing lasts: the whack's duration, and how often a held swing lands a hard hit. */
	static final int SWING_TICKS = 10;

	/** The swing a Powerstrike tool is given, and the value taken off it again when the enchantment goes. */
	static final SwingAnimation WHACK = new SwingAnimation(SwingAnimationType.WHACK, SWING_TICKS);

	/**
	 * Gives a Powerstrike tool the whack, unless it already swings some way of its own, and takes the whack
	 * back off a tool that has lost the enchantment, if it is still exactly the one given.
	 */
	static void markSwing(ServerLevel level, ItemStack tool) {
		if (tool.isEmpty()) return;
		boolean ours = tool.hasNonDefault(DataComponents.ATTACK_ANIMATION) && WHACK.equals(tool.get(DataComponents.ATTACK_ANIMATION));
		if (Crack.levelOf(level, tool) > 0) {
			if (!tool.hasNonDefault(DataComponents.ATTACK_ANIMATION)) tool.set(DataComponents.ATTACK_ANIMATION, WHACK);
		} else if (ours) {
			// Back to the item's own swing. Every tool has one by default, so remove() would only mark it
			// removed; setting the default drops the change instead.
			tool.set(DataComponents.ATTACK_ANIMATION, tool.getPrototype().get(DataComponents.ATTACK_ANIMATION));
		}
	}

	/** A swing landing on the block at {@code pos}, if the player is mining it with a Powerstrike tool. */
	static void hardHit(ServerLevel level, ServerPlayer player, BlockPos pos) {
		if (!Crack.wanted(player) || Crack.levelOf(level, player.getMainHandItem()) <= 0 || !level.hasChunkAt(pos)) return;
		BlockState state = level.getBlockState(pos);
		if (state.isAir()) return;
		BlockSoundSet sounds = state.getSounds(level);
		sounds.hitSound().ifPresent(hit -> level.playSound(null, pos, hit.value(), SoundSource.BLOCKS, 1.0F, sounds.pitch() * 0.6F));
		level.playSound(null, pos, SoundEvents.PLAYER_ATTACK_STRONG, SoundSource.PLAYERS, 0.7F, 0.65F);
		level.playSound(null, player.blockPosition().above(), SoundEvents.PILLAGER_AMBIENT, SoundSource.PLAYERS, 0.2F, 1.4F);
	}

	/** The crack going, at the block hit. */
	static void split(ServerLevel level, BlockPos origin, BlockState state) {
		BlockSoundSet sounds = state.getSounds(level);
		sounds.breakSound().ifPresent(sound -> level.playSound(null, origin, sound.value(), SoundSource.BLOCKS, 1.5F, sounds.pitch() * 0.5F));
		level.playSound(null, origin, SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, SoundSource.BLOCKS, 0.5F, 0.6F);
	}
}
