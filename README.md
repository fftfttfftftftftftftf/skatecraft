# Skatecraft

An arcade skateboarding mod for **Minecraft 1.21.11** (Fabric). Ride a board, chain tricks into combos, ram mobs, and take on the hardest boss in the game.

**Requires:** Fabric Loader 0.18.4+, [Fabric API](https://modrinth.com/mod/fabric-api), Java 21.

## Riding

Craft a **Skateboard** (3 wooden slabs on top, 2 iron nuggets below in the corners). Right-click the top of a block to place it, right-click the board to ride, Shift to get off.

| Key | Action |
|---|---|
| W / S | Push / brake |
| A / D | Turn (ground), spin (air), balance (rails) |
| Space | Hold to crouch, release to ollie |
| R | Flip trick (W/A/S/D picks which; tap twice for a double) |
| G | Hold for a grab (direction picks which; R+G is Christ Air) |
| V | Manual |

Land on fences, walls, iron bars and rails to grind. Combos bank when you land. Landing sideways is "sketchy" (half points); hitting a wall fast, a barely-started flip, or losing rail balance is a **bail**, which ragdolls you, shows WASTED, and respawns you at the nearest bed. Your items go into an unbreakable **Wasted Stash** where you fell.

The **Skate Ramp** is a 2-block bed-style slope. Stairs launch you into the air.

## Ramming

Skate into mobs at speed to damage and ragdoll them. They stay paralyzed. Bosses only paralyze for the **Boss-Killer Skateboard** (Skateboard + 2 Compressed Eyes of Ender, which are 9 Eyes of Ender each).

## The Skate King

Skate parks generate next to villages. On the iron mountain sits the **Skate Altar** (indestructible). Craft a **Hyperheart** (3 Skateboard Skelly Heads, 4 iron ingots, 1 Compressed Eye of Ender) and use it on the altar to start the trial:

1. **Temple:** it fires skateboard patterns (`~~~`, `---`, `$`) while 15 Hyperhearts appear one at a time.
2. **The King:** a 5x5x5 obsidian cube holds the final Hyperheart. Break it to drop the Skate King's shield, then kill him.

Hyperhearts only take damage from a **God-Killer Skateboard** (16 rams) or a netherite sword with **Heart-Killer** (I: 5 hits, II: 1 hit). The God-Killer is crafted from a Boss-Killer plus the **Skate King's Crown**.

## Building

```
./gradlew build
```

The jar lands in `build/libs/`. Needs Java 21; if it isn't your default, set `org.gradle.java.home` in `~/.gradle/gradle.properties`. To have every build also copy the jar into your mods folder, set `skatecraft.modsDir` there too.

`./gradlew runClientGameTest` runs an automated in-game test of the whole trial (creates a world, takes screenshots).

## License

MIT, see [LICENSE](LICENSE).
