package com.alex2k.dragonblocksuper.entity.ki;

import com.alex2k.dragonblocksuper.entity.ModEntities;
import com.alex2k.dragonblocksuper.player.data.CharacterAppearance;
import com.alex2k.dragonblocksuper.player.data.ModAttachments;
import com.alex2k.dragonblocksuper.player.data.PlayerDataHelper;
import com.alex2k.dragonblocksuper.player.form.Transformations;
import com.alex2k.dragonblocksuper.player.progression.TrainingRewards;
import com.alex2k.dragonblocksuper.player.stat.PlayerStatCalculator;
import com.alex2k.dragonblocksuper.player.state.PlayerStateHelper;
import com.alex2k.dragonblocksuper.technique.ModKiTechniques;
import com.alex2k.dragonblocksuper.technique.projectile.KiProjectileTechnique;
import com.alex2k.dragonblocksuper.technique.projectile.impact.KiImpactType;
import com.alex2k.dragonblocksuper.technique.projectile.impact.KiProjectileImpactHandler;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.hurtingprojectile.AbstractHurtingProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

public class KiProjectileEntity
        extends AbstractHurtingProjectile {

    private static final float DEFAULT_DAMAGE = 1.0F;
    private static final int DEFAULT_LIFETIME = 60;
    private static final int DEFAULT_COLOUR = 0xFFFFFF;
    private static final float DEFAULT_KNOCKBACK = 0.0F;

    private static final KiImpactType DEFAULT_IMPACT_TYPE =
            KiImpactType.DISSIPATE;

    private static final EntityDataAccessor<Integer> DATA_COLOUR =
            SynchedEntityData.defineId(
                    KiProjectileEntity.class,
                    EntityDataSerializers.INT
            );

    private float damage = DEFAULT_DAMAGE;
    private int lifetime = DEFAULT_LIFETIME;
    private float knockback = DEFAULT_KNOCKBACK;
    private KiImpactType impactType = DEFAULT_IMPACT_TYPE;
    private boolean basicKiBlast;
    private boolean entityImpactHandled;

    public KiProjectileEntity(
            EntityType<? extends KiProjectileEntity> entityType,
            Level level
    ) {
        super(entityType, level);
        this.accelerationPower = 0;
    }

    public KiProjectileEntity(
            Level level,
            LivingEntity owner,
            Vec3 direction,
            KiProjectileTechnique technique
    ) {
        super(
                ModEntities.KI_PROJECTILE.get(),
                owner,
                direction,
                level
        );

        this.accelerationPower = 0;
        this.damage = technique.damage();
        this.lifetime = technique.lifetime();
        this.knockback = technique.knockback();
        this.impactType = technique.impactType();
        this.basicKiBlast = technique == ModKiTechniques.BASIC_KI_BLAST;

        int colour = technique.colour();
        if (owner instanceof Player player) {
            int willpower = PlayerDataHelper.get(player).getAttributes().getWillpower();
            float release = PlayerStateHelper.get(player).releasePercent() / 100.0F;
            this.damage = (this.damage * (0.6F + 0.4F * release)
                    + PlayerStatCalculator.getKiDamageBonus(willpower) * release)
                    * Transformations.damageMultiplier(player);
            colour = player.getExistingData(ModAttachments.CHARACTER_APPEARANCE)
                    .orElse(CharacterAppearance.DEFAULT).auraColor();
        }
        this.entityData.set(DATA_COLOUR, colour);

        this.setDeltaMovement(
                direction.normalize().scale(technique.speed())
        );
    }

    @Override
    protected void defineSynchedData(
            SynchedEntityData.Builder builder
    ) {
        super.defineSynchedData(builder);
        builder.define(DATA_COLOUR, DEFAULT_COLOUR);
    }

    @Override
    public void tick() {
        super.tick();

        // A collision during super.tick() may already have removed it.
        // This prevents the dispersal effect from playing twice.
        if (isRemoved()) {
            return;
        }

        if (level().isClientSide()) {
            spawnAuraParticles();
        }

        if (level() instanceof ServerLevel serverLevel
                && tickCount >= lifetime) {
            KiProjectileImpactHandler.handleExpiry(
                    this,
                    serverLevel
            );
        }
    }

    private void spawnAuraParticles() {
        DustParticleOptions auraParticle =
                new DustParticleOptions(
                        getColour(),
                        0.8F
                );

        double centreY =
                getY() + getBbHeight() / 2.0;

        double spread = 0.12;

        for (int i = 0; i < 2; i++) {
            double offsetX =
                    random.nextGaussian() * spread;

            double offsetY =
                    random.nextGaussian() * spread;

            double offsetZ =
                    random.nextGaussian() * spread;

            level().addParticle(
                    auraParticle,
                    getX() + offsetX,
                    centreY + offsetY,
                    getZ() + offsetZ,
                    0,
                    0,
                    0
            );
        }
    }

    @Override
    protected void onHitEntity(
            EntityHitResult hitResult
    ) {
        if (!(level() instanceof ServerLevel serverLevel)) {
            super.onHitEntity(hitResult);
            return;
        }
        if (entityImpactHandled || isRemoved()) {
            return;
        }
        entityImpactHandled = true;
        super.onHitEntity(hitResult);

        Entity target = hitResult.getEntity();
        Entity owner = getOwner();

        boolean damaged = target.hurtServer(
                serverLevel,
                damageSources().indirectMagic(
                        this,
                        owner
                ),
                damage
        );

        if (damaged && basicKiBlast && target instanceof Enemy && owner instanceof ServerPlayer player) {
            TrainingRewards.awardBlastHit(player);
        }
        KiProjectileImpactHandler.handleEntityImpact(
                this,
                target,
                serverLevel
        );
    }

    @Override
    protected void onHitBlock(
            BlockHitResult hitResult
    ) {
        super.onHitBlock(hitResult);

        if (!(level() instanceof ServerLevel serverLevel)) {
            return;
        }

        KiProjectileImpactHandler.handleBlockImpact(
                this,
                serverLevel
        );
    }

    @Override
    protected void addAdditionalSaveData(
            ValueOutput output
    ) {
        super.addAdditionalSaveData(output);

        output.putFloat("damage", damage);
        output.putBoolean("basic_ki_blast", basicKiBlast);
        output.putInt("lifetime", lifetime);
        output.putInt("colour", getColour());
        output.putFloat("knockback", knockback);

        output.putString(
                "impact_type",
                impactType.name()
        );
    }

    @Override
    protected void readAdditionalSaveData(
            ValueInput input
    ) {
        super.readAdditionalSaveData(input);

        basicKiBlast = input.getBooleanOr("basic_ki_blast", false);
        damage = input.getFloatOr(
                "damage",
                DEFAULT_DAMAGE
        );

        lifetime = input.getIntOr(
                "lifetime",
                DEFAULT_LIFETIME
        );

        knockback = input.getFloatOr(
                "knockback",
                DEFAULT_KNOCKBACK
        );

        impactType = KiImpactType.fromName(
                input.getStringOr(
                        "impact_type",
                        DEFAULT_IMPACT_TYPE.name()
                )
        );

        entityData.set(
                DATA_COLOUR,
                input.getIntOr(
                        "colour",
                        DEFAULT_COLOUR
                )
        );
    }

    public int getColour() {
        return entityData.get(DATA_COLOUR);
    }

    public float getKnockback() {
        return knockback;
    }

    public KiImpactType getImpactType() {
        return impactType;
    }

    @Override
    protected boolean shouldBurn() {
        return false;
    }

    @Override
    protected ParticleOptions getTrailParticle() {
        return null;
    }

    @Override
    protected float getInertia() {
        return 1.0F;
    }

    @Override
    protected float getLiquidInertia() {
        return 1.0F;
    }
}
