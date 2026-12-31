# Adding a transformation

Add Dragon Block Super as a dependency on both client and server. In your addon's common mod constructor, call `PlayerForms.register` with a `PlayerForm` from `com.alex2k.dragonblocksuper.player.form`. Use the same registration and namespaced ID on both sides.

```java
public static final Identifier MY_FORM =
        Identifier.fromNamespaceAndPath("myaddon", "my_form");

// In the addon mod constructor:
PlayerForms.register(new PlayerForm(
        MY_FORM, "form.myaddon.my_form",
        80, 600,                       // Initial charge ticks and mastery seconds
        0.10F, 0.03F, 0.01F,           // Activation, initial drain and mastered drain as fractions of max Ki
        1.25F, 0x9AD8FF,              // Damage multiplier and aura RGB
        null, 0xFFFFFF,                // Optional hair mesh identifier and hair RGB
        player -> true                 // Additional server-side eligibility check
));
```

Add the form's name to your language files. For custom hair, pass the full resource ID in your namespace, such as `myaddon:models/entity/player/my_form.mesh`. The mesh format is a big-endian triangle count followed by three XYZ float triplets per triangle in player head coordinates. A null mesh uses the character's normal hair. To follow the player's own hair style, add a version for each style in a folder named after the mesh, such as `myaddon:models/entity/player/my_form/vegeta.mesh`. Styles without one use the general mesh. Wind triangles counter-clockwise seen from outside. The hair colour is one RGB value; shadows and highlights are derived from it, so meshes carry no colour.

To change the eyes of drawn faces while transformed, put their RGB between the hair colour and the eligibility check. Without it they keep their own colour.

On the server, call `PlayerForms.unlock(player, MY_FORM)` on the server thread after the player has created a character and met your progression requirements. The unlock is saved and synced to the wheel. Keep the eligibility check free of side effects because it also runs during charging and while the form is active. Charge, status messages, Ki, mastery, and damage then use the shared system automatically.
