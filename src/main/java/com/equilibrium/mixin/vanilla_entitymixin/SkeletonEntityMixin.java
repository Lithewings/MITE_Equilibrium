package com.equilibrium.mixin.vanilla_entitymixin;

import com.equilibrium.entity.goal.SkeletonBowAttackGoal;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.RangedBowAttackGoal;
import org.spongepowered.asm.mixin.Final;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.AbstractSkeleton;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import static com.equilibrium.util.XpHashMap.getXpForLevel;

@Mixin(AbstractSkeleton.class)
public abstract class SkeletonEntityMixin extends Monster implements RangedAttackMob {

    @Override
    public int getBaseExperienceReward(){
        return getXpForLevel(1);
    }

    protected SkeletonEntityMixin(EntityType<? extends Monster> entityType, Level world) {
        super(entityType, world);
    }

    @Inject(method = "<init>", at = @At("TAIL"))
    protected void AbstractSkeletonEntity(EntityType entityType, Level world, CallbackInfo ci) {
        this.getAttribute(Attributes.MAX_HEALTH).setBaseValue(4);
        this.getAttribute(Attributes.FALL_DAMAGE_MULTIPLIER).setBaseValue(16);
    }

    @Shadow
    @Final
    private RangedBowAttackGoal<AbstractSkeleton> bowGoal;

    // 只替换普通骷髅持有的实例。换武器和读档仍由原版 reassessWeaponGoal 负责。
    @ModifyExpressionValue(method = "<init>", at = @At(value = "NEW",
            target = "net/minecraft/world/entity/ai/goal/RangedBowAttackGoal"))
    private RangedBowAttackGoal<AbstractSkeleton> miteequilibrium$bowGoal(RangedBowAttackGoal<AbstractSkeleton> original) {
        return this.getType() == EntityType.SKELETON
                ? new SkeletonBowAttackGoal<>((AbstractSkeleton) (Object) this) : original;
    }

    // NearestAttackableTargetGoal 构造时会缓存搜索距离。
    @Inject(method = "registerGoals", at = @At("HEAD"))
    private void miteequilibrium$archerRange(CallbackInfo ci) {
        if (this.getType() == EntityType.SKELETON) {
            this.getAttribute(Attributes.FOLLOW_RANGE).setBaseValue(SkeletonBowAttackGoal.RANGE);
        }
    }

    @WrapOperation(method = "performRangedAttack", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/projectile/AbstractArrow;shoot(DDDFF)V"))
    private void miteequilibrium$aim(AbstractArrow arrow, double x, double y, double z,
                                     float speed, float spread, Operation<Void> original, LivingEntity target, float pull) {
        if (this.bowGoal instanceof SkeletonBowAttackGoal<?> goal) {
            goal.aim(arrow, target, speed, spread);
        } else {
            original.call(arrow, x, y, z, speed, spread);
        }
    }

    @Inject(method = "getHardAttackInterval", at = @At("HEAD"), cancellable = true)
    protected void getHardAttackInterval(CallbackInfoReturnable<Integer> cir) {
        cir.setReturnValue(SkeletonBowAttackGoal.HARD_COOLDOWN_TICKS);
    }

    @Inject(method = "getAttackInterval", at = @At("HEAD"), cancellable = true)
    protected void getRegularAttackInterval(CallbackInfoReturnable<Integer> cir) {
        cir.setReturnValue(SkeletonBowAttackGoal.REGULAR_COOLDOWN_TICKS);
    }

}
