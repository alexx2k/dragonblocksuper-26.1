package com.alex2k.dragonblocksuper.client.character;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

/** A character's shape, actions and texture. */
record CharacterModel(CharacterMesh mesh, Map<String, CharacterClip> clips, Identifier texture) {
    static CharacterModel load(String name) {
        var resources = Minecraft.getInstance().getResourceManager();
        try (var mesh = resources.open(id("models/entity/character/" + name + ".mesh"));
                var clips = resources.openAsReader(id("models/entity/character/" + name + "_clips.json"))) {
            var shape = CharacterMesh.read(mesh);
            return new CharacterModel(shape, CharacterClip.readAll(shape, JsonParser.parseReader(clips).getAsJsonObject()),
                    id("textures/entity/character/" + name + ".png"));
        } catch (IOException | RuntimeException exception) {
            DragonBlockSuper.LOGGER.error("Couldn't read character model {}", name, exception);
            return null;
        }
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, path);
    }
}
