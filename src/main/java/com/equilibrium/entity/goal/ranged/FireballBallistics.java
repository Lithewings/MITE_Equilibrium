package com.equilibrium.entity.goal.ranged;

import net.minecraft.util.math.Vec3d;

public final class FireballBallistics implements BallisticStrategy {

    @Override
    public BallisticSolution solve(AimContext context, Vec3d lead) {
        // 保留原版的散布、发射点和加速度，交给火球 Goal 归一化。
        return new BallisticSolution(context.direction().add(lead), Vec3d.ZERO);
    }
}
