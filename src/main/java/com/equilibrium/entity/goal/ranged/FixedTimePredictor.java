package com.equilibrium.entity.goal.ranged;

import net.minecraft.util.math.Vec3d;

public record FixedTimePredictor(int ticks) implements TargetPredictor {

    @Override
    public Vec3d predictLead(AimContext context) {
        return context.targetVelocity().multiply(this.ticks);
    }
}
