package com.equilibrium.entity.goal.ranged;

import net.minecraft.world.phys.Vec3;

@FunctionalInterface
public interface BallisticStrategy {

    BallisticSolution solve(AimContext context, Vec3 lead);
}
