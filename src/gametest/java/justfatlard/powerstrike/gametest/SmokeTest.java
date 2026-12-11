package justfatlard.powerstrike.gametest;

import justfatlard.pandorical.gametest.Smoke;
import justfatlard.powerstrike.Powerstrike;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

/** This mod loads, and a world comes up with its enchantment and tags in it. */
public final class SmokeTest implements FabricClientGameTest {

	@Override
	public void runTest(ClientGameTestContext context) {
		Smoke.run(context, Powerstrike.MOD_ID, session -> session.onServer(server -> {
			if (server.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT)
					.get(Powerstrike.ENCHANTMENT).isEmpty()) {
				throw new AssertionError("the world has no " + Powerstrike.ENCHANTMENT.identifier() + " enchantment");
			}
		}));
	}
}
