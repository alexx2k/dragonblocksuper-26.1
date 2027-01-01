# Example addon

A small but complete addon for [Dragon Block Super](../../README.md). Copy this folder to start your own. It builds as a project of its own.

It has one of everything the [addon guide](../../ADDONS.md) explains:

| File | What it shows |
|---|---|
| `ExampleMoves.java` | A new attack, Triple Blast. Energy Burst also heals. Every attack hits harder at low health |
| `ExampleSkills.java` | A new skill, Second Wind, with a number that edit files can change and two upgrades. Nobody can dodge while slowed |
| `ExampleLooks.java` | A transformation with its own line in the first-time scene, a hair style and clothes |
| `ExampleItems.java` | Heavy Boots, a training weight |
| `ExampleStory.java`, `HuskAmbush.java` | A character, a place, a fight, something for a quest to count, and a reaction to a quest step |
| `ExampleClient.java` | How the character is drawn. Client only |
| `data/exampleaddon/quest/` | A new quest, A Favour for the Hermit |
| `data/exampleaddon/quest_edit/` | One more step and a bigger reward for a quest of the mod |
| `data/exampleaddon/move_edit/`, `skill_edit/` | Other numbers for the Ki Bomb and for dodging |
| `data/exampleaddon/advancement/` | A hidden advancement that a quest step waits for |
| `assets/exampleaddon/lang/en_us.json` | Every name and line |
| `assets/dragonblocksuper/lang/en_us.json` | Another title for one of the mod's quests |

## Build it

1. Put the Dragon Block Super jar in `libs/`. The version has to match `dbs_version` in `gradle.properties`.
2. Run `./gradlew build`, or `gradlew.bat build` on Windows. It needs Java 25. The addon appears in `build/libs/`.
3. Run `./gradlew runClient` to play with it.

## Make it yours

1. Change `mod_id`, `mod_name` and `mod_group_id` in `gradle.properties`, and `rootProject.name` in `settings.gradle`.
2. Change `MODID` in `ExampleAddon.java` to the same ID, and rename the package.
3. Rename the folders `assets/exampleaddon` and `data/exampleaddon`.
4. Search for `exampleaddon` in all files and replace what is left, including the language file.
5. Delete what you do not need.

Do this before anyone plays with your addon. Its ID is written into players' saves.

## Try it in the game

In a world with cheats, create a character, then:

- `/dbs story set exampleaddon:hermits_favour 1` starts the quest. The arrow in the corner leads to the camp
- `/dbs learn moves exampleaddon:triple_blast` and `/dbs learn skills exampleaddon:second_wind` teach them. Learn them in the profile (**V**)
- `/dbs learn forms exampleaddon:violet_dawn` unlocks the form. Hold **G** to transform
- `/give @s exampleaddon:heavy_boots` gives the training weight
- `/dbs add tp 1000` pays for it all
- `/dbs story set dragonblocksuper:ch1/lost_turtle 3` goes to the step this addon puts into the mod's own quest

`AGENTS.md` has the same rules in short for AI coding tools, and `CLAUDE.md` points to it.
