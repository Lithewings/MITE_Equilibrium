package com.equilibrium.entity.goal.ranged;

import net.minecraft.util.math.Vec3d;

public final class ArrowBallistics implements BallisticStrategy {

    private static final double AIM_LIFT_PER_BLOCK = 0.2;
    private static final double LONG_RANGE = 24.0;
    private static final double HEIGHT_THRESHOLD = 5.0;

    @Override
    public BallisticSolution solve(AimContext context, Vec3d lead) {
        Vec3d direction = context.direction().add(lead);
        double distanceSquared = direction.horizontalLengthSquared();
        double heightDifference = context.target().getY() - context.shooter().getY();

        // 抬高瞄准点会改变发射角度，下面的补偿则直接改变箭的垂直初速度。
        double lift = Math.sqrt(distanceSquared) * AIM_LIFT_PER_BLOCK;
        double correction = getVerticalCorrection(distanceSquared, heightDifference);
        return new BallisticSolution(direction.add(0, lift, 0), new Vec3d(0, correction, 0));
    }

    private static double getVerticalCorrection(double distanceSquared, double heightDifference) {
        // R196 的经验公式使用水平距离的平方。近处压低，远处抬高。
        double factor = distanceSquared * 0.0005;
        double correction = factor * factor - 0.05;

        if (distanceSquared > LONG_RANGE * LONG_RANGE) {
            correction += 0.06;
        }
        if (heightDifference > HEIGHT_THRESHOLD) {
            correction += (heightDifference - HEIGHT_THRESHOLD) * 0.025 * (1.2 - factor);
        }
        return correction;
    }
}
