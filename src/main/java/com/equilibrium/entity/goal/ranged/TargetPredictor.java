package com.equilibrium.entity.goal.ranged;

import net.minecraft.util.math.Vec3d;

@FunctionalInterface
public interface TargetPredictor {

    /** 返回以方块为单位的提前量，由弹道策略叠加到原始方向上。 */
    Vec3d predictLead(AimContext context);
}
