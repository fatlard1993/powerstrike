package justfatlard.powerstrike;

import justfatlard.pandorical.api.config.Entry;
import justfatlard.pandorical.api.config.Range;
import justfatlard.pandorical.api.config.Section;

/**
 * The server's settings, kept in {@code config/powerstrike-justfatlard.json} and shown to ops on the
 * mod's page by Pandorical. Whether a player sees the preview is a per-player setting instead, declared
 * in {@link Powerstrike}.
 *
 * <p>The defaults give a crack of up to 4, 10 and 16 more blocks at levels I to III, running up to 3, 5
 * and 7 blocks on from the block that was hit, splitting at the block hit one time in ten, two in ten or
 * three in ten, and less often the farther it runs; all of that for a block up to the hardness of a log,
 * and less for a harder one. The first defaults were twice that; a server that kept them, never having
 * changed them, moves to these.
 */
public final class PowerstrikeConfig {

	@Section("Size")
	@Entry(label = "Blocks at level I", was = "8", description = "How many more blocks a strike breaks besides the one you hit, at level I")
	@Range(min = 0, max = 256)
	public int blocksAtFirstLevel = 4;

	@Entry(label = "More blocks per level", was = "12", description = "Added to that for each level past I")
	@Range(min = 0, max = 256)
	public int blocksPerLevel = 6;

	@Entry(label = "Crack length at level I", was = "5", description = "How far the crack runs on from the block you hit, counted in blocks along it")
	@Range(min = 1, max = 32)
	public int lengthAtFirstLevel = 3;

	@Entry(label = "Length added per level", was = "3", description = "Added to the length for each level past I")
	@Range(min = 0, max = 16)
	public int lengthPerLevel = 2;

	@Entry(label = "Branching at level I", was = "0.2", description = "The chance the crack splits at the block you hit, fading to none at its full length")
	@Range(min = 0, max = 1, step = 0.05)
	public double branchingAtFirstLevel = 0.1;

	@Entry(label = "Branching added per level", was = "0.2", description = "Added to that chance for each level past I")
	@Range(min = 0, max = 1, step = 0.05)
	public double branchingPerLevel = 0.1;

	@Entry(label = "Full hardness", description = "A block up to this hard (stone is 1.5, logs 2) cracks the whole count and length; a harder one by the square root of how many times harder, so obsidian (50) cracks a fifth")
	@Range(min = 0.5, max = 50, step = 0.5)
	public double fullHardness = 2.0;

	@Section("What counts")
	@Entry(label = "Natural blocks only", description = "Only ores, logs, stone, dirt and the like (the powerstrike-justfatlard:natural block tag), so a swing at a wall never takes the wall")
	public boolean naturalOnly = true;

	@Entry(label = "Leave blocks that hold things", description = "Never take a block with contents or a block entity, a chest or a sign")
	public boolean skipBlockEntities = true;

	@Entry(label = "Ore families from other mods", description = "Count the stone and deepslate kinds of another mod's ore together, through the c:ores tags")
	public boolean conventionOreFamilies = true;

	@Entry(label = "Leave logs to Better Trees", description = "With Better Trees installed, a log it is going to fell is left to it; with its felling off, or sneaking past it, the crack splits logs")
	public boolean deferLogsToBetterTrees = true;

	@Section("Cost")
	@Entry(label = "Hunger per extra block", description = "Exhaustion added for each block past the first, on top of the game's own; 4 is one food point")
	@Range(min = 0, max = 1, step = 0.005)
	public double exhaustionPerBlock = 0.05;

	@Entry(label = "Spare the tool", description = "Stop before the last point of durability, so a strike never breaks the tool")
	public boolean spareTool = true;

	int blocks(int level) {
		return Math.max(0, blocksAtFirstLevel + blocksPerLevel * (level - 1));
	}

	int length(int level) {
		return Math.max(1, lengthAtFirstLevel + lengthPerLevel * (level - 1));
	}

	double branching(int level) {
		return Math.clamp(branchingAtFirstLevel + branchingPerLevel * (level - 1), 0.0, 1.0);
	}
}
