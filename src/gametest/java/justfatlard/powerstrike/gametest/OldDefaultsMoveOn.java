package justfatlard.powerstrike.gametest;

import justfatlard.pandorical.api.config.ConfigFile;
import justfatlard.powerstrike.PowerstrikeConfig;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * A server's settings file written by an older Powerstrike, holding every first default as it saved
 * them all then, comes up with today's defaults; a setting an op changed stays as they set it.
 */
public final class OldDefaultsMoveOn implements FabricClientGameTest {
	/** The file a server kept from the first version, as one still had it. */
	private static final String OLD = """
		{
		  "blocksAtFirstLevel": 8,
		  "blocksPerLevel": 12,
		  "lengthAtFirstLevel": 5,
		  "lengthPerLevel": 3,
		  "branchingAtFirstLevel": 0.2,
		  "branchingPerLevel": 0.2,
		  "fullHardness": 2.0,
		  "naturalOnly": true,
		  "skipBlockEntities": true,
		  "conventionOreFamilies": true,
		  "deferLogsToBetterTrees": true,
		  "exhaustionPerBlock": 0.05,
		  "spareTool": true
		}
		""";

	@Override
	public void runTest(ClientGameTestContext context) {
		List<String> wrong = new ArrayList<>();
		PowerstrikeConfig now = new PowerstrikeConfig();
		PowerstrikeConfig kept = open(OLD);
		if (kept.blocksAtFirstLevel != now.blocksAtFirstLevel) wrong.add("blocks at level I stayed " + kept.blocksAtFirstLevel);
		if (kept.blocksPerLevel != now.blocksPerLevel) wrong.add("blocks per level stayed " + kept.blocksPerLevel);
		if (kept.lengthAtFirstLevel != now.lengthAtFirstLevel) wrong.add("length at level I stayed " + kept.lengthAtFirstLevel);
		if (kept.lengthPerLevel != now.lengthPerLevel) wrong.add("length per level stayed " + kept.lengthPerLevel);
		if (kept.branchingAtFirstLevel != now.branchingAtFirstLevel) wrong.add("branching at level I stayed " + kept.branchingAtFirstLevel);
		if (kept.branchingPerLevel != now.branchingPerLevel) wrong.add("branching per level stayed " + kept.branchingPerLevel);

		PowerstrikeConfig chosen = open(OLD.replace("\"blocksAtFirstLevel\": 8", "\"blocksAtFirstLevel\": 9"));
		if (chosen.blocksAtFirstLevel != 9) wrong.add("an op's 9 blocks at level I came up as " + chosen.blocksAtFirstLevel);
		if (!wrong.isEmpty()) throw new AssertionError("a first version's settings file, never changed: " + String.join("; ", wrong));
		System.out.println("[powerstrike-test] old defaults move on passed");
	}

	private static PowerstrikeConfig open(String json) {
		try {
			Path dir = Files.createTempDirectory("powerstrike-config");
			Path file = dir.resolve("powerstrike-justfatlard.json");
			Files.writeString(file, json);
			return ConfigFile.open(file, PowerstrikeConfig.class).get();
		} catch (IOException e) {
			throw new AssertionError(e);
		}
	}
}
