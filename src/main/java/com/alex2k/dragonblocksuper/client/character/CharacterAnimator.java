package com.alex2k.dragonblocksuper.client.character;

import org.joml.Vector3f;

/**
 * Works out a character's pose: idle, walk and run first, then an action on top, then hair, tails and the like, then
 * where it looks. Last it puts the lowest foot on the ground. Forward is a negative turn around X for arms and legs.
 * Nothing here needs a running game, so frames can be checked outside it.
 */
final class CharacterAnimator {
    /** What the character is doing right now. Angles are in degrees and times in ticks. */
    static final class Input {
        float age;
        float walkPosition;
        /** 0 standing, about 0.4 walking, 1 fast. */
        float walkSpeed;
        float headYaw;
        float headPitch;
        /** How quickly the body is turning, in degrees a tick. */
        float turning;
        /** 0 on the ground, 1 in the air. */
        float air;
        /** 1 right after a hit, falling to 0. */
        float hurt;
        boolean sitting;
        Playing playing;
        /** An action that was cut short, on its way out. */
        Playing fading;
        /** The other body, while growing into it or out of it. */
        CharacterMesh growInto;
        float growth;
    }

    record Playing(CharacterClip clip, float tick, float strength) {
        /** Rises and falls with the clip's ends. */
        float presence() {
            return strength * Math.clamp(Math.min(tick, clip.length - tick) / 4, 0.0F, 1.0F);
        }
    }

    private static final float PI = (float) Math.PI;
    private static final float DEFAULT_LEG_SWING = 40;

    private final CharacterMesh mesh;
    private final CharacterPose pose;
    private final Input in;

    private CharacterAnimator(CharacterMesh mesh, Input in) {
        this.mesh = mesh;
        this.in = in;
        pose = new CharacterPose(mesh);
    }

    static CharacterPose pose(CharacterMesh mesh, Input in) {
        var animator = new CharacterAnimator(mesh, in);
        if (mesh.find("left_thigh") >= 0) {
            animator.person();
        } else if (mesh.find("left_hind_thigh") >= 0) {
            animator.beast();
        } else if (mesh.find("cloud") >= 0) {
            animator.cloud();
        } else if (mesh.find("pin") >= 0) {
            animator.scissors();
        } else if (mesh.parts.length == 1) {
            animator.thing();
        } else if (mesh.find("jaw") >= 0 && mesh.find("tail") >= 0) {
            animator.fish();
        } else if (mesh.find("mane") >= 0 && mesh.find("body_01") >= 0) {
            animator.dragon();
        } else {
            animator.floating();
        }
        return animator.pose;
    }

    private void person() {
        boolean heavy = mesh.find("left_foot") >= 0;
        int hips = mesh.find("hips");
        float hipHeight = mesh.parts[hips].pivot().y;
        float whole = Math.max(whole(in.playing, false), whole(in.fading, false));
        float walk = in.sitting ? 0 : smooth(in.walkSpeed / 0.35F) * (1 - whole);
        float run = heavy || in.sitting ? 0 : smooth((in.walkSpeed - 0.55F) / 0.4F) * (1 - whole);

        // The longest stride the joint allows sets how fast the legs turn over, so the feet do not slide.
        float reach = mesh.parts[mesh.find("left_thigh")].limits()[0];
        float runSwing = reach <= -180 ? DEFAULT_LEG_SWING : -reach;
        float forward = lerp(run, runSwing * 0.62F, runSwing) * walk;
        float back = lerp(run, runSwing * 0.5F, runSwing * 0.68F) * walk;
        float cycle = Math.max(0.6F, 4 * hipHeight * (float) Math.sin(Math.toRadians(runSwing * 0.62F)));
        float phase = in.walkPosition / 4 / cycle * 2 * PI;

        idle(heavy, 1 - walk);
        float stride = cos(phase);
        float twist = lerp(run, heavy ? 7 : 5, 10) * walk * stride;
        float lean = lerp(run, heavy ? 5 : 2, 10) * walk;
        pose.turn(hips, 0, -twist * 0.35F, sin(phase) * lerp(run, 1.5F, 1) * walk);
        pose.turn("chest", lean, twist * 1.35F, -sin(phase) * lerp(run, 2, 1.5F) * walk);
        pose.turn("head", -lean * 0.7F, -twist, sin(phase) * 0.5F * walk);
        for (int side = -1; side <= 1; side += 2) {
            leg(side, phase + (side > 0 ? 0 : PI), forward, back, walk, run, heavy);
            arm(side, phase, walk, run, heavy);
        }
        air();
        if (in.sitting) {
            sit(hips);
        }
        flinch();
        float legs = in.sitting ? 0 : 1 - walk;
        act(legs);
        trailing(phase, walk, run);
        look();
        growTowards();
        // A leap reaches farther than a stride, and a stride is what the thighs' limits are for.
        pose.limit(whole > 0.05F);
        int staff = mesh.find("staff");
        if (staff >= 0) {
            boolean needsHands = in.playing != null && in.playing.clip.needsBothHands
                    || in.fading != null && in.fading.clip.needsBothHands;
            pose.keepUpright(staff, needsHands ? smooth(pose.held(mesh.find("right_arm")) * 1.4F) : 0,
                    in.growInto == null ? 0 : smooth(Math.min(1, in.growth * 4)));
        }
        if (!in.sitting) {
            // Between steps a runner leaves the ground for a moment.
            float hop = run * hipHeight * 0.1F * stride * stride;
            // A clip's own lift is measured along with the feet, so it is added back.
            float down = 1 - Math.max(whole(in.playing, true), whole(in.fading, true));
            pose.move(hips, 0, hop + (pose.lift(hips) - pose.lowestSole()) * down, 0);
        }
    }

    private static float whole(Playing playing, boolean airborne) {
        return playing == null || !(airborne ? playing.clip.airborne : playing.clip.wholeBody) ? 0 : playing.presence();
    }

    /** A stone. Moving, it rolls. */
    private void thing() {
        pose.turn(0, (float) Math.toDegrees(in.walkPosition / 4 / (mesh.height * 0.5F)), 0, 0);
        act(1);
    }

    /** A shark: the tail drives it, and the body answers the other way. */
    private void fish() {
        int body = mesh.find("body");
        float speed = smooth(in.walkSpeed / 0.6F);
        float beat = in.age * (0.16F + 0.1F * speed);
        pose.turn(body, in.headPitch * 0.6F, -sin(beat) * (3 + 3 * speed), Math.clamp(in.turning * 2, -18, 18));
        pose.turn("tail", 0, sin(beat - 0.7F) * (12 + 12 * speed), 0);
        pose.turn("jaw", 3 + 2 * sin(in.age * 0.05F), 0, 0);
        act(1);
        pose.limit(false);
    }

    /** Dinosaurs. Two or four legs, each with a knee in front and an ankle that sits high behind the foot. */
    private void beast() {
        int body = mesh.find("body");
        boolean four = mesh.find("left_front_thigh") >= 0;
        float hipHeight = mesh.parts[mesh.find("left_hind_thigh")].pivot().y;
        float walk = smooth(in.walkSpeed / 0.35F);
        float run = smooth((in.walkSpeed - 0.55F) / 0.45F);
        float swing = lerp(run, four ? 20 : 25, four ? 27 : 38) * walk;
        float cycle = Math.max(0.6F, 4 * hipHeight * sin((float) Math.toRadians(lerp(run, 24, 34))));
        float phase = in.walkPosition / 4 / cycle * 2 * PI;
        float slow = Math.min(1, 1.2F / (float) Math.sqrt(mesh.height));
        float breath = sin(in.age * 0.085F * slow);
        float still = 1 - walk;

        pose.stretch(body, 1 + 0.012F * breath, 1 + 0.006F * breath, 1);
        pose.turn(body, sin(phase * 2) * 1.2F * walk, 0, four ? sin(phase) * walk : sin(phase) * 2.2F * walk);
        pose.turn("chest", 0.6F * breath + run * 3, -sin(phase) * 2 * walk, 0);
        // The head stays steady over the steps: the neck gives what the body takes.
        pose.turn("neck", breath * 1.1F - sin(phase * 2 - 0.5F) * 3.2F * walk + run * (four ? 4 : 9), sin(in.age * 0.023F) * 3 * still, 0);
        pose.turn("head", -breath * 0.8F + sin(phase * 2 - 0.5F) * 2.2F * walk - run * (four ? 4 : 10), sin(in.age * 0.029F) * 3 * still,
                sin(in.age * 0.037F) * 1.5F * still);
        pose.turn("jaw", 2 + 2 * breath + run * 5, 0, 0);
        for (int side = -1; side <= 1; side += 2) {
            float hind = phase + (side > 0 ? 0 : PI);
            hoof(side, "hind_", hind, swing, walk, run);
            if (four) {
                // At a walk each front foot follows the hind one on its side, at a run opposite feet pair up.
                hoof(side, "front_", hind + lerp(run, PI * 0.5F, PI), swing, walk, run);
            }
            pose.turn(side(side, "arm"), sin(in.age * 0.07F * slow + side) * 3 - sin(hind) * 7 * walk + run * 10, 0, side * 2);
            pose.turn(side(side, "forearm"), -4 - sin(in.age * 0.07F * slow + side - 0.7F) * 4 - run * 14, 0, 0);
        }
        float up = in.air * (1 - (in.playing == null ? 0 : in.playing.presence()));
        for (int side = -1; side <= 1 && up > 0; side += 2) {
            pose.turn(side(side, "hind_thigh"), -14 * up, 0, 0);
            pose.turn(side(side, "hind_shin"), 18 * up, 0, 0);
            pose.turn(side(side, "hind_foot"), 12 * up, 0, 0);
        }
        if (in.hurt > 0) {
            float jolt = sin(PI * (float) Math.sqrt(1 - in.hurt)) * Math.min(1, 2.2F / mesh.height);
            pose.turn("neck", -14 * jolt, 8 * jolt, 0);
            pose.turn("head", 9 * jolt, -6 * jolt, 5 * jolt);
            pose.turn("jaw", 12 * jolt, 0, 0);
        }
        act(still);
        tail(phase, walk, 0, Math.clamp(in.turning * 2.4F, -24, 24));
        float free = 1 - 0.7F * pose.held(mesh.find("neck"));
        float yaw = Math.clamp(in.headYaw, -70, 70) * free;
        float pitch = Math.clamp(in.headPitch, -30, 35) * free;
        pose.turn("neck", pitch * 0.4F, -yaw * 0.4F, 0);
        pose.turn("head", pitch * 0.5F, -yaw * 0.45F, 0);
        pose.limit(false);
        float hop = four ? 0 : run * hipHeight * 0.08F * cos(phase) * cos(phase);
        pose.move(body, 0, hop - pose.lowestSole() + pose.lift(body), 0);
    }

    /** One leg of a beast. Phase as in {@link #leg}. */
    private void hoof(int side, String pair, float phase, float swing, float walk, float run) {
        float thigh = -swing * 0.12F - swing * cos(phase);
        float lift = (float) Math.pow(Math.max(0, -sin(phase + 0.35F)), 1.2);
        float bend = lift * swing * 1.35F + 3 * walk;
        pose.turn(side(side, pair + "thigh"), thigh - lift * swing * 0.35F, 0, 0);
        pose.turn(side(side, pair + "shin"), bend, 0, 0);
        // Flat while it carries weight, toes hanging while it swings, and a push off the toes in between.
        float push = Math.max(0, -cos(phase + 0.3F)) * lerp(run, 12, 20) * walk;
        pose.turn(side(side, pair + "foot"), -(thigh - lift * swing * 0.35F + bend) + push + lift * swing * 0.7F, 0, 0);
    }

    /** @param legs how much an action may use the legs */
    private void act(float legs) {
        if (in.fading != null) {
            in.fading.clip.apply(pose, in.fading.tick, in.fading.strength, legs);
        }
        if (in.playing != null) {
            in.playing.clip.apply(pose, in.playing.tick, in.playing.strength, legs);
        }
    }

    private void idle(boolean heavy, float still) {
        float slow = heavy ? 0.6F : 1;
        float breath = sin(in.age * 0.09F * slow);
        float strength = heavy ? 1.6F : 1;
        int chest = mesh.find("chest");
        pose.stretch(chest, 1 + 0.006F * strength * breath, 1, 1 + 0.012F * strength * breath);
        pose.turn(chest, -0.7F * strength * breath, sin(in.age * 0.031F) * 1.2F * still, 0);
        pose.turn("head", 0.7F * strength * breath, sin(in.age * 0.027F) * 2 * still, sin(in.age * 0.043F) * still);
        for (int side = -1; side <= 1; side += 2) {
            pose.turn(side(side, "arm"), sin(in.age * 0.067F * slow + side) * 1.6F, 0,
                    side * (2.2F + breath * 0.9F));
            pose.turn(side(side, "forearm"), -6 - sin(in.age * 0.067F * slow + side - 0.7F) * 2, 0, 0);
            pose.turn(side(side, "fingers"), 0, 0, side * (4 + 4 * sin(in.age * 0.05F + side)));
            pose.turn(side(side, "pincer_front"), -4 - 4 * sin(in.age * 0.08F + side), 0, 0);
            pose.turn(side(side, "pincer_back"), 4 + 4 * sin(in.age * 0.08F + side), 0, 0);
        }
        pose.turn("jaw", 1.5F + 1.5F * breath, 0, 0);
    }

    /** Phase 0 is the foot landing in front, half a turn later it pushes off behind and swings forward again. */
    private void leg(int side, float phase, float forward, float back, float walk, float run, boolean heavy) {
        float thigh = -(forward - back) / 2 - (forward + back) / 2 * cos(phase);
        float walkBend = (float) Math.pow(Math.max(0, -sin(phase + 0.45F)), 1.3) * forward * (heavy ? 2 : 1.75F)
                + Math.max(0, sin(phase)) * forward * 0.25F;
        float runBend = (0.5F - 0.5F * sin(phase + 0.15F)) * forward * 1.8F;
        float bend = lerp(run, walkBend, runBend) + 4 * walk;
        pose.turn(side(side, "thigh"), thigh, 0, 0);
        pose.turn(side(side, "shin"), bend, 0, 0);
        // A separate foot stays level while it carries weight and points down as it leaves the ground.
        float push = Math.max(0, -cos(phase + 0.35F)) * 16 * walk;
        float raise = Math.max(0, cos(phase + 0.5F)) * 7 * walk;
        pose.turn(side(side, "foot"), -(thigh + bend) + push - raise, 0, 0);
    }

    private void arm(int side, float phase, float walk, float run, boolean heavy) {
        boolean carrying = side < 0 && (mesh.find("staff") >= 0 || mesh.find("sword") >= 0);
        float swing = lerp(run, heavy ? 20 : 25, 43) * walk * (carrying ? 0.65F : 1);
        // Slightly behind the legs, and the forearm behind the upper arm, so the swing rolls down the arm.
        float upper = side * cos(phase - 0.2F);
        float lower = side * cos(phase - 0.65F);
        pose.turn(side(side, "arm"), upper * swing, 0, side * lerp(run, 1, 4) * walk);
        pose.turn(side(side, "forearm"), walk * lerp(run, -8 - Math.max(0, -lower) * 14, carrying ? -28 : -70 + lower * 10), 0, 0);
    }

    private void air() {
        float up = in.air * (1 - (in.playing == null ? 0 : in.playing.presence()));
        if (up <= 0) {
            return;
        }
        for (int side = -1; side <= 1; side += 2) {
            pose.turn(side(side, "arm"), -10 * up, 0, side * 28 * up);
            pose.turn(side(side, "forearm"), -24 * up, 0, 0);
            pose.turn(side(side, "thigh"), (side > 0 ? -26 : -8) * up, 0, 0);
            pose.turn(side(side, "shin"), (side > 0 ? 40 : 26) * up, 0, 0);
        }
        pose.turn("chest", 5 * up, 0, 0);
    }

    private void sit(int hips) {
        for (int side = -1; side <= 1; side += 2) {
            pose.turn(side(side, "thigh"), -80, 0, side * 7);
            pose.turn(side(side, "shin"), 74, 0, 0);
            pose.turn(side(side, "arm"), -24, 0, side * 2);
            pose.turn(side(side, "forearm"), -20, 0, 0);
        }
        int thigh = mesh.find("left_thigh");
        pose.move(hips, 0, mesh.parts[thigh].size().z * 0.5F - mesh.parts[hips].pivot().y, 0);
    }

    private void flinch() {
        if (in.hurt <= 0) {
            return;
        }
        float jolt = sin(PI * (float) Math.sqrt(1 - in.hurt));
        pose.turn("chest", -13 * jolt, 5 * jolt, 0);
        pose.turn("head", 12 * jolt, -5 * jolt, 4 * jolt);
        for (int side = -1; side <= 1; side += 2) {
            pose.turn(side(side, "arm"), -14 * jolt, 0, side * 12 * jolt);
            pose.turn(side(side, "forearm"), -26 * jolt, 0, 0);
        }
    }

    /** Hair, capes, tails and ears follow the body a moment later. */
    private void trailing(float phase, float walk, float run) {
        float wind = walk * lerp(run, 6, 24);
        float bounce = sin(phase * 2 - 0.9F) * lerp(run, 2.5F, 5) * walk;
        float sway = Math.clamp(in.turning * 1.6F, -18, 18);
        float drift = sin(in.age * 0.055F);
        // Hair hangs, so it swings the other way when the head tips.
        float tip = Math.clamp(in.headPitch, -40, 40) + pose.angle(mesh.find("head"), 0);
        float hang = tip < 0 ? -tip * 0.8F : -tip * 0.3F;
        for (String hair : new String[] {"braid", "hair_back", "mane", "cloth_end", "band_ends"}) {
            float share = 1 - pose.held(mesh.find(hair));
            pose.turn(hair, Math.max(0, 1.5F + drift + wind + bounce + hang) * share, 0,
                    (sway + drift * 1.2F) * share);
        }
        pose.turn("cape", 3 + drift * 1.5F + wind * 1.2F + bounce, 0, sway * 0.5F);
        pose.turn("cape_lower", drift * 2 + wind * 0.8F + sin(phase * 2 - 1.8F) * 5 * walk, 0, sway * 0.4F);
        pose.turn("beard", -bounce * 0.8F + drift * 0.8F, 0, sway * 0.4F);
        for (int side = -1; side <= 1; side += 2) {
            // Giran's wings open a little with every breath, and more at a run.
            float free = 1 - pose.held(mesh.find(side(side, "wing")));
            pose.turn(side(side, "wing"), 0, side * (4 + drift * 3 + wind * 0.5F) * free, side * (bounce - drift * 2) * free);
            pose.turn(side(side, "wing_tip"), 0, side * (3 + sin(in.age * 0.055F - 0.8F) * 4) * free, 0);
        }
        boolean floppy = mesh.find("tail") >= 0;
        float twitch = twitch(in.age);
        for (int side = -1; side <= 1; side += 2) {
            float ear = floppy ? run * 18 + bounce * 1.6F * side * side : 0;
            pose.turn(side(side, "ear"), 0, 0, side * (ear + twitch * (side > 0 ? 9 : 5)));
        }
        pose.turn("tail", 0, 0, sin(in.age * 0.2F) * 8 + bounce * 2);
        tail(phase, walk, run, sway);
    }

    private void tail(float phase, float walk, float run, float sway) {
        int count = 0;
        while (mesh.find("tail_" + (count + 1)) >= 0) {
            count++;
        }
        float speed = count > 6 ? 0.045F : 0.085F;
        for (int i = 1; i <= count; i++) {
            int part = mesh.find("tail_" + i);
            float share = 1 - pose.held(part);
            float along = (float) i / count;
            float swing = sin(in.age * speed - i * 0.75F) * (3 + 6 * along)
                    + sin(phase - i * 0.6F) * 7 * walk - sway * 0.45F;
            float curl = sin(in.age * speed * 0.7F - i * 0.6F) * 4 * along + run * 9 * (1 - along * 0.5F);
            // The tail bends in the direction it points, so its lift has to turn around its own side axis.
            Vector3f along3 = direction(part, "tail_" + (i + 1), "tail_" + (i - 1));
            pose.turn(part, curl * -along3.z * share, swing * share, curl * along3.x * share);
        }
    }

    /** The flat direction from this part to the next, or from the one before if it is the last. */
    private Vector3f direction(int part, String next, String before) {
        int to = mesh.find(next);
        var out = to >= 0 ? new Vector3f(mesh.parts[to].pivot()).sub(mesh.parts[part].pivot())
                : mesh.find(before) >= 0
                        ? new Vector3f(mesh.parts[part].pivot()).sub(mesh.parts[mesh.find(before)].pivot())
                        : new Vector3f(0, 0, -1);
        out.y = 0;
        return out.lengthSquared() < 1.0E-6F ? out.set(0, 0, -1) : out.normalize();
    }

    /** Eyes lead: the head does most of a turn and the chest a little of it. */
    private void look() {
        int head = mesh.find("head");
        float free = 1 - 0.75F * pose.held(head);
        float yaw = Math.clamp(in.headYaw, -70, 70) * free;
        boolean twists = mesh.find("chest") >= 0 && !in.sitting;
        pose.turn("chest", 0, twists ? -yaw * 0.18F : 0, 0);
        pose.turn(head, Math.clamp(in.headPitch, -38, 30) * free, twists ? -yaw * 0.82F : -yaw, 0);
    }

    /** Moves the joints toward another body's and stretches the parts to match. */
    private void growTowards() {
        if (in.growInto == null || in.growth <= 0) {
            return;
        }
        for (int i = 0; i < mesh.parts.length; i++) {
            var part = mesh.parts[i];
            int other = in.growInto.find(part.name());
            if (other < 0) {
                continue;
            }
            var goal = in.growInto.parts[other];
            var step = new Vector3f(goal.pivot()).sub(part.pivot());
            int parent = part.parent() < 0 ? -1 : in.growInto.find(mesh.parts[part.parent()].name());
            if (parent >= 0) {
                step.sub(new Vector3f(in.growInto.parts[parent].pivot()).sub(mesh.parts[part.parent()].pivot()));
            }
            if (part.parent() >= 0) {
                pose.move(i, step.x * in.growth, step.y * in.growth, step.z * in.growth);
            }
            pose.stretch(i, stretch(goal.size().x, part.size().x), stretch(goal.size().y, part.size().y),
                    stretch(goal.size().z, part.size().z));
        }
    }

    private float stretch(float goal, float own) {
        return own < 1.0E-4F ? 1 : 1 + (goal / own - 1) * in.growth;
    }

    /** The Nimbus: bobs, leans into turns, and its trail follows late. */
    private void cloud() {
        int cloud = mesh.find("cloud");
        float speed = smooth(in.walkSpeed);
        pose.move(cloud, 0, 0.06F + sin(in.age * 0.08F) * 0.04F, 0);
        pose.turn(cloud, sin(in.age * 0.08F + 1) * 1.5F + speed * 4, 0,
                sin(in.age * 0.057F) * 1.5F + Math.clamp(in.turning * 2, -16, 16));
        for (int i = 1; i <= 4; i++) {
            pose.turn("tail_" + i, sin(in.age * 0.08F - i * 0.8F) * 4,
                    sin(in.age * 0.062F - i * 0.8F) * 5 - Math.clamp(in.turning * 1.6F, -12, 12), 0);
        }
    }

    /** Puar in the air: legs dangle, and the faster the flight the flatter the body. */
    private void floating() {
        int body = mesh.find("body");
        float speed = smooth(in.walkSpeed / 0.8F);
        float bob = in.age * 0.11F;
        pose.move(body, 0, 0.12F + sin(bob) * 0.05F, 0);
        pose.turn(body, 4 + speed * 28 + sin(bob + 1) * 2, 0, Math.clamp(in.turning * 1.5F, -14, 14));
        pose.turn("head", -4 - speed * 22 - sin(bob + 0.6F) * 2, 0, sin(in.age * 0.043F) * 2);
        float twitch = twitch(in.age);
        for (int side = -1; side <= 1; side += 2) {
            pose.turn(side(side, "arm"), -8 + speed * 46 + sin(bob - 0.5F + side) * 5, 0,
                    side * (16 + sin(bob - 0.8F) * 7));
            pose.turn(side(side, "leg"), 18 + speed * 24 + sin(bob - 1.1F + side * 0.5F) * 9, 0, side * 5);
            pose.turn(side(side, "ear"), -speed * 26, 0, -side * twitch * (side > 0 ? 12 : 6));
        }
        act(1);
        tail(0, 0, speed * 0.4F, Math.clamp(in.turning * 1.6F, -18, 18));
        look();
    }

    private void scissors() {
        int pin = mesh.find("pin");
        pose.move(pin, 0, 0.24F + sin(in.age * 0.11F) * 0.05F, 0);
        pose.turn(pin, sin(in.age * 0.09F) * 3 + Math.clamp(in.headPitch, -30, 30) * 0.5F,
                -Math.clamp(in.headYaw, -60, 60), sin(in.age * 0.06F) * 4);
        float open = 3 + sin(in.age * 0.14F) * 4;
        pose.turn("left_blade", 0, 0, -open);
        pose.turn("right_blade", 0, 0, open);
        act(1);
        tail(0, 0, 0, 0);
    }

    /** Shenron: everything hangs from the head, and a slow wave runs down the body. */
    private void dragon() {
        int head = mesh.find("head");
        pose.move(head, 0, sin(in.age * 0.03F) * 0.25F, 0);
        pose.turn(head, sin(in.age * 0.03F + 0.8F) * 1.5F, sin(in.age * 0.021F) * 2, sin(in.age * 0.026F) * 1.2F);
        pose.turn("jaw", 3 + sin(in.age * 0.045F) * 2, 0, 0);
        pose.turn("mane", sin(in.age * 0.09F) * 1.5F, sin(in.age * 0.07F) * 1.5F, 0);
        for (int side = -1; side <= 1; side += 2) {
            for (int i = 1; i <= 3; i++) {
                pose.turn(side(side, "whisker_" + i), sin(in.age * 0.06F - i * 0.9F + side) * 5,
                        sin(in.age * 0.05F - i * 0.9F) * 6, sin(in.age * 0.043F - i * 0.9F + side) * 4);
            }
            for (String limb : new String[] {"arm", "leg"}) {
                pose.turn(side(side, limb), sin(in.age * 0.035F + side) * 5, 0, side * sin(in.age * 0.04F) * 4);
                pose.turn(side(side, limb + "_lower"), sin(in.age * 0.035F + side - 0.8F) * 5, 0, 0);
                pose.turn(side(side, limb + "_claw"), sin(in.age * 0.035F + side - 1.6F) * 7, 0, 0);
            }
        }
        act(1);
        float yaw = Math.clamp(in.headYaw, -40, 40);
        float pitch = Math.clamp(in.headPitch, -14, 22);
        pose.turn(head, pitch, -yaw, 0);
        // The neck takes the head's turn back over several links, so only the front of the body follows.
        float[] back = {pose.angle(head, 0), pose.angle(head, 1), pose.angle(head, 2)};
        int neck = 8;
        for (int i = 1; mesh.find(link(i)) >= 0; i++) {
            int part = mesh.find(link(i));
            if (i <= neck) {
                pose.turn(part, -back[0] / neck, -back[1] / neck, -back[2] / neck);
            }
            float grow = Math.min(1, i / 6F);
            float side = sin(in.age * 0.05F - i * 0.42F) * 2.1F * grow;
            float up = sin(in.age * 0.037F - i * 0.36F) * 1.1F * grow;
            Vector3f along = direction(part, link(i + 1), link(i - 1));
            pose.turn(part, up * -along.z, side, up * along.x);
        }
    }

    private static String link(int i) {
        return i < 10 ? "body_0" + i : "body_" + i;
    }

    /** A quick flick every few seconds. */
    private static float twitch(float age) {
        float t = age % 97;
        return t < 8 ? sin(t / 8 * PI * 2) * (1 - t / 8) : 0;
    }

    private static String side(int side, String part) {
        return (side > 0 ? "left_" : "right_") + part;
    }

    private static float smooth(float t) {
        float x = Math.clamp(t, 0.0F, 1.0F);
        return x * x * (3 - 2 * x);
    }

    private static float lerp(float t, float from, float to) {
        return from + (to - from) * t;
    }

    private static float sin(float angle) {
        return (float) Math.sin(angle);
    }

    private static float cos(float angle) {
        return (float) Math.cos(angle);
    }
}
