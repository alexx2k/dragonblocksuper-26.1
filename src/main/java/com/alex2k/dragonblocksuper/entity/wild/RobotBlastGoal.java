package com.alex2k.dragonblocksuper.entity.wild;

import com.alex2k.dragonblocksuper.ModSounds;
import com.alex2k.dragonblocksuper.entity.ki.KiProjectileEntity;
import com.alex2k.dragonblocksuper.technique.projectile.impact.KiImpactType;
import com.alex2k.dragonblocksuper.technique.projectile.KiProjectileTechnique;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/** The patrol robot raises an arm and fires a slow stun bolt where its target was a moment ago. */
final class RobotBlastGoal extends WarningGoal {
    private static final int WARNING = 23;
    private static final int COOLDOWN = 80;
    private static final KiProjectileTechnique BOLT =
            new KiProjectileTechnique(0, COOLDOWN, 3, 0.6, 34, 0xFFC93C, 0, KiImpactType.DISSIPATE);

    private Vec3 mark;

    RobotBlastGoal(WildCreature creature) {
        super(creature, "blast", WARNING, 18, COOLDOWN, 4, 14);
    }

    @Override
    public void tick() {
        if (ticks < WARNING - 4 && target != null) {
            mark = target.position().add(0, target.getBbHeight() * 0.6, 0);
        }
        super.tick();
    }

    @Override
    protected void act(ServerLevel level, int since) {
        if (since != 0 || mark == null) {
            return;
        }
        // From the raised right hand.
        Vec3 hand = creature.position().add(aim.scale(0.7)).add(-aim.z * 0.4, creature.getBbHeight() * 0.62, aim.x * 0.4);
        var bolt = new KiProjectileEntity(level, creature, mark.subtract(hand), BOLT);
        bolt.setPos(hand);
        if (level.addFreshEntity(bolt)) {
            creature.playSound(ModSounds.KI_BLAST.get(), 0.7F, 1.4F);
        }
    }
}
