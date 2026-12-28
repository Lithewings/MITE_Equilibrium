package com.equilibrium.entity.goal.ranged;

import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.util.math.Vec3d;

/** direction 为未归一化的原始瞄准向量，保留发射点偏移和已有散布。 */
public record AimContext(MobEntity shooter, LivingEntity target, Vec3d direction, Vec3d targetVelocity) {
}
