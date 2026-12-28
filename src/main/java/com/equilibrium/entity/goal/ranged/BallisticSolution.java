package com.equilibrium.entity.goal.ranged;

import net.minecraft.world.phys.Vec3;

/** 归一化前的发射方向，以及设置初速后再叠加的速度。 */
public record BallisticSolution(Vec3 direction, Vec3 velocityCorrection) {
}
