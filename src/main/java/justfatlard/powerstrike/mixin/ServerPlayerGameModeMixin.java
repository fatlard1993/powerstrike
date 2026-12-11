package justfatlard.powerstrike.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import justfatlard.powerstrike.Crack;
import justfatlard.powerstrike.Powerstrike;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The crack runs once a player's break has finished: after the tool has paid for the block and the
 * block has dropped. Fabric's {@code PlayerBlockBreakEvents.AFTER} fires earlier than that, between the
 * block leaving the world and the tool being charged for it, so a crack started there spent the tool
 * before the block hit had been paid for: a nearly worn tool broke on the block hit, and with the tool
 * gone that block dropped nothing.
 *
 * <p>And while a player holds a swing on a block, each swing's worth of ticks lands a hard hit, counted
 * from when they started on it, so the sound keeps the swing's rhythm rather than the tick's.
 */
@Mixin(ServerPlayerGameMode.class)
public abstract class ServerPlayerGameModeMixin {
	@Shadow protected ServerLevel level;
	@Shadow @Final protected ServerPlayer player;
	@Shadow private boolean isDestroyingBlock;
	@Shadow private int destroyProgressStart;
	@Shadow private BlockPos destroyPos;
	@Shadow private int gameTicks;

	@Inject(method = "tick", at = @At("TAIL"))
	private void powerstrike$hardHit(CallbackInfo ci) {
		if (isDestroyingBlock) Powerstrike.swingTick(level, player, destroyPos, gameTicks - destroyProgressStart);
	}

	@WrapMethod(method = "destroyBlock")
	private boolean powerstrike$crackAfterBreak(BlockPos pos, Operation<Boolean> original) {
		BlockState before = level.getBlockState(pos);
		boolean broken = original.call(pos);
		if (broken) Crack.afterBreak(level, player, pos, before);
		return broken;
	}
}
