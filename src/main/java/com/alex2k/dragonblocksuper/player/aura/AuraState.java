package com.alex2k.dragonblocksuper.player.aura;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.player.data.ModAttachments;
import com.alex2k.dragonblocksuper.player.flight.FlightMode;
import com.alex2k.dragonblocksuper.player.form.Awakening;
import com.alex2k.dragonblocksuper.player.form.PlayerForm;
import com.alex2k.dragonblocksuper.player.form.PlayerForms;
import com.alex2k.dragonblocksuper.player.form.Transformations.Charge;
import com.alex2k.dragonblocksuper.player.state.PlayerState;
import io.netty.buffer.ByteBuf;
import java.util.Map;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

/**
 * What a player's aura is doing, decided by the server and synced to everyone who can see them. Never saved.
 *
 * @param source   {@link #NONE}, {@link PlayerForms#BASE} while charging Ki in base form, or a form ID
 * @param mastery  how mastered that form is, from 0 to 1000
 * @param rising   true while the transformation is still charging
 * @param charging true while the player holds Charge Ki or is sprint flying. The aura surges, in or out of a form
 */
public record AuraState(Identifier source, int mastery, boolean rising, boolean charging) {
    public static final Identifier NO_AURA =
            Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, "no_aura");
    public static final AuraState NONE = new AuraState(NO_AURA, 0, false, false);

    public static final StreamCodec<ByteBuf, AuraState> STREAM_CODEC = StreamCodec.composite(
            Identifier.STREAM_CODEC, AuraState::source,
            ByteBufCodecs.VAR_INT, AuraState::mastery,
            ByteBufCodecs.BOOL, AuraState::rising,
            ByteBufCodecs.BOOL, AuraState::charging,
            AuraState::new);

    /** Call on the server each tick. Only a real change is sent. */
    public static void update(ServerPlayer player, PlayerState state) {
        AuraState next = current(player, state);
        if (!next.equals(player.getData(ModAttachments.AURA))) {
            player.setData(ModAttachments.AURA, next);
        }
    }

    private static AuraState current(ServerPlayer player, PlayerState state) {
        if (!player.isAlive() || player.isSpectator()) {
            return NONE;
        }
        // Sprint flight flares the aura the way charging does.
        boolean surging = state.isCharging() || FlightMode.of(player) == FlightMode.SPRINT;
        if (state.awakening() != null) {
            return Awakening.aura(player, state.awakening());
        }
        Charge charge = state.transformationCharge();
        if (charge != null) {
            return of(player, charge.form(), true, surging);
        }
        PlayerForm active = PlayerForms.active(player).orElse(null);
        if (active != null) {
            return of(player, active, false, surging);
        }
        return surging ? new AuraState(PlayerForms.BASE, 0, false, true) : NONE;
    }

    public static AuraState of(ServerPlayer player, PlayerForm form, boolean rising, boolean charging) {
        int seconds = player.getExistingData(ModAttachments.FORM_MASTERY).orElse(Map.of()).getOrDefault(form.id(), 0);
        int mastery = (int) Math.clamp(seconds * 1000L / form.masterySeconds(), 0L, 1000L);
        return new AuraState(form.id(), mastery, rising, charging);
    }
}
