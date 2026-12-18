# Powerstrike

<a href="https://fatlard1993.github.io/ender-index/mod/github/fatlard1993/powerstrike"><img src="https://fatlard1993.github.io/ender-index/badge.svg" alt="Get it on ender index"></a>

One enchantment for mining tools. Every swing of a Powerstrike pickaxe, axe, shovel or hoe lands as a hard hit, and when the block finally goes the blow carries on through it: a crack splits on through the blocks of the same kind beyond the one you hit, the way rock and wood actually crack. Drive it into a rock face and it runs in along your swing; strike an ore vein and it follows the vein; take an axe to a trunk and it splits up and down the grain.

![A rock face after one swing: a stepped seam of iron ore has split out along its length, leaving a staircase-shaped gap with raw iron lying where each block stood](screenshots/cracked.jpg)

## The enchantment

- **Powerstrike I to III**, on pickaxes, axes, shovels and hoes from the enchanting table, and on any of those or shears from a book. Librarians sell the books, and they turn up in loot, like any table enchantment.
- **Into the face.** The crack runs the way your swing went: in through the face you struck, so a swing at a wall drives into the wall and a swing looking steeply down at the floor drives down. Looking down at a slant over a block's top, as at the lower block of a tunnel once the upper is mined, it drives on the way you face instead of digging a hole. It goes straight on while it can, and never comes back out of the face you struck.
- **Along the vein.** Where the block ahead is not of the kind, the crack turns to follow the vein, wherever more of it lies beyond, and if the vein runs both ways from there it splits both ways along it, the way a crack meeting a seam does. Struck across a seam of ore, it runs along the seam.
- **Along the grain.** An axe splits a log along its grain: up and down a standing trunk, along a fallen one, only into logs lying the same way and never sideways into the trunk beside it.
- **Longer and branchier** with the level: up to 4, 10 or 16 more blocks, running up to 3, 5 or 7 blocks on from the one you hit. In rock it now and then splits off to the side and on at an angle, most often near the block you hit and less the farther it runs, and more often at each level. Wood does not branch.
- **Harder blocks crack less.** Dirt, stone and logs, anything up to a hardness of 2, crack the full count and length. A harder block cracks both times the square root of 2 over its hardness: ores and deepslate (3) about four fifths, deepslate ores (4.5) two thirds, ancient debris (30) a quarter, obsidian (50) a fifth, so a level III blow into obsidian takes the block hit and 3 more at most, 1 deep. A block nothing can break, bedrock or reinforced deepslate, is never part of a crack.
- **The same kind** is the same block, or one of its family: an ore's stone and deepslate kinds are one vein, a log goes with its wood and its stripped kinds, dirt and grass are one patch, and badlands terracotta is one band whatever its colour. Another mod's ores pair up the same way.
- **The right tool only.** A crack only starts from a block your tool is meant for, and only takes blocks it would drop: a pickaxe in dirt breaks the one block, and a stone pickaxe does not take diamond ore.
- **Natural blocks only**, unless an op says otherwise: ores, logs, leaves, stone, dirt, sand, gravel, netherrack and the like. A swing at a plank wall or a brick floor breaks one block. Chests, signs and anything else holding something are never taken, nor beds, doors, spawners or suspicious sand.

## Hard hits

Mining takes as long as it always has; only the blow is heavier. The heavy swing is all in the drawing and the sound: it never changes how fast a block breaks, how hard the tool hits or how soon it can hit again. Every swing at a block lands as a hard hit, about two a second while you hold it: the block's own hit sound, louder and lower, with a strong attack on top. When the crack goes, it splits with the block's break sound, loud and low, and the bang of a door being bashed. Everyone nearby hears them. A Powerstrike tool swings the game's heavy whack instead of a tap, and a player with Pandorical sees it drawn back over the shoulder and snapped through the blow, on themselves and on anyone else swinging one; the enchantment's whack comes off the tool again with the enchantment, and a tool that already swings some way of its own keeps it.

## What it costs

Every block in the crack is broken the way breaking it on its own would be, so:

- it costs the tool its point of durability, which Unbreaking can spare as usual, and the crack stops a point before the tool would break;
- it drops what it would drop, with your Fortune or Silk Touch, and its experience, where that block stood;
- it costs a little hunger: the game's own for a broken block, and 0.05 exhaustion more (16 blocks is under a quarter of a food point).

## Not wrecking things

- **Every swing strikes through**, sneaking or not. For a single block, mine with another tool, or one the block is not meant for.
- **See it first.** When you start mining a block, gold motes trace the crack it will split. The crack shown is the crack that breaks, branches and all. Turn it off in the mod menu, or with `/pandorical settings powerstrike-justfatlard preview false`.
- **Protection holds.** Each block is broken through the game's own break, so anything that stops you breaking a block stops the crack taking it: spawn protection, adventure mode, a block glued with [Kragle](https://github.com/fatlard1993/kragle), being held at the spawn by [Spawn Lock](https://github.com/fatlard1993/spawn-lock). The crack does not run past a block it was refused.
- **Better Trees fells trees.** With [Better Trees](https://github.com/fatlard1993/better-trees) installed, a log it is about to fell is left to it, so a tree is never felled twice over. A fallen trunk or a branch, a log lying on its side, is never Better Trees' to fell, so the crack splits it along the way it lies. With its felling turned off, for the server or just for you, the crack splits logs like anything else. An op can turn the handing over off too.

![A seam of iron ore in a rock face, being mined, with a gold mote over each block the crack will take when it gives](screenshots/crack.jpg)

## For server owners

### Settings

Ops find the server's settings on the mod's page in Pandorical's mod menu, or in `config/powerstrike-justfatlard.json`: how many blocks, how long a crack and how much it branches at level I and per level after, the hardness that still cracks in full, whether only natural blocks count, the families from other mods, leaving logs to Better Trees, the hunger, and sparing the tool.

The blocks that count as one kind and as natural are block tags, so a datapack can change them: another mod's ores pair up through their `c:ores` tags, a family is a block tag under `powerstrike-justfatlard:family/`, and the natural blocks are the `powerstrike-justfatlard:natural` block tag.

### Pandorical

Powerstrike runs on the server, and needs [Fabric API](https://modrinth.com/mod/fabric-api) and [Pandorical](https://github.com/fatlard1993/pandorical) there; it targets the versions in this mod's `gradle.properties`. Players need nothing installed. A player with Pandorical gets the settings in the mod menu; everyone else reaches the same settings with `/pandorical settings`. The outline is particles every client draws.

### Mods that do the same job

VeinMiner breaks a whole vein, and FallingTree a whole tree, from one block too. Each is listed as a conflict in this mod's manifest, so the loader says so at startup.

### Development

`./gradlew build` compiles. `xvfb-run -a -s "-screen 0 2048x1152x24" ./gradlew runClientGameTest -Ptest.level=full` launches a client off-screen and strikes placed blocks with enchanted tools, the player placed so the swing goes the way each case needs: a seam of iron ore in stone struck along it cracks exactly the level's length on along the swing (four fifths of it, iron ore being hard), its deepslate kind with it, nothing behind the face, the stone and coal beside it left, a point of durability per block, each block's raw iron where it stood, and the preview planning the very blocks that break; struck across, it follows the seam both ways and leaves the ore beside it; solid stone with branching at its most splits, but inside its count, its length and the face, and solid obsidian struck the same way cracks a fifth as far and far fewer blocks; a Powerstrike tool takes the whack swing and gives it up with the enchantment; a pickaxe in dirt breaks one; a worn pickaxe stops a point short. With Better Trees in the test run, an enchanted axe leaves a log to it while it fells, splits a trunk up and down its grain and not into the trunk beside it once felling is turned off, and splits a fallen trunk along the way it lies.

The icon is drawn by `generate_icon.py` from the game's own textures.

### License

MIT, see [LICENSE](LICENSE).
