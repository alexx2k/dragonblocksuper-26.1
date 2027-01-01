# Dragon Block Super

A Dragon Ball-inspired mod for Minecraft 26.1, built with NeoForge. It brings free-form training, exploration and character progression into a survival world.

This is an early alpha: Chapter 1 can be played from start to finish, but numbers and balance will change. Back up worlds you care about. See the [changelog](CHANGELOG.md).

## Features

- Character creation: Human or Saiyan, 11 hair styles after Dragon Ball characters, faces and clothes, with any colour you like. It fully replaces your Minecraft skin
- Lock-on, and scouters that read power levels
- Six trainable attributes, earned through combat
- Ki, power release and four kinds of attack: blasts, waves, bombs and an energy burst that spreads out around you
- A move creator: make your own versions, preview them, pick their colours and name, and level them up with Training Points
- Three special attacks besides those: a barrage, a blinding flash and a cutting disc
- Transformations with mastery, custom hair and auras. Saiyans unlock Super Saiyan after Chapter 1, with enough training, and can push on to Super Saiyan 3. Arrange your transformation wheel (X) on the Forms tab
- Eight survival quests in Chapter 1, The Seven Dragon Balls, with places to find such as Kame House, Pilaf's castle and Korin's village
- After the story: hunt the seven Dragon Balls for a wish, spar with Goku, Yamcha and Roshi, and fight the bosses again
- Dinosaur Island, a stony island far out at sea, and bandits and robots on land
- A journal, advancements and a settings screen
- Flight: double-tap jump, sprint to fly wherever you look, and you catch yourself before a bad fall. Costs Ki, and Agility makes it faster
- Dodge: a quick burst with R that makes attacks miss for a moment. Costs Ki
- Block: hold F to raise your guard. Too many hits break it, and a well-timed block takes no damage
- Health shown as a percentage bar
- Capsule storage in three sizes
- Plantable Saibamen

## Playing Chapter 1

Create a fighter in Survival and follow the marker to Goku’s house in the woods. Bring Goku three cooked meat or fish items. Use **V** for your profile and the Quests tab. Block (**F**), Dodge (**R**) and Basic Ki Blast (**Ctrl + right click**) are available immediately.

The radar points to your next destination. Fights start automatically as you approach. Use the yellow cloud beside Roshi to earn Nimbus, then use the item to call it back. Move forward where you look, jump to rise and sneak to dismount. Fight on foot. Bulma replaces a lost radar and Roshi replaces a lost cloud.

Hold sneak for a second to skip a scene. The Journal button on the Quests tab keeps past dialogue, the people you met, a map and the fights.

### After the story

The radar shows the nearest Dragon Ball. Collect all seven, then use the radar under open sky to call Shenron and choose one of four wishes. Everyone finds their own set, and the balls sleep for a day after a wish.

Pick a sparring partner or a boss under Fights in the journal, then go there. The first three wins a day give Training Points, less each time.

Talk to Roshi for a map to Dinosaur Island. Tyrannosaurs roar before they hunt, and every strong attack comes with a warning, so step aside. Grazers leave you alone if you leave them alone.

### Attacks

Hold **Ctrl + right click** to charge the chosen move and let go to fire. The blast fires at once. Letting go early costs less and hits for less, and a heavy hit breaks the charge. **Ctrl + 1 to 4** picks a move.

Learn attacks with Training Points on the Moves tab of your profile (**V**). Roshi shows you the Ki Wave in the story, and Energy Burst, Ki Wave and Ki Bomb also open at levels 10, 14 and 20. On the same tab, **Create a move** makes your own version, and **Edit** changes its look or raises its Power, Size and Focus. Deleting a version returns the points spent on it. A move code holds its attack, colours, name and style, so you can share it. Levels are not part of the code.

### Your look

Open the profile (**V**) and use the shirt button to change everything but your race, at any time. Every colour can come from a swatch, the sliders or a code such as `#EE7322`.

The two arrow buttons under your character export and import a character code, a line of text that holds the whole character. Keep it to make the same character in another world, or share it. `/dbslook export` and `/dbslook import` do the same from chat.

### Lock-on and scouters

**Z** locks your view on the opponent nearest your crosshair. Flick the mouse sideways to switch and press **Z** again to let go. It turns your view, and your attacks still need to hit.

A scouter shows the name, power level, health and distance of whoever you look at. Craft one from a dye, two glass panes, two iron ingots, a compass and redstone. Lime, light blue, red, purple and yellow dye give the five colours, and another of these dyes recolours it. It goes in the helmet slot. Sneak and use it to change eyes.

### Flight

Personal Flight is a separate skill reserved for a later chapter. For testing, an operator can teach it with `/dbs learn skills flight`, then you can learn it with Training Points in the profile.

## Requirements

- Minecraft 26.1
- NeoForge 26.1.0.19-beta
- Java 25

## Building

```bash
./gradlew build
```

The jar is written to `build/libs/`. Use `./gradlew runClient` for a development client. On Windows use `gradlew.bat`.

## Addons

Other mods can add their own moves, skills, transformations, hair styles and clothes. Start with [ADDONS.md](ADDONS.md). Transformations have more detail in [TRANSFORMATIONS.md](TRANSFORMATIONS.md).

## Model sources

Hair, faces and clothes, and scouters are generated by the `build_` scripts in `tools/hair/`, and capsule models and textures by `tools/capsule/build_capsule.py`. They need Pillow, and the hair also NumPy. `tools/hair/convert_hair.py` turns an OBJ model into a hair style.

## Sounds

The sounds are made from public domain (CC0) recordings. [CREDITS_SOUNDS.md](CREDITS_SOUNDS.md) lists every source.

## Licence

The code and original assets are released under the [MIT licence](LICENSE). It grants no rights to Dragon Ball names, characters or logos.

## Disclaimer

This is an unofficial fan project, not affiliated with or endorsed by Mojang, Microsoft or the owners of Dragon Ball.
