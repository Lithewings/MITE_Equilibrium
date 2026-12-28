package com.equilibrium.entity.goal.ranged;

import net.minecraft.world.phys.Vec3;

public final class WebBallistics implements BallisticStrategy {

    private static final double AIM_LIFT_PER_BLOCK = 0.2;

    @Override
    public BallisticSolution solve(AimContext context, Vec3 lead) {
        Vec3 direction = context.direction().add(lead);
        double lift = direction.horizontalDistance() * AIM_LIFT_PER_BLOCK;
        return new BallisticSolution(direction.add(0, lift, 0), Vec3.ZERO);
    }
}
