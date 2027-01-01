package com.alex2k.dragonblocksuper.story.entity;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.ModSounds;
import com.alex2k.dragonblocksuper.entity.ModEntities;
import com.alex2k.dragonblocksuper.entity.character.CharacterEntity;
import com.alex2k.dragonblocksuper.entity.character.CharacterKind;
import com.alex2k.dragonblocksuper.player.data.ModAttachments;
import com.alex2k.dragonblocksuper.player.progression.Feats;
import com.alex2k.dragonblocksuper.story.Quests;
import com.alex2k.dragonblocksuper.story.Story;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/** Roshi's cloud remains at the island. Each rider calls their own copy with the item. */
public final class Nimbus extends StoryNpc {
    private static final Identifier HERMIT = Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, "ch1/turtle_hermit");
    private static final double SPEED = 12.0 / 20;
    private UUID rider;

    public Nimbus(EntityType<? extends CharacterEntity> type, Level level) {
        super(type, level, CharacterKind.FLYING_NIMBUS);
        setNoGravity(true);
    }

    public static boolean earned(Player player) {
        var progress = Story.progress(player);
        return progress.completed().contains(HERMIT)
                || progress.quest().filter(HERMIT::equals).flatMap(Quests::find)
                        .filter(quest -> progress.isPast(quest, "step3")).isPresent();
    }

    public static boolean summon(ServerPlayer player) {
        if (!player.isAlive() || player.isSpectator() || player.isPassenger() || player.isSleeping()
                || player.isShiftKeyDown()) {
            return false;
        }
        if (!earned(player) && !player.isCreative()) {
            player.sendOverlayMessage(Component.translatable("message.dragonblocksuper.nimbus.locked"));
            return false;
        }
        var level = player.level();
        var type = ModEntities.CHARACTERS.get(CharacterKind.FLYING_NIMBUS).get();
        var cloud = new Nimbus(type, level);
        cloud.rider = player.getUUID();
        cloud.snapTo(player.getX(), player.getY(), player.getZ(), player.getYRot(), 0);
        cloud.setYBodyRot(player.getYRot());
        cloud.setYHeadRot(player.getYRot());
        if (!level.noCollision(cloud, cloud.getBoundingBox().expandTowards(0, player.getBbHeight(), 0))) {
            player.sendOverlayMessage(Component.translatable("message.dragonblocksuper.nimbus.blocked"));
            return false;
        }
        // The owner and space were checked above. Allow a quick re-call during vanilla's dismount cooldown.
        if (!level.addFreshEntity(cloud) || !player.startRiding(cloud, true, true)) {
            cloud.discard();
            return false;
        }
        level.playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.NIMBUS_CALL.get(), SoundSource.PLAYERS, 1, 1);
        Feats.grant(player, "nimbus");
        player.resetFallDistance();
        if (player.getAbilities().flying) {
            player.getAbilities().flying = false;
            player.onUpdateAbilities();
        }
        player.sendOverlayMessage(Component.translatable("message.dragonblocksuper.nimbus.ride"));
        return true;
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        return rider == null ? super.mobInteract(player, hand) : InteractionResult.PASS;
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return passenger.getUUID().equals(rider) && super.canAddPassenger(passenger);
    }

    @Override
    protected void removePassenger(Entity passenger) {
        super.removePassenger(passenger);
        if (passenger instanceof ServerPlayer player && player.isAlive()) {
            player.resetFallDistance();
            player.setData(ModAttachments.FLIGHT_DRIFT, true);
            player.level().playSound(null, getX(), getY(), getZ(), ModSounds.NIMBUS_LEAVE.get(), SoundSource.PLAYERS, 0.8F, 1);
        }
    }

    @Override
    public void tick() {
        if (!level().isClientSide() && rider != null
                && (!(getFirstPassenger() instanceof ServerPlayer player)
                || !player.isAlive() || !player.getUUID().equals(rider) || player.isSpectator()
                || !player.isCreative() && !earned(player))) {
            discard();
            return;
        }
        super.tick();
    }

    /** Use the passenger's vanilla input, never vehicle positions reported by a client. */
    @Override
    public void travel(Vec3 input) {
        if (rider == null || !(getFirstPassenger() instanceof ServerPlayer player)) {
            super.travel(input);
            return;
        }
        var keys = player.getLastClientInput();
        double forward = keys.forward() == keys.backward() ? 0 : keys.forward() ? 1 : -1;
        double sideways = keys.left() == keys.right() ? 0 : keys.left() ? 1 : -1;
        Vec3 left = Vec3.directionFromRotation(0, player.getYRot() - 90);
        Vec3 desired = player.getLookAngle().scale(forward).add(left.scale(sideways)).add(0, keys.jump() ? 1 : 0, 0);
        Vec3 motion = getDeltaMovement().lerp(desired.normalize().scale(SPEED), 0.4);
        if (motion.lengthSqr() > SPEED * SPEED) {
            motion = motion.normalize().scale(SPEED);
        }
        if (getY() + motion.y > level().getMaxY() || getY() + motion.y < level().getMinY()) {
            motion = motion.horizontal();
        }
        // Check ceiling and wall clearance for the person sitting above the cloud as well.
        Vec3 clear = Entity.collideBoundingBox(this, motion, getBoundingBox().expandTowards(0, player.getBbHeight(), 0),
                level(), List.of());
        setDeltaMovement(clear);
        resetFallDistance();
        move(MoverType.SELF, clear);
        setYRot(Mth.approachDegrees(getYRot(), player.getYRot(), 15));
        setYBodyRot(getYRot());
        setYHeadRot(getYRot());
    }

    @Override
    public float maxUpStep() {
        return 0;
    }

    @Override
    public boolean showVehicleHealth() {
        return false;
    }

    @Override
    public boolean shouldShowName() {
        return !isVehicle() && super.shouldShowName();
    }

    // The player's vanilla RootVehicle tag saves the mount during a ride. Never leave a second copy in a chunk.
    @Override
    public boolean shouldBeSaved() {
        return rider == null && super.shouldBeSaved();
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        if (rider != null) {
            output.store("rider", UUIDUtil.CODEC, rider);
        }
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        rider = input.read("rider", UUIDUtil.CODEC).orElse(null);
    }
}
