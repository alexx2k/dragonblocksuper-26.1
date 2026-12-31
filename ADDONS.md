# Making an addon

Other mods can add their own moves, skills and transformations. Everything here is still an alpha, so signatures may change between versions. Changes are listed in [CHANGELOG.md](CHANGELOG.md).

## Setup

Put the Dragon Block Super jar in your project's `libs` folder and depend on it:

```groovy
dependencies {
    implementation files("libs/dragonblocksuper-0.2.0-alpha.1.jar")
}
```

In your `neoforge.mods.toml`, load after it on both sides:

```toml
[[dependencies.myaddon]]
modId = "dragonblocksuper"
type = "required"
versionRange = "[0.2.0-alpha.1,)"
ordering = "AFTER"
side = "BOTH"
```

Register everything in your mod's constructor, on both client and server, and always under your own namespace. IDs end up in players' saves, so keep them once released. If your addon is removed, its entries are ignored and come back when it does.

## A move

A `Move` is a kind of attack. Players learn it, then make their own versions of it with their own name, colours and levels. The Moves tab, the editor with its preview, slots, Ki costs, charging, cooldowns, poses and saving all work without any extra code.

```java
public static final Move TRIPLE_BLAST = Moves.register(new Move(
        Identifier.fromNamespaceAndPath("myaddon", "triple_blast"),
        MoveShapes.of(MoveStyle.BLAST, release -> {
            for (int turn = -8; turn <= 8; turn += 8) {
                KiAttacks.blast(release, turn, 0);
            }
        }),
        14,      // Ki for a new fighter
        3.0F,    // damage. A Basic Ki Blast is 4
        30,      // cooldown in ticks
        10,      // ticks to charge, or 0 to fire at once
        0.2F,    // radius in blocks
        48,      // reach in blocks
        60,      // Training Points to learn it
        5));     // level that teaches it, or 0 to teach it yourself
```

- `MoveShapes.BLAST`, `WAVE`, `BOMB` and `BURST` are the mod's own attacks. Use one directly if you only want other numbers.
- `MoveShapes.of(style, action)` runs your code when the move is let go. The style picks the pose, the energy in the hands and the preview.
- `MoveRelease` holds the finished numbers, with stats, levels, power release, form and charge already counted. `damage()` is for the whole attack.
- `KiAttacks` has the building blocks: `blast`, `wave`, `bomb`, `burst`, `canHit` for who may be hurt, and `hit` to hurt someone.
- `MoveReleaseEvent` on the NeoForge event bus runs before any move goes off. Cancel it and nothing is spent.

The action only runs on the server thread. The Ki has already been paid.

## A skill

A skill is anything that is not an attack. It appears on the Skills tab once taught.

```java
public static final Ability SECOND_WIND = Abilities.register(
        new Ability(Identifier.fromNamespaceAndPath("myaddon", "second_wind"),
                Ability.Kind.SKILL, 80, 10),    // Training Points, level that teaches it
        player -> {                             // every server tick for living players who learned it
            if (player.tickCount % 100 == 0) {
                player.heal(1);
            }
        });
```

Leave out the action if your skill works some other way, and check `Abilities.has(player, SECOND_WIND)` where it matters. That works on both sides for the local player.

`Abilities.teach(player, ability)` teaches a move or skill early, for example as a quest reward. For a move, get its ability with `Abilities.find(move.id())`.

## A transformation

See [TRANSFORMATIONS.md](TRANSFORMATIONS.md).

## Text

Names and descriptions come from your language file:

```json
{
  "ability.myaddon.triple_blast": "Triple Blast",
  "ability.myaddon.triple_blast.description": "Three bolts in a fan.",
  "ability.myaddon.second_wind": "Second Wind",
  "ability.myaddon.second_wind.description": "Slowly heals you."
}
```

## Testing

`/dbs learn moves myaddon:triple_blast` and `/dbs learn skills myaddon:second_wind` teach them to you. Learn them in the profile with **V**.
