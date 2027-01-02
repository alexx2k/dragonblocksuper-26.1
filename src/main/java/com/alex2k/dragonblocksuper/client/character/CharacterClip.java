package com.alex2k.dragonblocksuper.client.character;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * An action such as a punch: poses at certain ticks with smooth curves between them. A part a key leaves out belongs to
 * the walk and idle animation at that moment, so every part also has a weight that fades in and out.
 */
final class CharacterClip {
    /** Rotation in degrees, offset in blocks, then the weight. */
    private static final int CHANNELS = 7;
    private static final int WEIGHT = 6;
    private static final Set<String> AIRBORNE = Set.of("jump_kick", "double_kick", "flung", "fly");
    private static final Set<String> WHOLE_BODY = Set.of("down", "asleep", "spin", "cross_dive", "tail_swipe");

    final float length;
    /** Whoever holds a staff lets go of it for this. */
    final boolean needsBothHands;
    /** Also moves the legs of someone who is travelling, as in a leap or a fall. */
    final boolean wholeBody;
    /** Off the ground: how high is up to the entity, so the feet are not set down. */
    final boolean airborne;
    private final float[] ticks;
    private final Track[] tracks;

    /** Values and slopes at every key, {@link #CHANNELS} per key. Values are already multiplied by the weight. */
    private record Track(int part, float[] values, float[] slopes) {}

    CharacterClip(CharacterMesh mesh, JsonArray keys, boolean needsBothHands, boolean wholeBody, boolean airborne) {
        this.needsBothHands = needsBothHands;
        this.wholeBody = wholeBody;
        this.airborne = airborne;
        ticks = new float[keys.size()];
        var names = new TreeSet<String>();
        for (int k = 0; k < ticks.length; k++) {
            JsonObject key = keys.get(k).getAsJsonObject();
            ticks[k] = key.get("tick").getAsFloat();
            names.addAll(key.getAsJsonObject("pose").keySet());
        }
        length = ticks[ticks.length - 1];
        tracks = names.stream().filter(name -> mesh.find(name) >= 0).map(name -> {
            var values = new float[ticks.length * CHANNELS];
            for (int k = 0; k < ticks.length; k++) {
                JsonElement pose = keys.get(k).getAsJsonObject().getAsJsonObject("pose").get(name);
                if (pose != null) {
                    for (int c = 0; c < pose.getAsJsonArray().size(); c++) {
                        values[k * CHANNELS + c] = pose.getAsJsonArray().get(c).getAsFloat();
                    }
                    values[k * CHANNELS + WEIGHT] = 1;
                }
            }
            return new Track(mesh.find(name), values, slopes(values));
        }).toArray(Track[]::new);
    }

    static Map<String, CharacterClip> readAll(CharacterMesh mesh, JsonObject json) {
        var clips = new HashMap<String, CharacterClip>();
        for (var entry : json.entrySet()) {
            String name = entry.getKey();
            boolean needsBothHands = name.startsWith("kamehameha") || name.startsWith("show_") || name.equals("power_up");
            clips.put(name, new CharacterClip(mesh, entry.getValue().getAsJsonArray(), needsBothHands,
                    WHOLE_BODY.contains(name) || AIRBORNE.contains(name), AIRBORNE.contains(name)));
        }
        return Map.copyOf(clips);
    }

    /** Monotone cubic slopes: the curve rounds off every key but never swings past a pose. */
    private float[] slopes(float[] values) {
        var slopes = new float[values.length];
        for (int k = 1; k < ticks.length - 1; k++) {
            float before = ticks[k] - ticks[k - 1];
            float after = ticks[k + 1] - ticks[k];
            for (int c = 0; c < CHANNELS; c++) {
                int at = k * CHANNELS + c;
                float in = (values[at] - values[at - CHANNELS]) / before;
                float out = (values[at + CHANNELS] - values[at]) / after;
                if (in * out > 0) {
                    float a = 2 * after + before;
                    float b = after + 2 * before;
                    slopes[at] = (a + b) / (a / in + b / out);
                }
            }
        }
        return slopes;
    }

    /** @param legs how much of the clip's leg movement to use. Walking legs keep walking. */
    void apply(CharacterPose pose, float tick, float strength, float legs) {
        if (tick <= 0 || tick >= length) {
            return;
        }
        int k = 0;
        while (tick > ticks[k + 1]) {
            k++;
        }
        float span = ticks[k + 1] - ticks[k];
        float t = (tick - ticks[k]) / span;
        float t2 = t * t;
        float t3 = t2 * t;
        float fromValue = 2 * t3 - 3 * t2 + 1;
        float fromSlope = (t3 - 2 * t2 + t) * span;
        float toSlope = (t3 - t2) * span;
        var sample = new float[CHANNELS];
        for (var track : tracks) {
            for (int c = 0; c < CHANNELS; c++) {
                int a = k * CHANNELS + c;
                int b = a + CHANNELS;
                sample[c] = track.values[a] * fromValue + track.values[b] * (1 - fromValue)
                        + track.slopes[a] * fromSlope + track.slopes[b] * toSlope;
            }
            float share = strength * (pose.isLeg(track.part) ? legs : 1);
            pose.blend(track.part, sample, share, sample[WEIGHT] * share);
        }
    }
}
