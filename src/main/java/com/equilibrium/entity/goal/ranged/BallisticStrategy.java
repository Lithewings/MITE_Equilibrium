package com.equilibrium.entity.goal.ranged;

import net.minecraft.util.math.Vec3d;

@FunctionalInterface
public interface BallisticStrategy {

    BallisticSolution solve(AimContext context, Vec3d lead);
}
