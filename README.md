# Powerstrike

<a href="https://fatlard1993.github.io/ender-index/mod/github/fatlard1993/powerstrike"><img src="https://fatlard1993.github.io/ender-index/badge.svg" alt="Get it on ender index"></a>

One enchantment for mining tools. Every swing of a Powerstrike pickaxe, axe, shovel or hoe lands as a hard hit, and when the block finally goes the blow carries on through it: a crack splits on through the blocks of the same kind beyond the one you hit, the way rock and wood actually crack. Drive it into a rock face and it runs in along your swing; strike an ore vein and it follows the vein; take an axe to a trunk and it splits up and down the grain.

![A rock face after one swing: a stepped seam of iron ore has split out along its length, leaving a staircase-shaped gap with raw iron lying where each block stood](screenshots/cracked.jpg)

## Good to know

- **Powerstrike I to III**, on pickaxes, axes, shovels and hoes from the enchanting table, and on any of those or shears from a book.
- **Longer and branchier** with the level: up to 4, 10 or 16 more blocks, running up to 3, 5 or 7 blocks on from the one you hit.
- **The right tool only**, and **natural blocks only**: a swing at a plank wall or a brick floor breaks one block.
- **Every swing strikes through**, sneaking or not. For a single block, mine with another tool, or one the block is not meant for.
- **See it first.** When you start mining a block, gold motes trace the crack it will split.
- **Every block in the crack is broken the way breaking it on its own would be**: it costs the tool its point of durability, drops what it would drop, and costs a little hunger.

## Learn more

- [The enchantment](docs/enchantment.md): where to get it, which way a crack runs into the face, along a vein and along the grain, how far it goes at each level, how hardness shortens it, and which blocks count.
- [Hard hits, and what a crack costs](docs/swinging.md): the heavy swing and its sounds, and the durability, drops and hunger a crack costs.
- [Not wrecking things](docs/not-wrecking-things.md): striking through every swing, the preview, protection, and leaving trees to Better Trees.

## For server owners

### Settings

Ops find the server's settings on the mod's page in Pandorical's mod menu, or in `config/powerstrike-justfatlard.json`: how many blocks, how long a crack and how much it branches at level I and per level after, the hardness that still cracks in full, whether only natural blocks count, the families from other mods, leaving logs to Better Trees, the hunger, and sparing the tool.

The blocks that count as one kind and as natural are block tags, so a datapack can change them: another mod's ores pair up through their `c:ores` tags, a family is a block tag under `powerstrike-justfatlard:family/`, and the natural blocks are the `powerstrike-justfatlard:natural` block tag.

### Pandorical

Powerstrike runs on the server, and needs [Fabric API](https://modrinth.com/mod/fabric-api) and [Pandorical](https://github.com/fatlard1993/pandorical) there; it targets the versions in this mod's `gradle.properties`. Players need Pandorical on their own game as well: a server running it turns away a Java game without it. The settings are in its mod menu, and under `/pandorical settings`. The outline is particles every client draws.

### Mods that do the same job

VeinMiner breaks a whole vein, and FallingTree a whole tree, from one block too. Each is listed as a conflict in this mod's manifest, so the loader says so at startup.

### Development

`./gradlew build` compiles. `xvfb-run -a -s "-screen 0 2048x1152x24" ./gradlew runClientGameTest -Ptest.level=full` launches a client off-screen and strikes placed blocks with enchanted tools, the player placed so the swing goes the way each case needs: a seam of iron ore in stone struck along it cracks exactly the level's length on along the swing (four fifths of it, iron ore being hard), its deepslate kind with it, nothing behind the face, the stone and coal beside it left, a point of durability per block, each block's raw iron where it stood, and the preview planning the very blocks that break; struck across, it follows the seam both ways and leaves the ore beside it; solid stone with branching at its most splits, but inside its count, its length and the face, and solid obsidian struck the same way cracks a fifth as far and far fewer blocks; a Powerstrike tool takes the whack swing and gives it up with the enchantment; a pickaxe in dirt breaks one; a worn pickaxe stops a point short. With Better Trees in the test run, an enchanted axe leaves a log to it while it fells, splits a trunk up and down its grain and not into the trunk beside it once felling is turned off, and splits a fallen trunk along the way it lies.

The icon is drawn by `generate_icon.py` from the game's own textures.

### License

MIT, see [LICENSE](LICENSE).
