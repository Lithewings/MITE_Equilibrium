package com.equilibrium.player_level.mixin;

import com.equilibrium.player_level.PlayerExperienceHelper;
import com.equilibrium.player_level.PlayerLevelBonus;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Slice;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import static net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE;
import static net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH;

@Mixin(Player.class)
public abstract class PlayerLevelAttributeMixin {
    // 在同一 tick 的自然回血判断前更新上限。
    @Inject(method = "tick", at = @At("HEAD"), order = 999)
    private void updateLevelHealth(CallbackInfo ci) {
        var player = (Player) (Object) this;
        int level = PlayerExperienceHelper.getLevel(player);
        player.getAttribute(MAX_HEALTH).setBaseValue(PlayerLevelBonus.getMaxHealth(level));
    }

    @Inject(method = "attack", at = @At("HEAD"))
    private void applyBaseAttackDamage(Entity target, CallbackInfo ci) {
        var player = (Player) (Object) this;
        int level = PlayerExperienceHelper.getLevel(player);
        player.getAttribute(ATTACK_DAMAGE).setBaseValue(PlayerLevelBonus.getBaseAttackDamage(level));
    }

    // 武器伤害已计入，附魔增伤仍单独存放。暴击会继续放大修正后的近战伤害。
    @ModifyVariable(method = "attack", ordinal = 0, at = @At(value = "STORE", ordinal = 0),
            slice = @Slice(from = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/item/Item;getAttackDamageBonus(Lnet/minecraft/world/entity/Entity;FLnet/minecraft/world/damagesource/DamageSource;)F")))
    private float applyNegativeLevelMeleePenalty(float damage) {
        int level = PlayerExperienceHelper.getLevel((Player) (Object) this);
        return damage * PlayerLevelBonus.getNegativeLevelMultiplier(level);
    }

    @Inject(method = "attack", at = @At("TAIL"))
    private void resetBaseAttackDamage(Entity target, CallbackInfo ci) {
        var player = (Player) (Object) this;
        player.getAttribute(ATTACK_DAMAGE).setBaseValue(1.0);
    }
}
