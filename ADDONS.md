# Making an addon

Other mods can add their own moves, skills, transformations, hair styles and clothes. Everything here is still an alpha, so signatures may change between versions. Changes are listed in [CHANGELOG.md](CHANGELOG.md).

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

- `MoveShapes.BLAST`, `WAVE`, `BOMB`, `BURST`, `BARRAGE`, `FLASH` and `DISC` are the mod's own attacks. Use one directly if you only want other numbers.
- `MoveShapes.of(style, action)` runs your code when the move is let go. The style picks the pose, the energy in the hands and the preview.
- `MoveRelease` holds the finished numbers, with stats, levels, power release, form and charge already counted. `damage()` is for the whole attack.
- `KiAttacks` has the building blocks: `blast`, `wave`, `bomb`, `burst`, `canHit` for who may be hurt, and `hit` to hurt someone. `hit` also gives the player Training Points for the health it took from a hostile mob.
- An attack that goes on for a while, like the barrage, implements `MoveShape` itself and uses its `tick`. See `MoveShapes.BARRAGE`.
- `release.trim()` is the shape, trail and voice the player picked. `KiAttacks` already uses it. Your moves work with move codes without extra code.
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

See [TRANSFORMATIONS.md](TRANSFORMATIONS.md). Every form gets a first-time scene without any work, and you can adjust or replace it.

## Hair and clothes

Both appear in the character creator, after the mod's own. Colours, saving, other players and character codes work without extra code. Register them on both sides, or the server refuses the look.

```java
CharacterParts.registerHair(Identifier.fromNamespaceAndPath("myaddon", "afro"));
CharacterParts.registerOutfit(Identifier.fromNamespaceAndPath("myaddon", "tunic"));
```

### Files for a hair style

All under `assets/myaddon/`:

| File | What it is |
|---|---|
| `models/entity/player/afro.mesh` | The hair |
| `textures/gui/creator/hair/afro.png` | Its 48×48 picture for the creator, in grey |
| `models/entity/player/super_saiyan/afro.mesh` | Optional. Its Super Saiyan version |
| `models/entity/player/super_saiyan_2/afro.mesh` | Optional. Its Super Saiyan 2 version |
| `models/entity/player/super_saiyan_3/afro.mesh` | Optional. Its Super Saiyan 3 version |

Without its own version, a transformed player gets the form's general hair. Forms from addons work the same way: the folder is named after the form's mesh.

`tools/hair/convert_hair.py` in this repository makes the mesh and the picture from an OBJ file, for example one exported from Blender. It needs Python with NumPy and Pillow, and explains the size and direction to model in. It also warns if the hair covers the eyes or the space for a scouter lens.

```sh
python3 tools/hair/convert_hair.py afro.obj my_addon/src/main/resources/assets/myaddon afro
python3 tools/hair/convert_hair.py afro_gold.obj my_addon/src/main/resources/assets/myaddon super_saiyan/afro
```

Hair has one colour, chosen by the player. Light and shadow come from the shape.

### Files for clothes

Clothes are a picture in the layout of a Minecraft skin, laid over the body. Use 128×128, or 64×64 for normal Minecraft pixels, and leave bare skin transparent:

- `assets/myaddon/textures/entity/player/look/outfit/tunic.png` for wide arms
- `assets/myaddon/textures/entity/player/look/outfit/tunic_slim.png` for slim arms. Without it the wide picture is used, which fits slim arms less well

Pure red pixels take the player's main colour, pure green the second colour and pure blue the skin colour. A value of 200 is the plain shade, so `(150, 0, 0)` is a darker fold and `(230, 0, 0)` a highlight. Every other colour stays as you drew it. The mod's own clothes in the same folder are good examples.

## Repeatable fights

`Encounters.register(id, new Encounters.Type(goal, factory))` adds a fight. With `true` as a third value it is a scene that players can skip. `Challenges.register(new Challenges.Challenge(encounter, site, quest, reward, spar))` then lists it under Fights in the journal once the player has finished that quest. The site comes from `StorySites.register`, and the name from `challenge.<namespace>.<path>`. Register on both sides. These are newer than the rest of the API and the most likely to change.

## Text

Names and descriptions come from your language file:

```json
{
  "ability.myaddon.triple_blast": "Triple Blast",
  "ability.myaddon.triple_blast.description": "Three bolts in a fan.",
  "ability.myaddon.second_wind": "Second Wind",
  "ability.myaddon.second_wind.description": "Slowly heals you.",
  "hair.myaddon.afro": "Afro",
  "outfit.myaddon.tunic": "Tunic"
}
```

## Testing

`/dbs learn moves myaddon:triple_blast` and `/dbs learn skills myaddon:second_wind` teach them to you. Learn them in the profile with **V**.
