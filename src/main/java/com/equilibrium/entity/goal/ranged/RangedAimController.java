package com.equilibrium.entity.goal.ranged;

import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.util.math.Vec3d;

/** 每个攻击 Goal 独占一个实例，只有发射时才计算随机提前量。 */
public final class RangedAimController {

    private final TargetMotionTracker tracker = new TargetMotionTracker();
    private final TargetPredictor predictor;
    private final BallisticStrategy ballistics;

    public RangedAimController(TargetPredictor predictor, BallisticStrategy ballistics) {
        this.predictor = predictor;
        this.ballistics = ballistics;
    }

    // 首次看到目标或切换目标时返回 true，骷髅据此重新拉弓。
    public boolean observe(LivingEntity target) {
        if (target == null || !target.isAlive()) {
            this.reset();
            return false;
        }
        return this.tracker.observe(target);
    }

    public BallisticSolution aim(MobEntity shooter, LivingEntity target, Vec3d direction) {
        Vec3d targetVelocity = this.tracker.velocityOf(target);
        AimContext context = new AimContext(shooter, target, direction, targetVelocity);

        Vec3d lead = this.predictor.predictLead(context);
        return this.ballistics.solve(context, lead);
    }

    public void reset() {
        this.tracker.reset();
    }
}
