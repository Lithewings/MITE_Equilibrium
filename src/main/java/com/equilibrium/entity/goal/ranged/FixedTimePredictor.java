package com.equilibrium.entity.goal.ranged;

import net.minecraft.world.phys.Vec3;

public record FixedTimePredictor(int ticks) implements TargetPredictor {

    @Override
    public Vec3 predictLead(AimContext context) {
        return context.targetVelocity().scale(this.ticks);
    }
}
