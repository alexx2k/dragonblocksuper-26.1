package com.alex2k.dragonblocksuper.player.ability;

import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.ICancellableEvent;

/**
 * Posted on the NeoForge event bus, on the server, just before a player dodges or raises their guard. Cancel it and
 * nothing happens or is spent. A cancelled guard stays down until the key is pressed again.
 */
public final class SkillUseEvent extends Event implements ICancellableEvent {
    private final ServerPlayer player;
    private final Ability skill;

    public SkillUseEvent(ServerPlayer player, Ability skill) {
        this.player = player;
        this.skill = skill;
    }

    public ServerPlayer player() {
        return player;
    }

    public Ability skill() {
        return skill;
    }
}
