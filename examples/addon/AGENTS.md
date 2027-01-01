# Working on this addon

An addon for Dragon Block Super, a NeoForge mod for Minecraft 26.1. Java 25, Gradle with ModDevGradle.

## Where things are

- `src/main/java`: code. `ExampleAddon` registers everything, `ExampleClient` holds all client-only code.
- `src/main/resources/data/<mod id>/`: `quest`, `quest_edit`, `move_edit`, `skill_edit`, `advancement`.
- `src/main/resources/assets/<mod id>/`: textures, hair meshes and `lang/en_us.json`.
- `libs/`: the Dragon Block Super jar. Its API is whatever that jar contains.

The full guide is `ADDONS.md` in the Dragon Block Super repository, with `TRANSFORMATIONS.md` for forms.

## Rules

1. Use a data file when it can do the job: numbers of moves and skills, and anything about quests. Write Java for new behaviour.
2. Do not guess names. Check Dragon Block Super classes with `javap -cp libs/dragonblocksuper-<version>.jar <class>` or in its source. Check Minecraft and NeoForge classes in the sources under `build/moddev/artifacts/` after the first build. Minecraft 26.1 differs from older tutorials, for example `Identifier` instead of `ResourceLocation`.
3. Register moves, skills, forms, looks, sites and encounters in the mod constructor, on both sides, with this addon's own namespace.
4. Never rename or reuse an ID or a quest step name that players may already have. They are stored in saves.
5. Classes from `net.minecraft.client` belong in `ExampleClient` or classes only it uses. A dedicated server crashes on them.
6. Change the game only on the server. Move actions, skill ticks, encounters and the events in the guide already run there.
7. Do not edit or copy the mod's own files. Change its quests, moves and skills with edit files, `Moves.edit`, `Abilities.onTick` and events, so other addons keep working.
8. Every name and line of text goes in `en_us.json`. Nothing visible is written in code.
9. Use only art, sounds and text that you made or that has a licence allowing it.

## Check your work

1. `./gradlew build` has to pass.
2. `./gradlew runClient`, open a world with cheats and create a character.
3. Look in `run/logs/latest.log` for `Skipped`, `Couldn't read` and `Couldn't parse`. A data file with a mistake is left out, not fatal, so a clean build does not prove it works.
4. Try each thing: `/dbs learn moves|skills|forms <id>`, `/dbs add tp 1000`, `/dbs story set <quest> <step>`. After changing data files, rebuild them and use `/reload`.
5. Look for raw keys such as `quest.myaddon.first.title` on screen. They mean a missing line in the language file.

Say what you tested in the game and what you only compiled.
