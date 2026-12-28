package com.equilibrium.entity.goal.ranged;

import net.minecraft.world.phys.Vec3;

@FunctionalInterface
public interface TargetPredictor {

    /** 返回以方块为单位的提前量，由弹道策略叠加到原始方向上。 */
    Vec3 predictLead(AimContext context);
}
