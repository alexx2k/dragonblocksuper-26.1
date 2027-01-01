# Adding a transformation

This is the detailed part of the [addon guide](ADDONS.md) about forms. The guide explains how to set up a project, and the [example addon](examples/addon) has a working form.

Add Dragon Block Super as a dependency on both client and server. In your addon's common mod constructor, call `PlayerForms.register` with a `PlayerForm` from `com.alex2k.dragonblocksuper.player.form`. Use the same registration and namespaced ID on both sides.

```java
public static final Identifier MY_FORM =
        Identifier.fromNamespaceAndPath("myaddon", "my_form");

// In the addon mod constructor:
PlayerForms.register(new PlayerForm(
        MY_FORM, "form.myaddon.my_form",
        80, 600,                       // Initial charge ticks and mastery seconds
        0.10F, 0.03F, 0.01F,           // Activation, initial drain and mastered drain as fractions of max Ki
        1.25F, 0x9AD8FF,              // Damage multiplier once mastered, and aura RGB
        null, 0xFFFFFF,                // Optional hair mesh identifier and hair RGB
        player -> true                 // Additional server-side eligibility check
));
```

Add the form's name to your language files. For small Ki bars you can add a short one under the same key with `.short` at the end, such as `"form.myaddon.my_form.short": "MF"`. It is used wherever the full name does not fit, and needs no code. For custom hair, pass the full resource ID in your namespace, such as `myaddon:models/entity/player/my_form.mesh`. The mesh format is a big-endian triangle count followed by three XYZ float triplets per triangle in player head coordinates. A null mesh uses the character's normal hair. To follow the player's own hair style, add a version for each style in a folder named after the mesh, such as `myaddon:models/entity/player/my_form/vegeta.mesh`. Styles without one use the general mesh. Wind triangles counter-clockwise seen from outside. The hair colour is one RGB value; shadows and highlights are derived from it, so meshes carry no colour.

`withBulk(100)` makes the muscles swell, on top of the build the player chose. 100 takes an average fighter to the strongest build of the character creator, and 200 is the most. Max Power uses 160.

To change the eyes of drawn faces while transformed, put their RGB between the hair colour and the eligibility check. Without it they keep their own colour. Eyebrows take the hair colour while a form has its own hair. `.withoutBrows()` removes them, as Super Saiyan 3 does.

The multiplier is the form's power once it is mastered. A new form gives two thirds of what it adds, and the rest grows with the mastery seconds. Add `.withFreshMultiplier(1.1F)` for another start: the lower it is, the more there is to gain. Strong forms should start above the one before and take longer to master. The mod's own take 500, 900 and 1,300 seconds.

Forms are learned by fighting in them, and all these numbers count seconds of a fight. Each second of one counts as one, each point of health taken from a hostile mob, boss or sparring partner adds another, and each point lost to one adds two. Holding a form in peace only counts a quarter. A tyrannosaur is worth about 130 to 170 seconds. If your addon has its own kind of enemy that is not an `Enemy`, call `FormTraining.dealt(player, health)` when it is hurt.

Mastery brings the Ki cost down to the mastered drain. After that a form normally keeps costing that much. Add `.withControl(3600)` for a second stage: the more it is trained, the less it costs, and after that many seconds in all, mastery included, it is free to take on and to hold, and Ki recovers in it as in base form. The mod's own get there after 1,800, 4,800 and 14,400 seconds. Use it with care for your strongest forms. Power multiplies punches, weapons and Ki attacks. Half of what it adds also counts against damage taken, and a quarter of it becomes speed. At 1.6 the player deals 1.6 times the damage, takes 23% less and moves 15% faster. The speed stops growing at 40%. Starvation, the void and `/kill` are not reduced.

The first time a player takes on any form, a short scene plays and their health and Ki are refilled once. The player cannot be hurt during it and can hold sneak to skip it. Every form has one without any setup: `FormScene.DEFAULT`, about seven seconds long, which uses your form's name, aura colour, hair and eyes. It also works for forms that keep the player's own hair.

To change it, add `withScene` to the form:

```java
form.withScene(FormScene.DEFAULT.withLine("form.myaddon.my_form.line"))   // your words under the name
form.withScene(FormScene.DEFAULT.withThunder())                          // for forms that should shake the world
form.withScene(new FormScene(
        List.of(30, 48, 65),       // ticks at which the form shows through for a moment
        128, 206,                  // the burst, and the end
        FormScene.Hair.GROW,       // long hair shoots down the back, filmed from behind. RISE lifts it instead
        true,                      // thunder
        "form.myaddon.my_form.line"))
form.withScene(null)                                                     // no scene, the form changes at once
```

Flashes need at least 10 ticks between them, for players who are sensitive to flashing. A scene that is too tight or longer than 30 seconds is refused when the form is created, with the reason.

After that, changing form keeps health as it is, with one exception: going from an active form straight into one with a higher multiplier gives back 30% of maximum health, at most once every five minutes for each form.

The easiest way to give out a form is a quest, with `"forms": ["myaddon:my_form"]` under its rewards. To try it yourself, use `/dbs learn forms myaddon:my_form`.

From your own code, call `PlayerForms.grant(player, MY_FORM)` on the server, which also tells the player, or `PlayerForms.unlock(player, MY_FORM)` on the server thread after the player has created a character and met your progression requirements. The unlock is saved and joins the player's wheel if there is room. The wheel holds eight, and players choose which on the Forms tab of their profile. Keep the eligibility check free of side effects because it also runs during charging and while the form is active. Charge, status messages, Ki, mastery, and damage then use the shared system automatically.
