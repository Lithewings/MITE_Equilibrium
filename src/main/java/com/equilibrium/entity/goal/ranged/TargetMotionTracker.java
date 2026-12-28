package com.equilibrium.entity.goal.ranged;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** 只用连续可见的两个服务端 tick 估算水平位移，避免依赖玩家的速度字段。 */
public final class TargetMotionTracker {

    // 单轴一刻内移动过远时，按传送处理。发射预判和蛛网落地预判共用这一限制。
    private static final double MAX_MOVEMENT_PER_TICK = 1.0;

    private LivingEntity lastTarget;
    private long lastTick;
    private Vec3 lastPosition;
    private Vec3 velocity = Vec3.ZERO;

    public static Vec3 horizontalVelocity(double dx, double dz) {
        double x = Math.abs(dx) <= MAX_MOVEMENT_PER_TICK ? dx : 0.0;
        double z = Math.abs(dz) <= MAX_MOVEMENT_PER_TICK ? dz : 0.0;
        return new Vec3(x, 0.0, z);
    }

    boolean observe(LivingEntity target) {
        long currentTick = target.level().getGameTime();
        boolean targetChanged = this.lastTarget != target;
        if (!targetChanged && currentTick == this.lastTick) {
            return false;
        }

        // 更换目标或中间漏了一刻时，先记下位置，等下一刻再计算位移。
        if (targetChanged || currentTick != this.lastTick + 1) {
            this.velocity = Vec3.ZERO;
        } else {
            double dx = target.getX() - this.lastPosition.x;
            double dz = target.getZ() - this.lastPosition.z;
            this.velocity = horizontalVelocity(dx, dz);
        }

        this.lastTarget = target;
        this.lastTick = currentTick;
        this.lastPosition = target.position();
        return targetChanged;
    }

    Vec3 velocityOf(LivingEntity target) {
        if (target != this.lastTarget || this.lastTick != target.level().getGameTime()) {
            return Vec3.ZERO;
        }
        return this.velocity;
    }

    void reset() {
        this.lastTarget = null;
        this.lastPosition = null;
        this.velocity = Vec3.ZERO;
    }
}
