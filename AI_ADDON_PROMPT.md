# A prompt for making addons with AI tools

Coding agents such as Claude Code, Codex, Cursor or Copilot can write an addon with you. They do much better when they know where the real API is and how to check their work. This prompt tells them.

## Before you start

1. Install Java 25, Git and your AI tool.
2. Make an empty folder for your addon and open the tool there.
3. Have the Dragon Block Super jar ready. Use the same version you play with.
4. Copy the prompt below, fill in the part at the top and send it.

No Java wanted? Say so in the prompt. Numbers, quests and rewards work as a data pack.

## The prompt

````text
Make an addon for Dragon Block Super, a NeoForge mod for Minecraft 26.1.

MY ADDON
- Name: <for example: Saibaman Wars>
- Mod ID: <small letters, numbers and _, for example: saibaman_wars>
- Java package: <for example: com.yourname.saibamanwars>
- Path to the Dragon Block Super jar: <for example: /home/me/Downloads/dragonblocksuper-0.2.0-alpha.1.jar>
- What it should do: <describe it as a player would see it. Say what happens, who is in it, what you get for it,
  and how strong or rare it should be>
- Must not change: <for example: nothing in the mod's own story>

GET READY
1. Clone https://github.com/alexx2k/dragonblocksuper-26.1 into a folder next to my project, not inside it, for
   reading only. Never change anything in it. If you cannot reach it, ask me for a copy.
2. Read ADDONS.md there from start to end. Read TRANSFORMATIONS.md too if my addon has a form.
3. If all of it can be done with data files, tell me so and make a data pack. Otherwise copy examples/addon into my
   project folder, put my jar in libs/, set dbs_version in gradle.properties to match it, and rename everything as
   its README.md explains. Leave no "exampleaddon" behind, and remove the example content I did not ask for.
4. Run ./gradlew build (gradlew.bat build on Windows) before you write any code. If that fails, fix it first.

THEN PLAN
Show me a short plan first: what you will add or change, which parts are data files and which are Java, every new ID,
and anything in my wish that the API cannot do. ADDONS.md has a list of what is not possible yet. Ask about things
that change the result. Decide small things yourself and tell me. Wait for my yes.

RULES
- Use edit files (move_edit, skill_edit, quest_edit) to change the mod's own content. Use Java only for new behaviour.
  Prefer "multiply" and "add" to fixed numbers, so other addons keep working.
- Never guess a class, method, field or JSON key. Look it up in the clone, in examples/addon, or with javap in the
  jar. The jar is right if it differs from the clone. For Minecraft and NeoForge, look in the sources under
  build/moddev/artifacts after the first build. Most tutorials are for older versions and will not compile.
- Register everything in the mod constructor, on both sides, under my mod ID.
- Code that uses net.minecraft.client only goes in the client class.
- Give every quest step a name. Never rename IDs or step names after a release, because they are in players' saves.
- All text goes in en_us.json. No text in code.
- Compare your numbers with the tables in ADDONS.md. A new move should cost about what a similar one of the mod costs.
- Do not copy the Dragon Block Super jar, its code or its art into my addon, other than what comes from
  examples/addon. Do not use art, music or text from the internet unless its licence allows it and you tell me
  the source.
- Do not accept the Minecraft EULA, publish or upload anything for me.

WORK IN SMALL STEPS
Do one feature at a time. After each one:
1. Run ./gradlew build and fix every error.
2. Check that every JSON file is valid and that every text key has a line in en_us.json.
3. Tell me how to try it in the game, with the exact commands, such as
   /dbs learn moves <id>, /dbs learn skills <id>, /dbs learn forms <id>, /dbs add tp 1000 and
   /dbs story set <quest> <step>.
4. When I have played, read run/logs/latest.log and look for "Skipped", "Couldn't read", "Couldn't parse" and
   exceptions. A data file with a mistake is left out with only a line in the log, so a working build proves nothing
   about it.

AT THE END
- Write a README.md for players: what the addon adds, which versions it needs and how to install it.
- List what you tested in the game, what I tested, and what only compiles. Do not call something tested when it was
  only built.
````

## Good wishes get good addons

The more you say about how it plays, the less the agent has to invent. Compare:

- "Add a cool new attack."
- "Add a move called Meteor Kick. You dash up to ten blocks forward and hit the first enemy for about as much as a Ki Wave. It costs less Ki but leaves you open for a second. Roshi teaches it as a reward after the quest The Turtle Hermit."

## Later on

The example comes with an `AGENTS.md` that holds the rules in short, and a `CLAUDE.md` that points to it. Most tools read one of them by themselves, so a new chat can start with just your next wish. When you update Dragon Block Super, ask for this:

```text
I updated Dragon Block Super to <version>. Put the new jar in libs/, change dbs_version, read the "For addon developers"
parts of its CHANGELOG.md since our old version, and fix what no longer compiles or no longer loads. Then list what I
should try in the game.
```

AI tools make mistakes, also with this prompt. Play your addon before you share it.
