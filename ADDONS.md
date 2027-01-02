# Making an addon

An addon is a mod or a data pack that adds to Dragon Block Super or changes it. This guide covers all of it, from changing one number to a quest line with its own characters and fights.

Dragon Block Super is an alpha. Names and numbers in this guide can change between versions, and the [changelog](CHANGELOG.md) has a part for addon developers.

**Contents**

1. [What you can do](#what-you-can-do)
2. [The quickest start](#the-quickest-start)
3. [Setting up a project](#setting-up-a-project)
4. [Changing moves and skills with files](#changing-moves-and-skills-with-files)
5. [Changing quests with files](#changing-quests-with-files)
6. [Writing a quest](#writing-a-quest)
7. [A move](#a-move)
8. [A skill](#a-skill)
9. [A transformation](#a-transformation)
10. [Hair and clothes](#hair-and-clothes)
11. [Characters and places](#characters-and-places)
12. [Fights](#fights)
13. [Events](#events)
14. [Text](#text)
15. [Testing](#testing)
16. [Rules that keep worlds safe](#rules-that-keep-worlds-safe)
17. [When something does not work](#when-something-does-not-work)
18. [What addons cannot do yet](#what-addons-cannot-do-yet)

## What you can do

| You want to | Use | Java needed |
|---|---|---|
| Change the damage, cost, cooldown, size or level of a move | [`move_edit`](#changing-a-move) file | No |
| Change how dodging, blocking or flying works in numbers | [`skill_edit`](#changing-a-skill) file | No |
| Turn a move, skill or quest off | `"disable": true` in an edit file | No |
| Add, change, replace or remove steps of a quest, or change its rewards | [`quest_edit`](#changing-quests-with-files) file | No |
| Write a new quest with the mod's characters, places and fights | [`quest`](#writing-a-quest) file | No |
| Change any text | [Language file](#text) | No |
| Change what a move does | [`Moves.edit`](#changing-what-a-move-does) | Yes |
| Give a skill an extra effect | [`Abilities.onTick`](#adding-to-a-skill-of-the-mod) | Yes |
| Add a move, skill, transformation, hair style or clothes | Register it | Yes |
| Add a character, a place or a fight for quests | Register it | Yes |
| React when a move is fired, a skill is used or a quest step is done | [Events](#events) | Yes |

Everything in the table without Java also works in a plain data pack. Text is the exception: it needs a resource pack or a mod.

## The quickest start

[`examples/addon`](examples/addon) is a complete addon that uses every part of this guide. Copy the folder, put the Dragon Block Super jar in its `libs` folder and run `./gradlew runClient`. Its [README](examples/addon/README.md) explains how to rename it.

If you work with an AI coding tool, [AI_ADDON_PROMPT.md](AI_ADDON_PROMPT.md) has a prompt to start with.

If you only want to change numbers or quests, make a data pack. Put this in `saves/<your world>/datapacks/my_changes/`:

`pack.mcmeta`

```json
{
  "pack": {
    "description": "My changes to Dragon Block Super",
    "min_format": [101, 0],
    "max_format": [101, 1]
  }
}
```

`data/my_changes/move_edit/stronger_wave.json`

```json
{
  "move": "ki_wave",
  "damage": { "multiply": 1.5 }
}
```

Type `/reload` in the game. The Ki Wave now does half as much damage again, and the Moves tab shows it.

## Setting up a project

Skip this if you copied the example. To add Dragon Block Super to a NeoForge project of your own, you need Minecraft 26.1, the same NeoForge version as the mod and Java 25.

Put the jar in your project's `libs` folder and depend on it in `build.gradle`:

```groovy
dependencies {
    implementation files("libs/dragonblocksuper-0.2.0-alpha.1.jar")
}
```

In `neoforge.mods.toml`, load after it on both sides:

```toml
[[dependencies.myaddon]]
modId = "dragonblocksuper"
type = "required"
versionRange = "[0.2.0-alpha.1,)"
ordering = "AFTER"
side = "BOTH"
```

Register everything in your mod's constructor:

```java
@Mod("myaddon")
public final class MyAddon {
    public MyAddon(IEventBus modBus) {
        Moves.register(TRIPLE_BLAST);
    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath("myaddon", path);
    }
}
```

The constructor runs on the client and the server, and both need the same content. Use your own namespace for everything, never `dragonblocksuper`.

Do not put the Dragon Block Super jar inside your own. Players install it themselves.

## Changing moves and skills with files

Edit files change numbers without touching the mod. Several addons and packs can change the same move, and a server owner can change them again.

They live in `data/<your namespace>/move_edit/` and `data/<your namespace>/skill_edit/`. The file name is up to you.

**Numbers** can be written in two ways:

| You write | It means |
|---|---|
| `"damage": 30` | Make it 30 |
| `"damage": { "multiply": 1.5 }` | One and a half times what it was |
| `"damage": { "add": 4 }` | 4 more than it was |
| `"damage": { "multiply": 2, "add": -3 }` | Multiply first, then add |

Prefer `multiply` and `add`. They build on other addons' changes, and a plain number throws them away.

**Names** without a namespace mean Dragon Block Super's own, so `ki_wave` is `dragonblocksuper:ki_wave`. Addon entries need the full ID.

**Order**: the edit with the lowest `priority` is made first and the highest has the last word. Without one it is 0. Edits with the same priority go in order of their file's ID.

**Conditions**: a file can start with `"neoforge:conditions"`, for example to be used only when another mod is installed:

```json
{
  "neoforge:conditions": [{ "type": "neoforge:mod_loaded", "modid": "anotheraddon" }],
  "move": "anotheraddon:star_breaker",
  "ki_cost": { "multiply": 0.8 }
}
```

### Changing a move

`data/myaddon/move_edit/heavier_bomb.json`

```json
{
  "move": "ki_bomb",
  "priority": 0,
  "size": { "multiply": 1.25 },
  "cooldown": { "add": 20 },
  "level": 18
}
```

Every field but `move` is optional.

| Field | What it is |
|---|---|
| `disable` | `true` takes the move out of the game. Players who had it get it back when the edit is gone |
| `damage` | Of the whole attack, in half hearts, for a new fighter |
| `ki_cost` | Ki for a new fighter. It grows with their maximum |
| `cooldown` | In ticks. 20 ticks are a second |
| `charge` | Ticks to charge fully. 0 fires at once |
| `size` | Radius of the energy in blocks |
| `reach` | How far it goes in blocks |
| `training_points` | What it costs to learn |
| `level` | The level from which it can be taught, once the player has seen it. Roshi shows it at Kame House. 0 means something else has to teach it |

The mod's own moves:

| Move | Damage | Ki | Cooldown | Charge | Size | Reach | TP | Level |
|---|---|---|---|---|---|---|---|---|
| `basic_ki_blast` | 4 | 8 | 12 | 0 | 0.2 | 60 | 0 | 0 |
| `solar_flare` | 0 | 20 | 240 | 12 | 1 | 14 | 80 | 8 |
| `energy_burst` | 10 | 24 | 80 | 16 | 5 | 5 | 90 | 10 |
| `ki_barrage` | 18 | 32 | 90 | 10 | 0.17 | 44 | 110 | 12 |
| `ki_wave` | 20 | 36 | 80 | 24 | 0.5 | 32 | 120 | 14 |
| `ki_disc` | 17 | 34 | 110 | 26 | 0.7 | 44 | 150 | 17 |
| `ki_bomb` | 28 | 52 | 140 | 50 | 1 | 56 | 180 | 20 |

Everyone has the Basic Ki Blast from the start, so its TP and level do nothing.

### Changing a skill

`data/myaddon/skill_edit/quicker_dodge.json`

```json
{
  "skill": "dodge",
  "settings": {
    "cooldown": { "multiply": 0.8 },
    "ki_cost": 0.05
  }
}
```

`disable`, `training_points`, `level` and `priority` work as for moves. `settings` holds the numbers of that one skill:

| Skill | Setting | Normal | What it is |
|---|---|---|---|
| `dodge` | `cooldown` | 30 | Ticks until the next dodge |
| | `safe_ticks` | 8 | How long attacks miss |
| | `ki_cost` | 0.08 | Share of maximum Ki |
| `block` | `reduction` | 60 | Percent of the damage that is stopped |
| | `strength` | 1 | How much the guard takes before it breaks. 2 is twice as much |
| | `perfect_ticks` | 4 | How long after raising it a block is perfect |
| | `broken_ticks` | 100 | How long a broken guard stays down |
| | `ki_cost` | 0.25 | Share of maximum Ki for a whole guard's worth of blocking |
| `heavy_blow` | `power` | 1.5 | How fast the target flies off |
| | `cooldown` | 100 | Ticks until the next one |
| | `ki_cost` | 0.06 | Share of maximum Ki, for the blow and for each time the attacker follows |
| | `follows` | 2 | How often one can follow in a row |
| | `wall_damage` | 0.5 | Part of the blow's damage that a wall does on top |
| `high_jump` | `power` | 0.85 | How fast the jump starts. Higher goes higher |
| | `soft_blocks` | 16 | How many blocks of a fall do no harm after such a jump |
| `afterimage` | `image_ticks` | 16 | How long the image stays |
| | `range` | 6 | How far away the attacker may be, in blocks |
| `ki_sense` | `range` | 24 | How far level 1 reaches, in blocks |
| | `range_per_level` | 26 | How much further each level reaches |
| | `upgrade_price` | 1 | Multiplies the Training Points of all its upgrades |
| `flight` | `ki_cost` | 0.01 | Ki per second, as a share of a new fighter's maximum. More Ki raises it only a little |
| | `sprint_ki_cost` | 0.025 | The same while sprinting |
| | `speed` | 1 | 2 is twice as fast |

Each setting has limits, such as 0 to 100 for `reduction`. A number outside them is moved to the nearest limit.

## Changing quests with files

A `quest_edit` changes a quest that the mod or another addon made. The rest of the quest stays as it is, and so do its texts and everyone's progress.

`data/myaddon/quest_edit/turtle_snack.json`

```json
{
  "quest": "ch1/lost_turtle",
  "steps": [
    {
      "after": "step2",
      "step": {
        "name": "snack",
        "type": "deliver",
        "site": "turtle_road",
        "npc": "turtle",
        "item": "#dragonblocksuper:cooked_meals",
        "count": 1,
        "intro": ["turtle"],
        "lines": ["turtle"]
      }
    },
    { "change": "step1", "with": { "radius": 20 } }
  ],
  "add_rewards": { "training_points": 10 }
}
```

| Field | What it does |
|---|---|
| `quest` | Which quest. Required |
| `priority` | As for moves |
| `disable` | `true` takes the quest out of the story. What needed it goes on as if it was done. Nobody gets its rewards, so think twice about quests that hand out something important |
| `set` | Changes fields of the quest other than its steps, such as `{ "reminder": "goku" }`. Fields you leave out stay. `null` removes one |
| `add_rewards` | Adds to what the quest pays: numbers are added up, lists get longer |
| `steps` | A list of changes, made from top to bottom |

Each entry in `steps` is one of these:

| Entry | What it does |
|---|---|
| `"before": "step3", "step": { … }` | Puts a new step in front of `step3` |
| `"after": "step3", "step": { … }` | Puts a new step behind it |
| `"replace": "step3", "step": { … }` | Swaps it for another. Without a `name` the new step keeps the old name and texts |
| `"change": "step3", "with": { … }` | Changes only the fields in `with`. `null` removes one |
| `"remove": "step3"` | Takes it out |

**Step names.** Steps of the mod's quests are called `step1`, `step2` and so on, as they stand in its file. They keep those names when an edit puts others between them. A step you add needs a `name`, and your namespace is put in front: `snack` above becomes `myaddon.snack`. Use that longer name to change it from another edit. Two addons can both add a `snack`.

**Text.** The new step's texts go in your language file, under the quest you changed:

```json
{
  "quest.dragonblocksuper.ch1.lost_turtle.myaddon.snack": "Give the turtle a cooked meal",
  "quest.dragonblocksuper.ch1.lost_turtle.myaddon.snack.intro1": "You would not have something warm?",
  "quest.dragonblocksuper.ch1.lost_turtle.myaddon.snack.line1": "I take back everything I said about fire."
}
```

**Progress.** Players in the middle of a quest stay at their step when steps are added around it. If their step is gone, they go on with the one that took its place.

**Mistakes.** An edit works completely or not at all. If anything in it is wrong, the log says so, for example `Skipped quest edit myaddon:turtle_snack: There is no step "step9"`, and the quest stays as it was.

### The quests of Chapter 1

The files are in [`data/dragonblocksuper/quest/ch1`](src/main/resources/data/dragonblocksuper/quest/ch1). Read the one you want to change first.

| Quest | Needs | Steps |
|---|---|---|
| `ch1/first_lesson` | | talk, encounter, talk |
| `ch1/radar_girl` | `first_lesson` | talk, deliver, encounter, upgrade, talk |
| `ch1/lost_turtle` | `radar_girl` | reach, encounter, talk |
| `ch1/turtle_hermit` | `lost_turtle` | reach, talk, interact, encounter, talk |
| `ch1/oolong` | `turtle_hermit` | reach, talk, encounter, encounter, talk |
| `ch1/desert_bandit` | `oolong` | reach, encounter, interact |
| `ch1/fire_mountain` | `desert_bandit` | reach, talk, talk, encounter, interact |
| `ch1/emperors_wish` | `fire_mountain` | encounter, reach, encounter, reach, encounter |
| `ch1/full_moon` | `emperors_wish` | talk, encounter, talk, talk |

### The quests of Chapter 2

The files are in [`data/dragonblocksuper/quest/ch2`](src/main/resources/data/dragonblocksuper/quest/ch2).

| Quest | Needs | Steps |
|---|---|---|
| `ch2/new_student` | `ch1/full_moon` | encounter, talk, reach, encounter, talk, encounter |
| `ch2/marked_stone` | `new_student` | talk, talk, encounter, encounter, talk, encounter |
| `ch2/before_sunrise` | `marked_stone` | talk, encounter, encounter, encounter, encounter, talk |
| `ch2/eight_months` | `before_sunrise` | talk, encounter, encounter, talk, talk, encounter |
| `ch2/papaya_island` | `eight_months` | talk, talk, encounter, encounter, encounter, talk |
| `ch2/final_eight` | `papaya_island` | talk, encounter, encounter, encounter, encounter |
| `ch2/semifinals` | `final_eight` | talk, encounter, talk, encounter, talk |
| `ch2/the_final` | `semifinals` | talk, encounter, encounter, encounter |
| `ch2/big_dinner` | `the_final` | talk, encounter, talk, encounter, talk |

Who stands where in Chapter 2 depends on the quest and step the player is at, so added steps work best at the end of a quest.

Change numbers, texts and rewards freely, and add steps wherever you like. Take more care when you remove a step. Some scenes expect the one before them, so play the quest to its end afterwards.

## Writing a quest

A quest is one file, `data/<your namespace>/quest/<name>.json`. The file says what happens and who speaks, and the language file has the words. A folder becomes part of the ID: `quest/part1/first.json` is `myaddon:part1/first`.

This one needs no Java. It uses the mod's own characters and places:

`data/myaddon/quest/camp_supper.json`

```json
{
  "requires": ["ch1/radar_girl"],
  "order": -1,
  "reminder": "goku",
  "steps": [
    {
      "name": "ask",
      "type": "talk",
      "site": "camp",
      "npc": "goku",
      "lines": ["goku", "goku"]
    },
    {
      "name": "supper",
      "type": "deliver",
      "site": "camp",
      "npc": "goku",
      "item": "#dragonblocksuper:cooked_meals",
      "count": 5,
      "intro": ["goku"],
      "lines": ["goku"],
      "rewards": { "training_points": 15 }
    }
  ],
  "rewards": {
    "training_points": 30,
    "items": ["minecraft:golden_apple"],
    "teaches": ["solar_flare"]
  }
}
```

Its texts:

```json
{
  "quest.myaddon.camp_supper.title": "Supper at the Camp",
  "quest.myaddon.camp_supper.reminder": "Is it ready yet?",
  "quest.myaddon.camp_supper.ask": "Talk to Goku",
  "quest.myaddon.camp_supper.ask.line1": "You smell that? Me neither. That is the problem.",
  "quest.myaddon.camp_supper.ask.line2": "Bring five cooked meals and I will show you a trick.",
  "quest.myaddon.camp_supper.supper": "Bring Goku cooked meals",
  "quest.myaddon.camp_supper.supper.intro1": "Is that for me?",
  "quest.myaddon.camp_supper.supper.line1": "Now close your eyes. No, really, close them!"
}
```

### Fields of a quest

| Field | What it is |
|---|---|
| `requires` | Quests that must be finished first. Leave it out for a quest that is open from the start |
| `order` | Of all quests a player could start next, the lowest number comes first. Without one it is 0. With the same number, the mod's own quests come before addons. Players do one quest at a time, so use a negative number to slip yours between two of the story |
| `reminder` | Who says the reminder line when they have nothing else to say during this quest. Nobody else says it. Required |
| `radar` | `true` shows the way only to players who carry the Dragon Radar |
| `steps` | At least one. Required |
| `rewards` | For the whole quest |

### Fields of a step

| Field | What it is |
|---|---|
| `type` | See below. Required |
| `name` | Small letters, numbers, `_`, `-` and `.`. Part of the text keys and of saves. Without one it is `step1`, `step2` and so on. Give names, so you can add steps later without shifting texts |
| `site` | The place, which the tracker points to |
| `npc` | Who it is about |
| `lines` | Who speaks when the step is done, or during a talk. One name for each line of text |
| `intro` | Who speaks before handing something over |
| `count` | How many. Without one it is 1 |
| `radius` | How near is near enough, in blocks. Without one it is 16 |
| `rewards` | Paid right after this step |

| Type | Done when the player | Needs |
|---|---|---|
| `talk` | has heard someone out | `npc`, `lines` |
| `reach` | comes within `radius` of the place | `site` |
| `deliver` | hands over `count` items of a tag | `npc`, `item` |
| `interact` | uses the object standing there | `site`, `npc` |
| `encounter` | wins a fight, or sees a scene to its end | `site`, `encounter` |
| `upgrade` | raises any attribute | |
| `advancement` | has an advancement | `advancement`, with its full ID |
| `trigger` | did what your code counts, `count` times | `trigger`, with its full ID |

- `item` is always an item tag and starts with `#`. For a single item, make a tag with just that item, as in `data/myaddon/tags/item/bread.json`.
- `advancement` is the strongest type without Java. Minecraft's advancements can notice crafting, killing, eating, travelling, enchanting and much more. Leave out `display` and the player never sees it. An advancement the player had before counts too.
- `trigger` needs one line of Java wherever the thing happens: `Story.trigger(player, MyAddon.id("monster_beaten"))`. It only counts while the player is on a step that waits for it. `Story.trigger(player, id, 5)` counts five at once.

A hidden advancement for a quest step, `data/myaddon/advancement/story/hold_bread.json`:

```json
{
  "criteria": {
    "bread": {
      "trigger": "minecraft:inventory_changed",
      "conditions": { "items": [{ "items": "minecraft:bread" }] }
    }
  }
}
```

### Rewards

| Field | What it gives |
|---|---|
| `training_points` | Training Points |
| `items` | One of each item in the list. Repeat an item to give more |
| `teaches` | Moves and skills the player can learn from now on |
| `grants` | Moves and skills the player has learned at once, without Training Points |
| `forms` | Transformations, if the player's race can use them |
| `dragon_balls` | Lights up story balls in the profile, by number of stars. They are not items |

### What the mod has for your quests

- **Places**: `camp`, `turtle_road`, `kame_house`, `village`, `oolong_house`, `hideout`, `fire_mountain`, `fire_mountain_ruins`, `castle`, `castle_cell`, `castle_yard` (the courtyard, where Goku and Bulma are after the Great Ape). From Chapter 2: `launch_road`, `training_island`, `island_jungle`, `island_field`, `island_tree`, `island_beach`, `island_boulder`, `papaya_island`, `arena_ring`, `arena_hall`, `arena_dinner`
- **Speakers**: `bulma`, `goku`, `turtle`, `bear_thief`, `master_roshi`, `grandma`, `oolong`, `yamcha`, `puar`, `ox_king`, `child_chi_chi`, `mai`, `shu`, `pilaf`, `shenron`, `kid_krillin`, `launch`, `jackie_chun`, `nam`, `bacterian`, `giran`, `announcer`, `officer`, `jade`, `wine`, `ivory`, and `you` for the player's own thoughts
- **Fights and scenes**: see `encounter` in the mod's quest files

Anyone can speak in `lines`, wherever they are. But `npc` has to stand at the `site`, and some characters only stand there during part of the story. Try it with a player who is that far.

## A move

A `Move` is a kind of attack. Players learn it, then make their own versions with their own name, colours and levels. The Moves tab, the editor with its preview, slots, Ki costs, charging, cooldowns, poses, move codes and saving all work without extra code.

```java
static final Move TRIPLE_BLAST = new Move(
        MyAddon.id("triple_blast"),
        MoveShapes.of(MoveStyle.BLAST, release -> {
            // The damage of a release is for the whole attack, so each bolt gets a third.
            var third = release.withDamage(release.damage() / 3);
            for (int turn = -8; turn <= 8; turn += 8) {
                KiAttacks.blast(third, turn, 0);
            }
        }),
        14,      // Ki for a new fighter
        6.0F,    // damage. A Basic Ki Blast has 4
        30,      // cooldown in ticks
        10,      // ticks to charge, or 0 to fire at once
        0.2F,    // radius in blocks
        48,      // reach in blocks
        60,      // Training Points to learn it
        5);      // level from which Roshi shows it, or 0 to teach it yourself

// In the mod constructor:
Moves.register(TRIPLE_BLAST);
```

**The shape** says what the move does:

- `MoveShapes.BLAST`, `WAVE`, `BOMB`, `BURST`, `BARRAGE`, `FLASH` and `DISC` are the mod's own attacks. Use one directly if you only want other numbers.
- `MoveShapes.of(style, action)` runs your code when the move is let go. `MoveStyle` picks the pose, the energy in the hands and the preview in the editor. It has the same seven names.
- For an attack that goes on for a while, implement `MoveShape` yourself and use its `tick`. `MoveShapes.BARRAGE` is a short example.

**The release** is what your code gets. Stats, levels, power release, form and charge are already counted in.

| Method | What it is |
|---|---|
| `player()`, `move()`, `own()` | Who fires, the move, and the player's own version of it |
| `damage()` | For the whole attack, in half hearts |
| `size()`, `reach()` | In blocks |
| `charge()` | How far it was charged, up to 1 |
| `color()`, `core()`, `trim()` | The colours, shape, trail and voice the player picked |
| `withDamage(…)`, `withRange(size, reach)`, `withColors(color, core)` | A copy with something changed |

**The building blocks** are in `KiAttacks`. They look right, respect who may be hurt and use the player's colours.

| Method | What it does |
|---|---|
| `blast(release)`, `blast(release, yaw, pitch)` | A bolt, turned by some degrees if you like |
| `barrageBolt(release, index)` | One bolt of a barrage, from alternating hands |
| `wave(release)`, `bomb(release)`, `burst(release)`, `disc(release)`, `flash(release)` | The other attacks |
| `canHit(owner, target)` | Whether someone may be hurt. Ask it before any damage of your own |
| `hit(level, attack, owner, target, damage, push)` | Hurts someone, and pays Training Points for it |

The action runs on the server only, and the Ki has already been paid.

`BrokenGround.crater(level, middle, radius, player)` breaks natural ground for a while, up to 4 blocks around a point. It repairs itself, drops nothing, and respects the server's settings and mods that protect land. Which blocks break is the block tag `dragonblocksuper:breaks_in_fights`. Add yours to it with a data pack, but only what nobody builds with.

### Changing what a move does

Numbers belong in a [`move_edit` file](#changing-a-move), where others can adjust them. For anything else use `Moves.edit`, in the mod constructor. This makes the Energy Burst heal a little as well:

```java
Moves.edit(Moves.ENERGY_BURST.id(), move -> {
    var before = move.shape();
    return move.withShape(MoveShapes.of(before.style(), release -> {
        before.release(release);
        release.player().heal(2);
    }));
});
```

- It works for any move, also from an addon that loads later. Use its ID, and nothing happens if it is not there.
- Keep `before` and call it, so other addons' changes survive. A move that uses `tick`, like the Ki Barrage, needs its `tick` passed on too. `MoveShapes.of` does not do that, so implement `MoveShape` for those.
- `withKiCost`, `withDamage`, `withTiming`, `withRange` and `withLearning` change the numbers. Edit files come after this and have the last word.
- `Moves.find(id)` is the move with every change, and is empty while it is disabled. `Moves.registered(id)` is the original.

## A skill

A skill is anything that is not an attack. It appears on the Skills tab once it is taught.

```java
static final Ability SECOND_WIND =
        new Ability(MyAddon.id("second_wind"), Ability.Kind.SKILL, 80, 10);   // Training Points, level
private static final SkillSetting HEALING = SkillSetting.register(SECOND_WIND, "healing", 1, 0, 20);

// In the mod constructor:
Abilities.register(SECOND_WIND, player -> {
    if (player.tickCount % 100 == 0) {
        player.heal(HEALING.value());
    }
});
```

- The action runs every server tick, for living players who learned the skill. Keep it cheap. Leave it out if your skill works some other way, and ask `Abilities.has(player, SECOND_WIND)` where it matters. That works on both sides for the local player.
- `SkillSetting` is a number that `skill_edit` files can change, here with the normal value 1 and limits of 0 and 20. Read `value()` each time and never keep a copy, because `/reload` can change it. `ticks()` is the same as a whole number.
- `Abilities.teach(player, ability)` teaches a move or skill from your code. For a move, get its ability with `Abilities.find(move.id())`. A quest does it with `teaches`.

- `Abilities.grant(player, ability)` teaches it and learns it at once, for free.
- `Abilities.show(doer, id)` is for a character or player who performs it: everyone watching has then seen it. `Abilities.witness(player, id)` does the same for one player. Whoever has seen it is taught it as soon as their level is high enough. Players who use a move show it to others by themselves.

### A skill with upgrades

```java
// In the mod constructor, after registering the skill. Level 2 costs 100 Training Points, level 3 costs 200:
SkillLevels.register(SECOND_WIND, 100, 200);

// Where it matters:
player.heal(HEALING.value() * SkillLevels.of(player, SECOND_WIND));
```

The Skills tab then offers each level. `SkillLevels.of` is 0 for someone who has not learned the skill, and 1 to begin with. Levels are saved with the player. `upgrade_price` is added to the skill's settings by itself.

Put entity types without Ki, such as robots, in the tag `data/dragonblocksuper/tags/entity_type/no_ki.json`. Ki Sense does not feel them.

### Adding to a skill of the mod

```java
// A fighter who learned to fly also never takes damage from falling far.
Abilities.onTick(Abilities.FLIGHT.id(), player -> player.resetFallDistance());
```

It runs every server tick, after the skill's own code. To forbid a dodge or a block in some situation, use [`SkillUseEvent`](#events).

## A training weight

Any item that can be worn becomes a training weight with one component. It works in the four armour slots and in every slot of Curios. A tooltip says what it does.

```java
static final DeferredItem<Item> HEAVY_BOOTS = ITEMS.registerSimpleItem("heavy_boots", properties -> properties
        .stacksTo(1)
        .component(DataComponents.EQUIPPABLE, Equippable.builder(EquipmentSlot.FEET).build())
        // 20% more Training Points from fights, 20% slower, 5% less damage
        .component(ModDataComponents.TRAINING_WEIGHT.get(), new TrainingWeight(0.2F, 0.2F, 0.05F)));
```

- The same as text, for commands and loot tables: `dragonblocksuper:training_weight={training_points:0.2f,speed:0.2f,damage:0.05f}`.
- Several weights never add up. Only the one with the most Training Points counts.
- `TrainingWeights.of(entity)` is what someone wears right now, on both sides.
- For a Curios slot, put your item in its tag, such as `data/curios/tags/item/back.json`. This mod gives players the `head` and `back` slots. Curios is optional, so keep code that uses its classes away from the rest.
- Roshi's weighted turtle shell is 0.3, 0.15 and 0.15. The model on the back belongs to that item alone.

## A transformation

```java
static final PlayerForm VIOLET_DAWN = new PlayerForm(
        MyAddon.id("violet_dawn"), "form.myaddon.violet_dawn",
        50, 400,                   // ticks to transform for a new one, and seconds of fighting to master it
        0.08F, 0.02F, 0.005F,      // share of maximum Ki to transform, then per second when new, and when mastered
        1.4F, 0x9B5CFF,            // damage once mastered, and the aura
        null, 0xFFFFFF, 0xB48CFF,  // hair mesh (none), its colour, and the eyes
        player -> true)            // who may use it. Runs often, so only look and change nothing
        .withControl(1500)         // from here on it costs no Ki
        .withScene(FormScene.DEFAULT.withLine("form.myaddon.violet_dawn.line"));

// In the mod constructor:
PlayerForms.register(VIOLET_DAWN);
```

The wheel, the Forms tab, charging, mastery, the aura and a first-time scene work without extra code. A quest unlocks it with `forms`, and your own code with `PlayerForms.grant(player, id)`, which also tells the player.

[TRANSFORMATIONS.md](TRANSFORMATIONS.md) explains every number, mastery, hair for forms and how to make a scene of your own.

## Hair and clothes

Both appear in the character creator, after the mod's own. Colours, saving, other players and character codes work without extra code. Register them on both sides, or the server refuses the look.

```java
CharacterParts.registerHair(MyAddon.id("afro"));
CharacterParts.registerOutfit(MyAddon.id("tunic"));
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

`tools/hair/convert_hair.py` in this repository makes the mesh and the picture from an OBJ file, for example one exported from Blender. It needs Python with NumPy and Pillow, and explains the size and direction to model in. It also warns if the hair covers the eyes or the space for a scouter lens. [`examples/addon/art/afro.obj`](examples/addon/art/afro.obj) is a model to try it with.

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

## Characters and places

A quest character is an entity of type `StoryNpc`. It stands at its place, looks at players, cannot be hurt and talks when a quest says so. You register the entity as in any NeoForge mod:

```java
private static final DeferredRegister.Entities ENTITIES = DeferredRegister.createEntities("myaddon");

static final Identifier HERMIT_ID = MyAddon.id("hermit");   // the name for quest files
static final DeferredHolder<EntityType<?>, EntityType<StoryNpc>> HERMIT = ENTITIES.registerEntityType("hermit",
        (type, level) -> new StoryNpc(type, level, HERMIT_ID), MobCategory.MISC,
        builder -> builder.sized(0.6F, 1.95F).eyeHeight(1.65F).clientTrackingRange(8).fireImmune()
                .noLootTable().noSave());

// In the mod constructor:
ENTITIES.register(modBus);
modBus.addListener((EntityAttributeCreationEvent event) -> event.put(HERMIT.get(),
        Mob.createMobAttributes().add(Attributes.MOVEMENT_SPEED, 0.25).build()));
```

Keep `noSave()`: the place brings its characters back by itself. The client also needs a renderer, see [`ExampleClient.java`](examples/addon/src/main/java/com/example/exampleaddon/ExampleClient.java), which borrows the villager's model.

A place is a spot in the Overworld that the game picks once for each world and remembers:

```java
StorySites.register(new StorySites.Site(
        MyAddon.id("hermit_camp"),
        Optional.of(StorySites.CAMP),      // measured from Goku's house, or Optional.empty() for the world spawn
        80, 140,                           // how far away, in blocks
        true,                              // light a campfire in the middle
        List.of(new StorySites.Resident(HERMIT, 2, 1))));   // who stands there, and where from the middle
```

`StorySites.position(server, id)` is where it ended up, or empty while the game is still looking. Nothing is built there except the campfire. `StorySites.standingSpot(level, pos)` finds ground to stand on nearby.

When the quest has nothing for a character, they make small talk. Call `SmallTalk.register(MyAddon.id("hermit"), 3)` while the game loads and add the texts `npc.myaddon.hermit.chat1` to `chat3`. They take turns. Without any, a character repeats their own last reminder, or stays silent.

In conversations the player's view turns to the nearest visible character whose ID matches the speaker.

## Fights

An `Encounter` is a fight at a place. The mod starts it when a player whose quest wants it comes within 20 blocks, lets others join, starts over when everybody leaves, and gives everyone inside credit. You write what happens:

```java
final class HuskAmbush extends Encounter {
    HuskAmbush(ServerLevel level, Identifier site, BlockPos middle) {
        super(level, site, middle);
    }

    @Override
    protected void fight(List<ServerPlayer> participants) {
        // Every tick. Spawn, steer and count your enemies here.
        setCount(beaten);
        if (beaten == 3) {
            succeed();
        }
    }

    @Override
    protected void end(boolean won) {
        // Always remove what you spawned.
    }
}

// In the mod constructor. 3 is the number the tracker counts to, or 0 for none:
Encounters.register(MyAddon.id("husk_ambush"), new Encounters.Type(3, HuskAmbush::new));
```

| Method | When it runs |
|---|---|
| `stage()` | Every tick while a player comes near, before the fight. Put enemies in place |
| `begin()` | Once, when the fight starts |
| `fight(participants)` | Every tick of it. Required |
| `pause()` | When nobody is inside any more. Hide boss bars here |
| `end(won)` | At the end, also when it starts over and when the server stops |
| `struck(npc, player)` | When someone hits a friendly character |

- Call `succeed()` right away when `level.getDifficulty()` is Peaceful and your enemies are monsters. They cannot exist there, and the player would be stuck.
- `new Encounters.Type(goal, factory, true)` is a scene that players can skip by holding sneak.
- [`HuskAmbush.java`](examples/addon/src/main/java/com/example/exampleaddon/HuskAmbush.java) is a whole one.

**A wave of your own fighter** can lock with a player's in a beam struggle:

```java
level.addFreshEntity(KiWaveEntity.scene(level, hands, target, 0.5F, 0xC048FF, 0xFFFFFF, 20).of(new BeamStruggle.Rival() {
    public LivingEntity fighter() { return boss; }

    // From 0 to 1, every tick. Someone who taps quickly reaches about 0.8.
    public float effort(int ticks) { return 0.5F; }

    // The player's wave has hurt your fighter already if it lost. Hurting the player is up to you.
    public void ended(boolean won, LivingEntity other) { }
}));
```

Such a wave does no damage by itself, so check who it hits while `isStruggling()` is false. `other` is null after a draw.

To let players fight it again from the journal, once they finished a quest:

```java
// fight, place, quest that opens it, Training Points, and whether it is a friendly spar
Challenges.register(new Challenges.Challenge(
        MyAddon.id("husk_ambush"), MyAddon.id("hermit_camp"), MyAddon.id("hermits_favour"), 30, false));
```

The last value can also be a `Challenges.Kind`: `FIGHT`, `SPAR`, or `CHORE` for work, which pays more with a training weight on.

## Events

All are on `NeoForge.EVENT_BUS` and run on the server.

| Event | When | What you can do |
|---|---|---|
| `MoveReleaseEvent` | Before any move goes off | Cancel it, and nothing is spent. Or `setRelease` a copy with other damage, range or colours |
| `SkillUseEvent` | Before a player dodges, raises their guard or lands a Heavy Blow | Cancel it |
| `QuestStepEvent` | After a step is done and paid | Look at `player()`, `quest()`, `step()` and `isQuestDone()` |

```java
// The last stand: below a quarter of their health, a fighter's attacks hit 25% harder.
NeoForge.EVENT_BUS.addListener((MoveReleaseEvent event) -> {
    var player = event.release().player();
    if (player.getHealth() < player.getMaxHealth() / 4) {
        event.setRelease(event.release().withDamage(event.release().damage() * 1.25F));
    }
});

// Nobody can dodge while slowed.
NeoForge.EVENT_BUS.addListener((SkillUseEvent event) -> {
    if (event.skill().id().equals(Abilities.DODGE.id()) && event.player().hasEffect(MobEffects.SLOWNESS)) {
        event.setCanceled(true);
    }
});
```

`Parties.members(player)`, `Parties.mates(player)` and `Parties.together(one, other)` tell you who plays together, on the server. `KiAttacks.canHit` already knows that members of a party are safe from each other.

## Text

Every name and line is in a language file, `assets/<namespace>/lang/en_us.json`. Slashes in an ID become dots.

| Key | What it is |
|---|---|
| `ability.myaddon.triple_blast` | Name of a move or skill. Add `.description` for the line below it |
| `form.myaddon.violet_dawn` | Name of a form, as you gave it in Java. Add `.short` for small Ki bars |
| `hair.myaddon.afro`, `outfit.myaddon.tunic` | Names in the character creator |
| `npc.myaddon.hermit` | Name over what a character says. Add `.about` for the journal |
| `entity.myaddon.hermit` | Name over the character's head |
| `place.myaddon.hermit_camp` | Name of a place |
| `challenge.myaddon.husk_ambush` | Name of a repeatable fight |
| `quest.myaddon.camp_supper.title` | Name of a quest |
| `quest.myaddon.camp_supper.reminder` | The reminder line |
| `quest.myaddon.camp_supper.supper` | What the tracker says during the step `supper` |
| `quest.myaddon.camp_supper.supper.line1` | The first entry of `lines`, then `.line2` and so on |
| `quest.myaddon.camp_supper.supper.intro1` | The first entry of `intro` |

To change a text of Dragon Block Super, put the same key in `assets/dragonblocksuper/lang/en_us.json` of your addon. Only list the keys you change. This works because your addon loads after the mod, so keep `ordering = "AFTER"`. A resource pack can do the same.

```json
{
  "quest.dragonblocksuper.ch1.lost_turtle.title": "A Hungry Turtle Far from Home"
}
```

## Testing

In a world with cheats:

| Command | What it does |
|---|---|
| `/reload` | Reads data packs again, with quests and edits. For a mod, rebuild its resources first |
| `/dbs learn moves myaddon:triple_blast` | Teaches a move. Learn it in the profile (**V**) |
| `/dbs learn skills myaddon:second_wind` | Teaches a skill |
| `/dbs learn forms myaddon:violet_dawn` | Unlocks a form |
| `/dbs forget moves …`, `/dbs forget skills …` | Takes it away again |
| `/dbs add tp 1000` | Gives Training Points |
| `/dbs balls add all` | Gives every Dragon Ball. A number from 1 to 7 gives one, `remove` takes them away |
| `/dbs story get` | Your quest and step |
| `/dbs story set myaddon:camp_supper 2` | Goes to the second step. What came before counts as done, without rewards |
| `/dbs story reset` | Starts the story over |

`/dbs story set` counts steps as they are after all edits.

Then look at `logs/latest.log`, or `run/logs/latest.log` in a project. This line says how much was read:

```
Loaded 9 quests and 1 quest edits
Loaded 1 move edits and 1 skill edits
```

Before you release, also try your addon:

- with a new character and with one from before your addon
- with a second player, or on a server
- on a dedicated server, which finds client code in the wrong place
- in a world where your addon was removed again

## Rules that keep worlds safe

- **IDs are forever.** IDs of moves, skills, forms, looks, quests and places, and names of quest steps, are written into players' saves. Choose them well and do not rename them after a release.
- **Both sides need the same.** The server and every player need your addon if it has Java in it. A data pack is only needed on the server, and its edits are sent to everyone.
- **Removing your addon is safe.** What players learned from it is ignored and comes back with it. A player in the middle of one of its quests goes on with the next one.
- **Only the server decides.** Do not trust anything a client sends. Everything in this guide already runs in the right place.
- **Change, do not replace.** A file of yours at the mod's own path, such as `data/dragonblocksuper/quest/ch1/oolong.json`, would replace the whole quest and break with every update. Use an edit.

## When something does not work

| You see | Look at |
|---|---|
| Nothing changed | The `Loaded …` lines in the log. If your file is not counted, check the folder: `move_edit`, `skill_edit`, `quest_edit` and `quest`, without an s |
| `Skipped move edit …`, `Skipped quest edit …` | The rest of the line says why. Everything else still works |
| `Couldn't parse data file` | The JSON is broken, or a field has the wrong kind of value |
| `Couldn't read quest` | A step lacks something its type needs |
| `Quest … can never start` | `requires` names a quest that does not exist |
| The quest does not come | Players do one quest at a time, and the mod's come first. Set a lower `order` |
| Words like `quest.myaddon.first.title` on screen | That key is missing in the language file |
| Players cannot join | Versions differ, or the addon is missing on one side |
| The server crashes with a class from `net.minecraft.client` | Client code is used outside your client class |
| The server refuses a hair style or clothes | They are only registered on the client |

If the mod itself is at fault, [open an issue](../../issues) with the log and the smallest addon that shows it.

## What addons cannot do yet

- Change the numbers of a transformation with a file, or change the mod's own forms
- Add a race or an attribute
- Add a voice, trail or shape to the move editor
- Build a structure at a place. Use Minecraft's own structure files for that
- Offer several quests at once

Tell us in an issue which one you need. That helps decide what comes next.
