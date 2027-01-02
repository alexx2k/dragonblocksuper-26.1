package com.alex2k.dragonblocksuper.story.encounter;

import com.alex2k.dragonblocksuper.ModSounds;
import com.alex2k.dragonblocksuper.entity.character.CharacterKind;
import com.alex2k.dragonblocksuper.story.entity.StoryNpc;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.phys.Vec3;

/** The scenes of Chapter 2, in ticks. What is said comes from docs/STORY_CHAPTER_2.md, one line for each {@code say}. */
final class ChapterTwoScenes {
    private static final DustParticleOptions STENCH = new DustParticleOptions(0x9DB83A, 1.8F);
    private static final String GI = "child_goku_training";
    private static final String GI_TAIL = "child_goku_training_tail";
    private static final String MONK = "kid_krillin_monk";
    /** The ring is two blocks high. */
    private static final double GROUND = -2;

    private ChapterTwoScenes() {
    }

    static void register() {
        scene("krillin_arrives", ChapterTwoScenes::krillinArrives);
        scene("pufferfish", ChapterTwoScenes::pufferfish);
        scene("match_bacterian", ChapterTwoScenes::bacterian);
        scene("match_yamcha", ChapterTwoScenes::yamcha);
        scene("match_giran", ChapterTwoScenes::giran);
        scene("match_afterimage", ChapterTwoScenes::afterimage);
        scene("final_first", ChapterTwoScenes::finalFirst);
        scene("final_moon", ChapterTwoScenes::finalMoon);
        scene("dinner", ChapterTwoScenes::dinner);
    }

    private static void scene(String name, Consumer<StoryScene> script) {
        Encounters.register(ChapterFights.id(name), new Encounters.Type(0,
                (level, site, middle) -> new StoryScene(level, site, middle, name, script), true));
    }

    private static void krillinArrives(StoryScene s) {
        var goku = s.enter(CharacterKind.CHILD_GOKU, "child_goku_no_tail", s.ground(2, 3), s.spot(0, 0, 8));
        var krillin = s.enter(CharacterKind.KID_KRILLIN, MONK, s.ground(0, 12), s.spot(0, 0, 0));
        s.say(10);
        s.at(40, () -> s.walk(krillin, s.ground(0, 6), 55));
        s.play(100, krillin, "bow");
        s.say(95);
        s.at(140, () -> s.walk(goku, s.ground(1, 4.6), 14));
        s.at(156, () -> Staged.face(goku, krillin.position()));
        s.say(185);
        s.play(190, goku, "hop_back");
        s.at(200, () -> Staged.face(krillin, goku.position()));
        s.play(275, krillin, "surprised");
        s.say(275);
        s.until(360);
    }

    private static void pufferfish(StoryScene s) {
        Vec3 fire = s.spot(5, 0, -3);
        var launch = s.enter(CharacterKind.LAUNCH, "launch_blue", s.ground(-4, -2), fire);
        var krillin = s.enter(CharacterKind.KID_KRILLIN, "kid_krillin_gi", s.ground(3, -2), fire);
        var roshi = s.enter(CharacterKind.MASTER_ROSHI, "teacher", s.ground(5, -1), fire);
        var goku = s.enter(CharacterKind.CHILD_GOKU, GI, s.ground(1, 2), fire);
        s.at(2, () -> s.walk(launch, s.ground(2, -3.5), 40));
        s.play(44, launch, "serve");
        s.say(10);
        s.say(105);
        s.play(105, krillin, "cheer");
        s.at(110, () -> s.level.playSound(null, s.middle, SoundEvents.GENERIC_EAT.value(), net.minecraft.sounds.SoundSource.NEUTRAL, 1, 1));
        s.say(195);
        s.play(195, roshi, "sick");
        s.say(285);
        s.play(285, krillin, "sick");
        s.at(310, () -> Staged.face(goku, krillin.position()));
        s.play(320, launch, "sick");
        s.play(345, roshi, "down");
        s.play(362, krillin, "down");
        s.until(392);
    }

    // The tournament

    /** The announcer, and in the stand everybody who is not in the ring. */
    private static StoryNpc announcer(StoryScene s, CharacterKind... watching) {
        for (int i = 0; i < watching.length; i++) {
            var kind = watching[i];
            s.watcher(i, kind, kind == CharacterKind.KID_KRILLIN ? "kid_krillin_gi" : kind == CharacterKind.CHILD_GOKU ? GI : null);
        }
        return s.enter(CharacterKind.ANNOUNCER, null, s.spot(0, 0, -6), s.spot(0, 0, 4));
    }

    /** Both bow, and the match begins. */
    private static void open(StoryScene s, StoryNpc announcer, StoryNpc one, StoryNpc other) {
        s.say(8);
        s.play(8, announcer, "declare");
        s.play(14, one, "bow");
        s.play(14, other, "bow");
        s.at(46, () -> s.walk(announcer, s.spot(0, 0, -8), 20));
        s.at(68, () -> Staged.face(announcer, s.spot(0, 0, 0)));
    }

    private static void sound(StoryScene s, StoryNpc at, net.minecraft.sounds.SoundEvent sound, float pitch) {
        at.playSound(sound, 1, pitch);
    }

    private static void blow(StoryScene s, StoryNpc struck) {
        s.level.sendParticles(ParticleTypes.CRIT, struck.getX(), struck.getY(0.6), struck.getZ(), 14, 0.3, 0.3, 0.3, 0.2);
        struck.playSound(SoundEvents.PLAYER_ATTACK_STRONG, 1, 0.9F);
    }

    private static void bacterian(StoryScene s) {
        s.ringside();
        var announcer = announcer(s, CharacterKind.BULMA, CharacterKind.CHILD_GOKU, CharacterKind.YAMCHA, CharacterKind.PUAR,
                CharacterKind.OOLONG, CharacterKind.NAM, CharacterKind.JACKIE_CHUN);
        var krillin = s.enter(CharacterKind.KID_KRILLIN, "kid_krillin_gi", s.spot(4, 0, 0), s.spot(-4, 0, 0));
        var bacterian = s.enter(CharacterKind.BACTERIAN, null, s.spot(-4, 0, 0), s.spot(4, 0, 0));
        open(s, announcer, krillin, bacterian);
        s.at(60, () -> s.walk(bacterian, s.spot(0.8, 0, 0), 46));
        for (int tick = 70; tick < 330; tick += 6) {
            s.at(tick, () -> s.level.sendParticles(STENCH, bacterian.getX(), bacterian.getY(0.7), bacterian.getZ(), 4, 0.7, 0.7, 0.7, 0));
        }
        s.say(100);
        s.play(104, krillin, "hold_nose");
        s.play(150, bacterian, "breath");
        s.say(190);
        for (int tick = 176; tick < 196; tick += 2) {
            s.at(tick, () -> {
                Vec3 breath = bacterian.position().add(s.way(1.6, bacterian.getBbHeight() * 0.75, 0));
                s.level.sendParticles(STENCH, breath.x, breath.y, breath.z, 10, 0.4, 0.25, 0.4, 0);
            });
        }
        s.play(216, bacterian, "slam");
        s.at(238, () -> blow(s, krillin));
        s.play(238, krillin, "down");
        s.play(262, announcer, "count");
        s.say(262);
        s.play(290, announcer, "count");
        s.say(345);
        s.play(345, krillin, "surprised");
        s.say(430);
        s.at(425, () -> Staged.face(krillin, bacterian.position()));
        s.play(460, krillin, "cheer");
        s.play(500, krillin, "jump_kick");
        s.at(506, () -> s.send(krillin, s.spot(1.9, 0, 0), 1.3, 11));
        s.at(514, () -> {
            blow(s, bacterian);
            bacterian.play("flung");
            s.send(bacterian, s.spot(-5.5, 0, 0), 1.2, 20);
        });
        s.play(540, bacterian, "down");
        s.say(545);
        s.play(545, announcer, "declare");
        s.play(560, krillin, "cheer");
        s.until(600);
    }

    private static void yamcha(StoryScene s) {
        s.ringside();
        var announcer = announcer(s, CharacterKind.BULMA, CharacterKind.CHILD_GOKU, CharacterKind.KID_KRILLIN, CharacterKind.PUAR,
                CharacterKind.OOLONG, CharacterKind.NAM);
        var yamcha = s.enter(CharacterKind.YAMCHA, null, s.spot(-4, 0, 0), s.spot(4, 0, 0));
        var jackie = s.enter(CharacterKind.JACKIE_CHUN, null, s.spot(4, 0, 0), s.spot(-4, 0, 0));
        open(s, announcer, jackie, yamcha);
        s.say(95);
        s.play(95, yamcha, "wolf_fang");
        s.at(113, () -> s.send(yamcha, s.spot(3, 0, 0), 0, 12));
        s.at(116, () -> {
            jackie.play("step_aside");
            s.send(jackie, s.spot(4, 0, 2.4), 0, 10);
        });
        s.at(140, () -> Staged.face(yamcha, jackie.position()));
        s.at(142, () -> Staged.face(jackie, yamcha.position()));
        s.play(150, yamcha, "punch");
        s.at(152, () -> {
            jackie.play("step_aside");
            s.send(jackie, s.spot(6, 0, 0.5), 0, 10);
        });
        s.at(170, () -> {
            Staged.face(yamcha, jackie.position());
            Staged.face(jackie, yamcha.position());
        });
        s.say(190);
        s.play(215, jackie, "gust");
        s.at(232, () -> {
            jackie.playSound(SoundEvents.WIND_CHARGE_BURST.value(), 1, 0.8F);
            for (int i = 1; i < 9; i++) {
                Vec3 at = jackie.getEyePosition().lerp(yamcha.getEyePosition(), i / 4.0);
                s.level.sendParticles(ParticleTypes.GUST, at.x, at.y - 0.3, at.z, 1, 0.2, 0.3, 0.3, 0);
            }
            yamcha.play("flung");
            s.send(yamcha, s.spot(-12, GROUND, -1), 3, 26);
        });
        s.say(275);
        s.play(275, announcer, "declare");
        s.play(285, jackie, "bow");
        s.until(350);
    }

    private static void giran(StoryScene s) {
        s.ringside();
        var announcer = announcer(s, CharacterKind.BULMA, CharacterKind.KID_KRILLIN, CharacterKind.YAMCHA, CharacterKind.PUAR,
                CharacterKind.OOLONG, CharacterKind.NAM, CharacterKind.JACKIE_CHUN);
        var goku = s.enter(CharacterKind.CHILD_GOKU, GI, s.spot(4, 0, 0), s.spot(-4, 0, 0));
        var giran = s.enter(CharacterKind.GIRAN, null, s.spot(-4, 0, 0), s.spot(4, 0, 0));
        open(s, announcer, goku, giran);
        s.at(60, () -> s.walk(giran, s.spot(1.6, 0, 0), 30));
        s.play(92, giran, "punch");
        s.at(94, () -> {
            goku.play("hop_back");
            s.send(goku, s.spot(6, 0, 0), 1, 14);
        });
        s.say(112);
        s.play(112, giran, "spit_gum");
        s.at(132, () -> {
            var gum = s.enter(CharacterKind.GUM, null, giran.position().add(s.way(1.4, 1.8, 0)), goku.position());
            s.send(gum, goku.position().add(0, 0.25, 0), 0.3, 9);
            s.at(262, () -> {
                s.level.sendParticles(ParticleTypes.ITEM_SLIME, gum.getX(), gum.getY(0.5), gum.getZ(), 40, 0.4, 0.4, 0.4, 0.1);
                gum.playSound(SoundEvents.SLIME_BLOCK_BREAK, 1, 0.8F);
                s.remove(gum);
            });
        });
        s.say(200);
        s.at(205, () -> s.walk(giran, s.spot(3.6, 0, 0), 30));
        s.say(245 + 20);
        s.at(255, () -> {
            goku.setForm(GI_TAIL);
            s.poof(goku);
        });
        s.play(275, goku, "cheer");
        s.play(345, giran, "give_up");
        s.say(345);
        s.at(385, () -> s.walk(goku, s.spot(5, 0, 0), 8));
        s.at(394, () -> Staged.face(goku, giran.position()));
        s.play(400, goku, "combo");
        s.at(400, () -> s.send(giran, s.spot(0, 0, 0), 0, 34));
        s.say(430);
        s.play(440, giran, "give_up");
        s.say(515);
        s.play(515, announcer, "declare");
        s.play(520, goku, "cheer");
        s.until(570);
    }

    /** Images of somebody who is not there any more. */
    private static List<StoryNpc> images(StoryScene s, CharacterKind kind, Vec3 facing, Vec3... places) {
        var images = new ArrayList<StoryNpc>();
        Arrays.stream(places).forEach(place -> images.add(s.enter(kind, null, place, facing)));
        images.forEach(s::poof);
        return images;
    }

    private static void vanish(StoryScene s, StoryNpc who, Vec3 to, Vec3 facing) {
        s.poof(who);
        who.playSound(ModSounds.DODGE_EVADE.get(), 1, 1.2F);
        who.teleportTo(to.x, to.y, to.z);
        Staged.face(who, facing);
        s.poof(who);
    }

    private static void afterimage(StoryScene s) {
        s.ringside();
        var announcer = announcer(s, CharacterKind.BULMA, CharacterKind.CHILD_GOKU, CharacterKind.YAMCHA, CharacterKind.PUAR,
                CharacterKind.OOLONG, CharacterKind.NAM);
        var krillin = s.enter(CharacterKind.KID_KRILLIN, "kid_krillin_gi", s.spot(4, 0, 0), s.spot(-4, 0, 0));
        var jackie = s.enter(CharacterKind.JACKIE_CHUN, null, s.spot(-4, 0, 0), s.spot(4, 0, 0));
        open(s, announcer, krillin, jackie);
        s.say(95);
        s.play(92, krillin, "jump_kick");
        s.at(98, () -> s.send(krillin, s.spot(-3.2, 0, 0), 1.2, 12));
        s.at(104, () -> {
            var left = images(s, CharacterKind.JACKIE_CHUN, s.spot(4, 0, 0), s.spot(-4, 0, 0));
            vanish(s, jackie, s.spot(1, 0, 1), s.spot(-4, 0, 0));
            s.at(113, () -> left.forEach(s::remove));
        });
        s.say(185);
        s.at(185, () -> Staged.face(krillin, jackie.position()));
        s.play(188, krillin, "surprised");
        s.at(240, () -> {
            var left = images(s, CharacterKind.JACKIE_CHUN, krillin.position(), s.spot(-0.5, 0, 2), s.spot(-0.5, 0, -2), s.spot(-5.5, 0, 2));
            s.at(300, () -> s.remove(left.get(0)));
            s.at(312, () -> s.remove(left.get(1)));
            s.at(322, () -> s.remove(left.get(2)));
            s.poof(jackie);
            jackie.setInvisible(true);
        });
        s.say(270);
        s.play(290, krillin, "combo");
        s.at(296, () -> blow(s, krillin));
        s.at(345, () -> {
            jackie.setInvisible(false);
            vanish(s, jackie, krillin.position().add(s.way(1.2, 0, 0)), krillin.position());
        });
        s.say(355);
        s.play(375, jackie, "punch");
        s.at(380, () -> blow(s, krillin));
        s.play(380, krillin, "down");
        s.play(400, announcer, "count");
        s.say(448);
        s.play(448, announcer, "declare");
        s.play(452, jackie, "bow");
        s.until(510);
    }

    private static void finalFirst(StoryScene s) {
        s.ringside();
        var announcer = announcer(s, CharacterKind.KID_KRILLIN, CharacterKind.YAMCHA, CharacterKind.BULMA, CharacterKind.PUAR,
                CharacterKind.OOLONG);
        var goku = s.enter(CharacterKind.CHILD_GOKU, GI_TAIL, s.spot(4, 0, 0), s.spot(-4, 0, 0));
        var jackie = s.enter(CharacterKind.JACKIE_CHUN, null, s.spot(-4, 0, 0), s.spot(4, 0, 0));
        open(s, announcer, goku, jackie);
        s.say(95);
        s.at(100, () -> {
            var ring = images(s, CharacterKind.JACKIE_CHUN, goku.position(), s.spot(6.5, 0, 0), s.spot(5.2, 0, 2.2),
                    s.spot(2.8, 0, 2.2), s.spot(2.8, 0, -2.2), s.spot(5.2, 0, -2.2));
            vanish(s, jackie, s.spot(1.5, 0, 0), goku.position());
            for (int i = 0; i < ring.size(); i++) {
                var image = ring.get(i);
                s.at(210 + 3 * i, () -> s.remove(image));
            }
        });
        s.say(185);
        s.play(198, goku, "spin");
        s.at(216, () -> {
            blow(s, jackie);
            jackie.play("flung");
            s.send(jackie, s.spot(-5, 0, 0), 1, 18);
        });
        s.play(275, jackie, "kamehameha");
        s.say(275);
        s.play(287, goku, "kamehameha");
        s.say(345);
        s.at(337, () -> jackie.playSound(ModSounds.KI_WAVE_FIRE.get(), 1, 1));
        s.at(341, () -> {
            s.beam(jackie.position().add(s.way(0.8, 1.2, 0)), s.spot(-0.4, 1.1, 0), 0.6F, 34);
            s.beam(goku.position().add(s.way(-0.7, 0.9, 0)), s.spot(0.4, 1.1, 0), 0.6F, 34);
        });
        for (int tick = 346; tick < 376; tick += 4) {
            s.at(tick, () -> s.level.sendParticles(ParticleTypes.EXPLOSION, s.spot(0, 1, 0).x, s.spot(0, 1, 0).y, s.spot(0, 1, 0).z, 1, 0.4, 0.4, 0.4, 0));
        }
        s.at(378, () -> {
            goku.playSound(ModSounds.KI_EXPLOSION.get(), 1, 0.9F);
            goku.play("flung");
            s.send(goku, s.spot(6.5, 0, 0), 0.8, 16);
            jackie.play("flung");
            s.send(jackie, s.spot(-7, 0, 0), 0.8, 16);
        });
        s.say(430);
        s.at(500, s::nightfall);
        s.say(520);
        s.at(525, () -> Staged.face(goku, s.spot(4, 0, -12)));
        s.at(590, () -> goku.playSound(SoundEvents.WARDEN_HEARTBEAT, 2, 0.8F));
        s.at(610, () -> goku.playSound(SoundEvents.WARDEN_HEARTBEAT, 2, 0.9F));
        s.at(625, () -> goku.playSound(SoundEvents.WARDEN_HEARTBEAT, 2, 1));
        s.at(640, () -> {
            s.level.sendParticles(ParticleTypes.POOF, goku.getX(), goku.getY() + 2, goku.getZ(), 90, 1.2, 2.2, 1.2, 0.1);
            var ape = s.enter(CharacterKind.GREAT_APE, null, s.spot(3, 0, 0), s.spot(0, 0, 10));
            ape.play("roar");
            ape.playSound(SoundEvents.ENDER_DRAGON_GROWL, 1, 0.7F);
            goku.setInvisible(true);
        });
        s.until(715);
    }

    private static void finalMoon(StoryScene s) {
        s.ringside();
        var announcer = announcer(s, CharacterKind.KID_KRILLIN, CharacterKind.YAMCHA, CharacterKind.BULMA, CharacterKind.PUAR,
                CharacterKind.OOLONG);
        var ape = s.enter(CharacterKind.GREAT_APE, null, s.spot(-3, 0, 0), s.spot(0, 0, 10));
        var jackie = s.enter(CharacterKind.JACKIE_CHUN, null, s.spot(5, 0, 3), ape.position());
        s.nightfall();
        s.play(4, ape, "roar");
        s.say(10);
        Vec3 moon = s.spot(15, 26, -60);
        s.at(60, () -> Staged.face(jackie, moon));
        s.play(70, jackie, "kamehameha_charge");
        s.say(95);
        s.play(95, ape, "stomp");
        s.play(136, jackie, "kamehameha");
        s.say(188);
        s.at(188, () -> jackie.playSound(ModSounds.KI_WAVE_FIRE.get(), 1.5F, 0.8F));
        s.at(190, () -> s.beam(jackie.position().add(s.way(0.3, 1.3, -0.7)), moon, 1.1F, 46));
        s.at(222, () -> {
            s.level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, true, true, moon.x, moon.y, moon.z, 6, 5, 5, 5, 0);
            s.level.sendParticles(ParticleTypes.END_ROD, true, true, moon.x, moon.y, moon.z, 200, 3, 3, 3, 0.5);
            ape.playSound(ModSounds.KI_EXPLOSION.get(), 2, 0.5F);
        });
        s.play(240, ape, "off_balance");
        s.say(280);
        var goku = new StoryNpc[1];
        s.at(310, () -> {
            s.level.sendParticles(ParticleTypes.POOF, ape.getX(), ape.getY() + 2, ape.getZ(), 90, 1.2, 2.2, 1.2, 0.1);
            s.remove(ape);
            goku[0] = s.enter(CharacterKind.CHILD_GOKU, GI_TAIL, s.spot(-3, 0, 0), jackie.position());
            goku[0].play("surprised");
            s.pause();
            Staged.face(jackie, goku[0].position());
        });
        s.say(370);
        s.at(372, () -> goku[0].play("hop_back"));
        // One last blow, at the same moment.
        s.at(462, () -> {
            goku[0].play("jump_kick");
            jackie.play("jump_kick");
        });
        s.at(468, () -> {
            s.send(goku[0], s.spot(0.4, 0, 1.3), 1.2, 11);
            s.send(jackie, s.spot(1.6, 0, 1.8), 1.2, 11);
        });
        s.at(478, () -> {
            blow(s, goku[0]);
            blow(s, jackie);
            goku[0].play("flung");
            s.send(goku[0], s.spot(-3, 0, 0), 0.7, 14);
            jackie.play("flung");
            s.send(jackie, s.spot(5, 0, 3), 0.7, 14);
        });
        s.at(494, () -> {
            goku[0].play("down");
            jackie.play("down");
        });
        s.say(500);
        s.play(500, announcer, "count");
        s.play(530, announcer, "count");
        s.say(590);
        s.at(605, () -> goku[0].play("down"));
        s.play(640, jackie, "cheer");
        s.say(645);
        s.play(650, announcer, "declare");
        s.until(720);
    }

    private static void dinner(StoryScene s) {
        s.seat(-5, 0, 0, 0, 1, -90);
        var goku = s.enter(CharacterKind.CHILD_GOKU, GI_TAIL, s.ground(1, -1.6), s.spot(1, 0, -4));
        var krillin = s.enter(CharacterKind.KID_KRILLIN, "kid_krillin_gi", s.ground(-1, -1.6), s.spot(-1, 0, -4));
        var roshi = s.enter(CharacterKind.MASTER_ROSHI, "roshi", s.ground(3, -1.6), s.spot(3, 0, -4));
        var bulma = s.enter(CharacterKind.BULMA, null, s.ground(-2.4, 1.6), goku.position());
        s.enter(CharacterKind.YAMCHA, null, s.ground(0, 1.6), s.spot(0, 0, 4));
        var oolong = s.enter(CharacterKind.OOLONG, null, s.ground(2, 1.6), goku.position());
        s.enter(CharacterKind.PUAR, null, s.ground(-1.2, 1.9), s.spot(0, 0, 4));
        for (int tick = 5; tick < 380; tick += 56) {
            s.play(tick, goku, "eat");
        }
        for (int tick = 20; tick < 380; tick += 40) {
            s.at(tick, () -> {
                goku.playSound(SoundEvents.GENERIC_EAT.value(), 1, 0.9F + s.level.getRandom().nextFloat() * 0.3F);
                // Everyone at the table gets their fill.
                s.audience.forEach(player -> player.addEffect(new MobEffectInstance(MobEffects.SATURATION, 10, 0, true, false)));
            });
        }
        s.say(20);
        s.at(30, () -> Staged.face(krillin, goku.position()));
        s.say(110);
        s.say(200);
        s.say(290);
        s.at(290, () -> Staged.face(oolong, goku.position()));
        s.play(300, roshi, "show_focus");
        s.at(310, () -> Staged.face(bulma, goku.position()));
        s.until(385);
    }
}
