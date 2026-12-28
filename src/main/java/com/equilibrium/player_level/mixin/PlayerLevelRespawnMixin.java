package com.equilibrium.player_level.mixin;

import com.equilibrium.player_level.PlayerExperienceHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PlayerList.class)
public abstract class PlayerLevelRespawnMixin {
    @Inject(method = "respawn", at = @At("TAIL"), cancellable = true)
    private void applyRespawnEffects(ServerPlayer player, boolean alive, Entity.RemovalReason removalReason, CallbackInfoReturnable<ServerPlayer> cir) {
        ServerPlayer serverPlayerEntity = cir.getReturnValue();
        if (PlayerExperienceHelper.getTotalExperience(serverPlayerEntity) <= 0) {
            serverPlayerEntity.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 1200, 2), null);
            serverPlayerEntity.addEffect(new MobEffectInstance(MobEffects.SATURATION, 1200, 2), null);
            serverPlayerEntity.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 1200), null);
            serverPlayerEntity.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 1200, 2), null);
            cir.setReturnValue(serverPlayerEntity);
        }
    }
}
