package com.alex2k.dragonblocksuper.story.encounter;

import com.alex2k.dragonblocksuper.ModSounds;
import com.alex2k.dragonblocksuper.entity.ModEntities;
import com.alex2k.dragonblocksuper.entity.character.CharacterKind;
import com.alex2k.dragonblocksuper.entity.ki.KiWaveEntity;
import com.alex2k.dragonblocksuper.story.Story;
import com.alex2k.dragonblocksuper.story.StorySites;
import com.alex2k.dragonblocksuper.story.entity.StoryNpc;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.phys.Vec3;

/** Timed story scenes. Visual effects never explode blocks or change the world's clock. */
final class ChapterScene extends Encounter {
    private enum Scene {
        BEAM("first_kamehameha", 300), THEFT("theft", 160), WISH("shenron", 800);

        final Identifier id;
        final int length;

        Scene(String name, int ticks) {
            id = StorySites.id(name);
            length = ticks;
        }
    }

    private static final int BEAM_COLOR = 0x42CFFF;
    private final Scene scene;
    private final List<StoryNpc> actors = new ArrayList<>();
    private final Set<UUID> heardWish = new HashSet<>();
    private final Set<UUID> skipping = new HashSet<>();
    private StoryNpc lead;
    private StoryNpc pilaf;
    private ServerBossEvent sky;
    private int ticks;

    private ChapterScene(ServerLevel level, Identifier site, BlockPos middle, Scene scene) {
        super(level, site, middle);
        this.scene = scene;
    }

    /** Only this player moves on. Others go on watching. */
    @Override
    void skip(ServerPlayer player) {
        skipping.add(player.getUUID());
    }

    static Encounter mountain(ServerLevel level, Identifier site, BlockPos middle) {
        return new ChapterScene(level, site, middle, Scene.BEAM);
    }

    static Encounter theft(ServerLevel level, Identifier site, BlockPos middle) {
        return new ChapterScene(level, site, middle, Scene.THEFT);
    }

    static Encounter wish(ServerLevel level, Identifier site, BlockPos middle) {
        return new ChapterScene(level, site, middle, Scene.WISH);
    }

    private StoryNpc actor(CharacterKind kind, int x, int z, float yaw) {
        var type = ModEntities.CHARACTERS.get(kind).get();
        StoryNpc npc = (StoryNpc) type.create(level, EntitySpawnReason.EVENT);
        Vec3 spot = StorySites.standingSpot(level, middle.offset(x, 0, z));
        npc.snapTo(spot, yaw, 0);
        npc.setYHeadRot(yaw);
        npc.setYBodyRot(yaw);
        npc.settle(site, spot);
        npc.setNoAi(true);
        actors.add(npc);
        level.addFreshEntity(npc);
        return npc;
    }

    @Override
    protected void begin() {
        switch (scene) {
            case BEAM -> {
                lead = actor(CharacterKind.MASTER_ROSHI, 0, 1, 180);
                lead.play("kamehameha_charge");
            }
            case THEFT -> {
                lead = actor(CharacterKind.PILAF_MACHINE, 0, -1, 90);
                lead.play("claws");
                actor(CharacterKind.SHU, -2, -1, 90);
                actor(CharacterKind.MAI, -2, 2, 90);
                lead.playSound(SoundEvents.GENERIC_EXPLODE.value(), 0.8F, 1);
                level.sendParticles(ParticleTypes.EXPLOSION, lead.getX(), lead.getY(0.5), lead.getZ(), 6, 1, 1, 1, 0);
            }
            case WISH -> {
                lead = actor(CharacterKind.SHENRON, 0, -15, 0);
                pilaf = actor(CharacterKind.PILAF, 2, -8, 165);
                actor(CharacterKind.OOLONG, -2, -4, 180);
                sky = new ServerBossEvent(Mth.createInsecureUUID(level.getRandom()), lead.getDisplayName(),
                        BossEvent.BossBarColor.GREEN, BossEvent.BossBarOverlay.PROGRESS);
                sky.setDarkenScreen(true);
                lead.playSound(ModSounds.DRAGON_ARRIVE.get(), 1, 1);
            }
        }
    }

    @Override
    protected void fight(List<ServerPlayer> participants) {
        ticks++;
        if (ticks > 10) {
            for (var player : participants) {
                if (skipping.remove(player.getUUID())) {
                    Story.encounterWon(player, scene.id, !heardWish.contains(player.getUUID()));
                }
            }
            if (participants.stream().noneMatch(p -> Story.isOnEncounter(p, scene.id))) {
                succeed();
                return;
            }
        }
        if (lead.isRemoved()) {
            end(false);
            begin();
            ticks = 0;
        }
        switch (scene) {
            case BEAM -> beam();
            case THEFT -> {
                if (ticks > 40 && ticks % 10 == 1) {
                    for (var actor : actors) {
                        actor.setNoAi(false);
                        actor.getNavigation().moveTo(middle.getX() - 16, middle.getY(), middle.getZ(), 1.5);
                    }
                }
                level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, lead.getX(), lead.getY(0.4), lead.getZ(),
                        3, 0.7, 0.6, 0.7, 0.04);
            }
            case WISH -> {
                participants.stream().filter(p -> Story.isOnEncounter(p, scene.id)).forEach(sky::addPlayer);
                List.copyOf(sky.getPlayers()).stream().filter(p -> !participants.contains(p)
                        || !Story.isOnEncounter(p, scene.id)).forEach(sky::removePlayer);
                sky.setProgress(1 - (float) ticks / scene.length);
                if (ticks >= 60) {
                    for (var player : participants) {
                        if (!Story.isListening(player) && heardWish.add(player.getUUID())) {
                            Story.sceneDialogue(player, scene.id);
                        }
                    }
                }
                if (ticks == 80 || ticks == 500) lead.play("speak");
                if (ticks == 610) pilaf.play("tantrum");
                if (ticks % 4 == 0) {
                    level.sendParticles(ParticleTypes.END_ROD, lead.getX(), lead.getY(0.35), lead.getZ(),
                            12, 3, 4, 3, 0.1);
                }
            }
        }
        if (ticks >= scene.length) {
            for (var player : participants) {
                if (heardWish.contains(player.getUUID())) {
                    Story.encounterWon(player, scene.id, false);
                }
            }
            succeed();
        }
    }

    private void beam() {
        if (ticks == 66) lead.setForm("roshi_bulk");
        if (ticks == 130) lead.play("kamehameha");
        if (ticks == 185) lead.playSound(ModSounds.KI_WAVE_FIRE.get(), 1, 0.9F);
        if (ticks == 186) {
            level.addFreshEntity(KiWaveEntity.scene(level, lead.position().add(0, 1.3, -1),
                    middle.getCenter().add(0, 9, -13), 0.8F, BEAM_COLOR, 0xFFFFFF, 38));
        }
        if (ticks > 194 && ticks < 224 && ticks % 2 == 0) {
            Vec3 end = middle.getCenter().add(0, 9, -13);
            level.sendParticles(ParticleTypes.EXPLOSION, end.x, end.y, end.z, 2, 1, 1, 1, 0);
        }
        if (ticks == 235) lead.setForm("roshi");
    }

    @Override
    protected void pause() {
        if (sky != null) sky.removeAllPlayers();
    }

    @Override
    protected void end(boolean won) {
        pause();
        actors.forEach(StoryNpc::discard);
        actors.clear();
    }
}
