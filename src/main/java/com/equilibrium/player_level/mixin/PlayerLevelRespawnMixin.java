package com.equilibrium.player_level.mixin;

import com.equilibrium.player_level.PlayerExperienceHelper;
import net.minecraft.entity.Entity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.server.PlayerManager;
import net.minecraft.server.network.ServerPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PlayerManager.class)
public abstract class PlayerLevelRespawnMixin {
    @Inject(method = "respawnPlayer", at = @At("TAIL"), cancellable = true)
    private void applyRespawnEffects(ServerPlayerEntity player, boolean alive, Entity.RemovalReason removalReason, CallbackInfoReturnable<ServerPlayerEntity> cir) {
        ServerPlayerEntity serverPlayerEntity = cir.getReturnValue();
        if (PlayerExperienceHelper.getTotalExperience(serverPlayerEntity) <= 0) {
            serverPlayerEntity.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, 1200, 2), null);
            serverPlayerEntity.addStatusEffect(new StatusEffectInstance(StatusEffects.SATURATION, 1200, 2), null);
            serverPlayerEntity.addStatusEffect(new StatusEffectInstance(StatusEffects.FIRE_RESISTANCE, 1200), null);
            serverPlayerEntity.addStatusEffect(new StatusEffectInstance(StatusEffects.WEAKNESS, 1200, 2), null);
            cir.setReturnValue(serverPlayerEntity);
        }
    }
}
