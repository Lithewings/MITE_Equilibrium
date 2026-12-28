package com.equilibrium.entity.goal.ranged;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/** direction 为未归一化的原始瞄准向量，保留发射点偏移和已有散布。 */
public record AimContext(Mob shooter, LivingEntity target, Vec3 direction, Vec3 targetVelocity) {
}
