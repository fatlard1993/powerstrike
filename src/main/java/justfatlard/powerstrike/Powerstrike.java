package justfatlard.powerstrike;

import justfatlard.pandorical.api.PandoricalApi;
import justfatlard.pandorical.api.SettingsApi;
import justfatlard.pandorical.api.SwingStyle;
import justfatlard.pandorical.api.config.ConfigFile;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.enchantment.Enchantment;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The Powerstrike enchantment: breaking a block with it splits a crack on through the blocks of the same
 * kind beyond it, into the face along the swing or along a log's grain, each block broken through the
 * game's own break so every guard, drop, durability point and bit of experience is what breaking them one
 * at a time would give. See {@link Crack}.
 */
public final class Powerstrike implements ModInitializer {
	public static final String MOD_ID = "powerstrike-justfatlard";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	public static final ResourceKey<Enchantment> ENCHANTMENT =
		ResourceKey.create(Registries.ENCHANTMENT, Identifier.fromNamespaceAndPath(MOD_ID, "powerstrike"));

	private static ConfigFile<PowerstrikeConfig> config;
	static SettingsApi.Setting<Boolean> preview;

	public static PowerstrikeConfig config() {
		return config.get();
	}

	@Override
	public void onInitialize() {
		config = PandoricalApi.config(MOD_ID, "Powerstrike", PowerstrikeConfig.class);

		preview = PandoricalApi.settings().group(MOD_ID, "Powerstrike")
			.toggle("preview", "Show what will break", true)
			.describe("A dotted outline of the crack when you start mining a block");

		PandoricalApi.swings().style(ENCHANTMENT, SwingStyle.HEAVY);

		// The crack itself is started from ServerPlayerGameModeMixin, once a break has been paid for, and
		// the hard hits of a held swing from its tick.
		AttackBlockCallback.EVENT.register((player, level, hand, pos, direction) -> {
			if (hand == InteractionHand.MAIN_HAND && level instanceof ServerLevel serverLevel
					&& player instanceof ServerPlayer serverPlayer) {
				Strike.markSwing(serverLevel, serverPlayer.getMainHandItem());
				Strike.hardHit(serverLevel, serverPlayer, pos);
				Preview.show(serverLevel, serverPlayer, pos);
			}
			return InteractionResult.PASS;
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> Crack.reset());
	}

	/** From the game mode's tick while a player mines: a hard hit each swing, after the first at the start. */
	public static void swingTick(ServerLevel level, ServerPlayer player, BlockPos pos, int ticksMining) {
		if (ticksMining > 0 && ticksMining % Strike.SWING_TICKS == 0) Strike.hardHit(level, player, pos);
	}
}
