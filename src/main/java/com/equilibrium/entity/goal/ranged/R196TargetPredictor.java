package com.equilibrium.entity.goal.ranged;

import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.util.math.Vec3d;

public record R196TargetPredictor(
        double exponent, double multiplier, double maxRandomFactor, boolean horizontalOnly
) implements TargetPredictor {

    // 依次为距离平方的指数、预判时间倍率、随机倍率上限、是否只计算水平距离。
    public static final R196TargetPredictor SKELETON = new R196TargetPredictor(0.44, 1.0, 1.5, true);
    public static final R196TargetPredictor BLAZE = new R196TargetPredictor(0.42, 2.0, 1.0, false);
    public static final R196TargetPredictor GHAST = new R196TargetPredictor(0.44, 1.0, 1.5, false);

    @Override
    public Vec3d predictLead(AimContext context) {
        MobEntity shooter = context.shooter();
        LivingEntity target = context.target();

        double dx = target.getX() - shooter.getX();
        double dy = this.horizontalOnly ? 0.0 : target.getBodyY(0.5) - shooter.getBodyY(0.5);
        double dz = target.getZ() - shooter.getZ();
        double distanceSquared = dx * dx + dy * dy + dz * dz;

        // 烈焰人把超过 1 的随机数都算作 1，因此约一半的小火球取完整提前量。
        double randomFactor = Math.min(0.5 + shooter.getRandom().nextFloat(), this.maxRandomFactor);
        double predictionTicks = Math.pow(distanceSquared, this.exponent) * this.multiplier * randomFactor;
        return context.targetVelocity().multiply(predictionTicks);
    }
}
