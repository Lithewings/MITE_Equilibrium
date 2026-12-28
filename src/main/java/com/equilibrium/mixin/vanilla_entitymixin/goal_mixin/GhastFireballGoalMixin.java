package com.equilibrium.mixin.vanilla_entitymixin.goal_mixin;

import com.equilibrium.entity.goal.ranged.FireballBallistics;
import com.equilibrium.entity.goal.ranged.R196TargetPredictor;
import com.equilibrium.entity.goal.ranged.RangedAimController;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReceiver;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Ghast;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "net.minecraft.world.entity.monster.Ghast$GhastShootFireballGoal")
public abstract class GhastFireballGoalMixin {

    @Shadow
    @Final
    private Ghast ghast;

    @Unique
    private final RangedAimController miteequilibrium$aimController =
            new RangedAimController(R196TargetPredictor.GHAST, new FireballBallistics());

    @ModifyExpressionValue(method = "tick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/monster/Ghast;hasLineOfSight(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean miteequilibrium$observe(boolean visible) {
        this.miteequilibrium$aimController.observe(visible ? this.ghast.getTarget() : null);
        return visible;
    }

    @ModifyReceiver(method = "tick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/phys/Vec3;normalize()Lnet/minecraft/world/phys/Vec3;"))
    private Vec3 miteequilibrium$lead(Vec3 direction) {
        LivingEntity target = this.ghast.getTarget();
        if (target == null) {
            return direction;
        }

        // 在原版归一化方向之前加上提前量，保留原版的发射节奏。
        return this.miteequilibrium$aimController.aim(this.ghast, target, direction).direction();
    }

    @Inject(method = "stop", at = @At("HEAD"))
    private void miteequilibrium$reset(CallbackInfo ci) {
        this.miteequilibrium$aimController.reset();
    }
}
