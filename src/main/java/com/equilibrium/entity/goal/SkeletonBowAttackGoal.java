package com.equilibrium.entity.goal;

import com.equilibrium.entity.goal.ranged.ArrowBallistics;
import com.equilibrium.entity.goal.ranged.BallisticSolution;
import com.equilibrium.entity.goal.ranged.R196TargetPredictor;
import com.equilibrium.entity.goal.ranged.RangedAimController;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.RangedBowAttackGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.phys.Vec3;

/** 骷髅弓手共用原有的武器切换逻辑，在松弦时按 R196 的算法预判。 */
public final class SkeletonBowAttackGoal<T extends Monster & RangedAttackMob> extends RangedBowAttackGoal<T> {

    public static final float RANGE = 30.0F;
    private static final double RETREAT_DISTANCE = 7.5;
    private static final double MOVE_SPEED = 1.0;

    // 射完一箭先冷却，再重新拉弓。持续有视野时，两箭间隔为冷却时间加拉弓时间。
    public static final int HARD_COOLDOWN_TICKS = 20;
    public static final int REGULAR_COOLDOWN_TICKS = 40;
    private static final int DRAW_TICKS = 20;
    private static final float SPREAD_MULTIPLIER = 1.5F;

    private final T archer;
    private final RangedAimController aimController = new RangedAimController(
            R196TargetPredictor.SKELETON, new ArrowBallistics()
    );

    private int attackIntervalTicks = HARD_COOLDOWN_TICKS;
    private int cooldownTicks;

    public SkeletonBowAttackGoal(T archer) {
        super(archer, MOVE_SPEED, HARD_COOLDOWN_TICKS, RANGE);
        this.archer = archer;
    }

    @Override
    public void setMinAttackInterval(int intervalTicks) {
        this.attackIntervalTicks = intervalTicks;
    }

    @Override
    public boolean canContinueToUse() {
        return this.canUse() && this.archer.getTarget().isAlive();
    }

    @Override
    public void stop() {
        super.stop();
        this.archer.getNavigation().stop();
        this.cooldownTicks = 0;
        this.aimController.reset();
    }

    @Override
    public void tick() {
        LivingEntity target = this.archer.getTarget();
        if (target == null || !target.isAlive() || !this.isHoldingBow()) {
            return;
        }

        if (this.cooldownTicks > 0) {
            this.cooldownTicks--;
        }

        // 失去视野或超出射程时放下弓，继续寻路。
        this.archer.getLookControl().setLookAt(target, 30.0F, 30.0F);
        double distanceSquared = this.archer.distanceToSqr(target);
        if (distanceSquared > RANGE * RANGE || !this.archer.getSensing().hasLineOfSight(target)) {
            this.archer.stopUsingItem();
            this.aimController.reset();
            this.archer.getNavigation().moveTo(target, MOVE_SPEED);
            return;
        }

        // 近距离一边后退一边射箭。
        this.archer.getNavigation().stop();
        if (distanceSquared < RETREAT_DISTANCE * RETREAT_DISTANCE) {
            this.archer.getMoveControl().strafe(-1.0F, 0.0F);
        }

        boolean targetChanged = this.aimController.observe(target);
        if (targetChanged) {
            this.archer.stopUsingItem();
        }
        this.tickBow(target);
    }

    private void tickBow(LivingEntity target) {
        if (!this.archer.isUsingItem()) {
            if (this.cooldownTicks == 0) {
                this.archer.startUsingItem(ProjectileUtil.getWeaponHoldingHand(this.archer, item -> item instanceof BowItem));
            }
            return;
        }

        int drawTicks = this.archer.getTicksUsingItem();
        if (drawTicks >= DRAW_TICKS) {
            float pullProgress = BowItem.getPowerForTime(drawTicks);
            this.archer.stopUsingItem();
            this.archer.performRangedAttack(target, pullProgress);
            this.cooldownTicks = this.attackIntervalTicks;
        }
    }

    public void aim(AbstractArrow arrow, LivingEntity target, float speed, float spread) {
        Vec3 direction = new Vec3(
                target.getX() - this.archer.getX(),
                target.getY(1.0 / 3.0) - arrow.getY(),
                target.getZ() - this.archer.getZ()
        );

        // 在原版设置初速和散布之后，再叠加垂直速度补偿。
        BallisticSolution solution = this.aimController.aim(this.archer, target, direction);
        Vec3 shot = solution.direction();
        arrow.shoot(shot.x, shot.y, shot.z, speed, spread * SPREAD_MULTIPLIER);
        arrow.setDeltaMovement(arrow.getDeltaMovement().add(solution.velocityCorrection()));
    }
}
