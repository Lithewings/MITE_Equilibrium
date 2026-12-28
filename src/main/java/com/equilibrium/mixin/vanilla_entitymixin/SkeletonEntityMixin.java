package com.equilibrium.mixin.vanilla_entitymixin;

import com.equilibrium.entity.goal.SkeletonBowAttackGoal;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.goal.BowAttackGoal;
import org.spongepowered.asm.mixin.Final;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.ai.RangedAttackMob;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.mob.AbstractSkeletonEntity;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.projectile.PersistentProjectileEntity;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import static com.equilibrium.util.XpHashMap.getXpForLevel;

@Mixin(AbstractSkeletonEntity.class)
public abstract class SkeletonEntityMixin extends HostileEntity implements RangedAttackMob {

    @Override
    public int getXpToDrop(){
        return getXpForLevel(1);
    }

    protected SkeletonEntityMixin(EntityType<? extends HostileEntity> entityType, World world) {
        super(entityType, world);
    }

    @Inject(method = "<init>", at = @At("TAIL"))
    protected void AbstractSkeletonEntity(EntityType entityType, World world, CallbackInfo ci) {
        this.getAttributeInstance(EntityAttributes.GENERIC_MAX_HEALTH).setBaseValue(4);
        this.getAttributeInstance(EntityAttributes.GENERIC_FALL_DAMAGE_MULTIPLIER).setBaseValue(16);
    }

    @Shadow
    @Final
    private BowAttackGoal<AbstractSkeletonEntity> bowAttackGoal;

    // 只替换普通骷髅持有的实例。换武器和读档仍由原版 updateAttackType 负责。
    @ModifyExpressionValue(method = "<init>", at = @At(value = "NEW",
            target = "net/minecraft/entity/ai/goal/BowAttackGoal"))
    private BowAttackGoal<AbstractSkeletonEntity> miteequilibrium$bowGoal(BowAttackGoal<AbstractSkeletonEntity> original) {
        return this.getType() == EntityType.SKELETON
                ? new SkeletonBowAttackGoal<>((AbstractSkeletonEntity) (Object) this) : original;
    }

    // ActiveTargetGoal 构造时会缓存搜索距离。
    @Inject(method = "initGoals", at = @At("HEAD"))
    private void miteequilibrium$archerRange(CallbackInfo ci) {
        if (this.getType() == EntityType.SKELETON) {
            this.getAttributeInstance(EntityAttributes.GENERIC_FOLLOW_RANGE).setBaseValue(SkeletonBowAttackGoal.RANGE);
        }
    }

    @WrapOperation(method = "shootAt", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/entity/projectile/PersistentProjectileEntity;setVelocity(DDDFF)V"))
    private void miteequilibrium$aim(PersistentProjectileEntity arrow, double x, double y, double z,
                                     float speed, float spread, Operation<Void> original, LivingEntity target, float pull) {
        if (this.bowAttackGoal instanceof SkeletonBowAttackGoal<?> goal) {
            goal.aim(arrow, target, speed, spread);
        } else {
            original.call(arrow, x, y, z, speed, spread);
        }
    }

    @Inject(method = "getHardAttackInterval", at = @At("HEAD"), cancellable = true)
    protected void getHardAttackInterval(CallbackInfoReturnable<Integer> cir) {
        cir.setReturnValue(SkeletonBowAttackGoal.HARD_COOLDOWN_TICKS);
    }

    @Inject(method = "getRegularAttackInterval", at = @At("HEAD"), cancellable = true)
    protected void getRegularAttackInterval(CallbackInfoReturnable<Integer> cir) {
        cir.setReturnValue(SkeletonBowAttackGoal.REGULAR_COOLDOWN_TICKS);
    }

}
