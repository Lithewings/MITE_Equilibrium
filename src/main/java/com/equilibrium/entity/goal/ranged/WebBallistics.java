package com.equilibrium.entity.goal.ranged;

import net.minecraft.util.math.Vec3d;

public final class WebBallistics implements BallisticStrategy {

    private static final double AIM_LIFT_PER_BLOCK = 0.2;

    @Override
    public BallisticSolution solve(AimContext context, Vec3d lead) {
        Vec3d direction = context.direction().add(lead);
        double lift = direction.horizontalLength() * AIM_LIFT_PER_BLOCK;
        return new BallisticSolution(direction.add(0, lift, 0), Vec3d.ZERO);
    }
}
