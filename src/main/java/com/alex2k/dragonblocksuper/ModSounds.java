package com.alex2k.dragonblocksuper;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The mod's own sounds. The range is how far off, in blocks, the server still tells players about one. */
public final class ModSounds {
    public static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(Registries.SOUND_EVENT, DragonBlockSuper.MODID);

    public static final DeferredHolder<SoundEvent, SoundEvent> KI_CHARGE_START = sound("ki.charge_start", 16);
    public static final DeferredHolder<SoundEvent, SoundEvent> KI_CHARGE_LOOP = sound("ki.charge_loop", 16);
    public static final DeferredHolder<SoundEvent, SoundEvent> KI_CHARGE_FULL = sound("ki.charge_full", 16);
    public static final DeferredHolder<SoundEvent, SoundEvent> KI_CHARGE_BREAK = sound("ki.charge_break", 16);
    public static final DeferredHolder<SoundEvent, SoundEvent> AURA_START = sound("aura.start", 24);
    public static final DeferredHolder<SoundEvent, SoundEvent> AURA_LOOP = sound("aura.loop", 16);
    public static final DeferredHolder<SoundEvent, SoundEvent> AURA_TRANSFORM = sound("aura.transform", 40);
    public static final DeferredHolder<SoundEvent, SoundEvent> AURA_END = sound("aura.end", 16);
    public static final DeferredHolder<SoundEvent, SoundEvent> KI_BLAST = sound("ki.blast", 16);
    public static final DeferredHolder<SoundEvent, SoundEvent> KI_IMPACT = sound("ki.impact", 16);
    public static final DeferredHolder<SoundEvent, SoundEvent> KI_EXPLOSION = sound("ki.explosion", 48);
    public static final DeferredHolder<SoundEvent, SoundEvent> KI_WAVE_FIRE = sound("ki.wave_fire", 40);
    public static final DeferredHolder<SoundEvent, SoundEvent> KI_WAVE_LOOP = sound("ki.wave_loop", 32);
    public static final DeferredHolder<SoundEvent, SoundEvent> KI_BOMB_THROW = sound("ki.bomb_throw", 16);
    public static final DeferredHolder<SoundEvent, SoundEvent> KI_BURST = sound("ki.burst", 32);
    public static final DeferredHolder<SoundEvent, SoundEvent> KI_FLASH = sound("ki.flash", 16);
    public static final DeferredHolder<SoundEvent, SoundEvent> KI_DISC_THROW = sound("ki.disc_throw", 16);
    public static final DeferredHolder<SoundEvent, SoundEvent> KI_CRACKLE = sound("ki.crackle", 16);
    public static final DeferredHolder<SoundEvent, SoundEvent> KI_DISC_LOOP = sound("ki.disc_loop", 16);
    public static final DeferredHolder<SoundEvent, SoundEvent> DODGE_STEP = sound("dodge.step", 16);
    public static final DeferredHolder<SoundEvent, SoundEvent> DODGE_EVADE = sound("dodge.evade", 16);
    public static final DeferredHolder<SoundEvent, SoundEvent> GUARD_BLOCK = sound("guard.block", 16);
    public static final DeferredHolder<SoundEvent, SoundEvent> GUARD_PERFECT = sound("guard.perfect", 16);
    public static final DeferredHolder<SoundEvent, SoundEvent> GUARD_BREAK = sound("guard.break", 16);
    public static final DeferredHolder<SoundEvent, SoundEvent> NIMBUS_CALL = sound("nimbus.call", 16);
    public static final DeferredHolder<SoundEvent, SoundEvent> NIMBUS_LOOP = sound("nimbus.loop", 16);
    public static final DeferredHolder<SoundEvent, SoundEvent> NIMBUS_LEAVE = sound("nimbus.leave", 16);
    public static final DeferredHolder<SoundEvent, SoundEvent> GADGET_RADAR = sound("gadget.radar", 16);
    public static final DeferredHolder<SoundEvent, SoundEvent> GADGET_SCOUTER_ON = sound("gadget.scouter_on", 16);
    public static final DeferredHolder<SoundEvent, SoundEvent> GADGET_SCOUTER_READ = sound("gadget.scouter_read", 16);
    public static final DeferredHolder<SoundEvent, SoundEvent> GADGET_LOCK_ON = sound("gadget.lock_on", 16);
    public static final DeferredHolder<SoundEvent, SoundEvent> GADGET_LOCK_OFF = sound("gadget.lock_off", 16);
    public static final DeferredHolder<SoundEvent, SoundEvent> GADGET_WARNING = sound("gadget.warning", 16);
    public static final DeferredHolder<SoundEvent, SoundEvent> STORY_QUEST_STEP = sound("story.quest_step", 16);
    public static final DeferredHolder<SoundEvent, SoundEvent> STORY_QUEST_DONE = sound("story.quest_done", 16);
    public static final DeferredHolder<SoundEvent, SoundEvent> DRAGON_BALL = sound("dragon.ball", 16);
    public static final DeferredHolder<SoundEvent, SoundEvent> DRAGON_ARRIVE = sound("dragon.arrive", 96);
    public static final DeferredHolder<SoundEvent, SoundEvent> DRAGON_WISH = sound("dragon.wish", 48);
    public static final DeferredHolder<SoundEvent, SoundEvent> CREATURE_TYRANNOSAUR_ROAR = sound("creature.tyrannosaur_roar", 48);
    public static final DeferredHolder<SoundEvent, SoundEvent> CREATURE_TYRANNOSAUR_IDLE = sound("creature.tyrannosaur_idle", 16);
    public static final DeferredHolder<SoundEvent, SoundEvent> CREATURE_TYRANNOSAUR_HURT = sound("creature.tyrannosaur_hurt", 16);
    public static final DeferredHolder<SoundEvent, SoundEvent> CREATURE_TYRANNOSAUR_DEATH = sound("creature.tyrannosaur_death", 16);
    public static final DeferredHolder<SoundEvent, SoundEvent> CREATURE_RAPTOR_IDLE = sound("creature.raptor_idle", 16);
    public static final DeferredHolder<SoundEvent, SoundEvent> CREATURE_RAPTOR_ATTACK = sound("creature.raptor_attack", 16);
    public static final DeferredHolder<SoundEvent, SoundEvent> CREATURE_RAPTOR_HURT = sound("creature.raptor_hurt", 16);
    public static final DeferredHolder<SoundEvent, SoundEvent> CREATURE_RAPTOR_DEATH = sound("creature.raptor_death", 16);
    public static final DeferredHolder<SoundEvent, SoundEvent> CREATURE_GRAZER_IDLE = sound("creature.grazer_idle", 16);
    public static final DeferredHolder<SoundEvent, SoundEvent> CREATURE_GRAZER_HURT = sound("creature.grazer_hurt", 16);
    public static final DeferredHolder<SoundEvent, SoundEvent> CREATURE_GRAZER_DEATH = sound("creature.grazer_death", 16);
    public static final DeferredHolder<SoundEvent, SoundEvent> CREATURE_ROBOT_IDLE = sound("creature.robot_idle", 16);
    public static final DeferredHolder<SoundEvent, SoundEvent> CREATURE_ROBOT_HURT = sound("creature.robot_hurt", 16);
    public static final DeferredHolder<SoundEvent, SoundEvent> CREATURE_ROBOT_DEATH = sound("creature.robot_death", 16);

    private ModSounds() {
    }

    private static DeferredHolder<SoundEvent, SoundEvent> sound(String name, float range) {
        return SOUNDS.register(name, () -> SoundEvent.createFixedRangeEvent(
                Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, name), range));
    }
}
