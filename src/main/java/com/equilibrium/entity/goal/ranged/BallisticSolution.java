package com.equilibrium.entity.goal.ranged;

import net.minecraft.util.math.Vec3d;

/** 归一化前的发射方向，以及设置初速后再叠加的速度。 */
public record BallisticSolution(Vec3d direction, Vec3d velocityCorrection) {
}
