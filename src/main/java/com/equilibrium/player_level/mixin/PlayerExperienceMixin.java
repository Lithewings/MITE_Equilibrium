package com.equilibrium.player_level.mixin;

import com.equilibrium.player_level.NegativeLevelHandler;
import com.equilibrium.player_level.PlayerDeathPenalty;
import com.equilibrium.player_level.PlayerExperienceCurve;
import com.equilibrium.player_level.PlayerExperienceHelper;
import com.equilibrium.server_and_client.server.persistent_state.StateSaverAndLoader;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.world.GameRules;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PlayerEntity.class)
public abstract class PlayerExperienceMixin extends LivingEntity {
    protected PlayerExperienceMixin(EntityType<? extends LivingEntity> entityType, World world) {
        super(entityType, world);
    }

    @Shadow protected abstract void vanishCursedItems();

    @Override
    public void dropInventory() {
        super.dropInventory();
        var player = (PlayerEntity) (Object) this;
        var serverState = StateSaverAndLoader.getServerState(this.getServer());
        // ServerPlayerEntityMixin 已在死亡开始时累加本存档的死亡次数。
        boolean firstDeath = serverState.playerDeathTimes == 1;
        int level = PlayerExperienceHelper.getLevel(player);
        boolean keepInventory = PlayerDeathPenalty.shouldKeepInventory(level, firstDeath);
        this.getWorld().getGameRules().get(GameRules.KEEP_INVENTORY).set(keepInventory, this.getServer());
        if (!keepInventory) {
            this.vanishCursedItems();
            player.getInventory().dropAll();
        }
        PlayerDeathPenalty.applyDeathPenalty(player, firstDeath);
    }

    @Inject(method = "addExperience", at = @At("HEAD"), cancellable = true)
    private void handleNegativeExperience(int amount, CallbackInfo ci) {
        var player = (PlayerEntity) (Object) this;
        if (PlayerExperienceHelper.getLevel(player) >= 0) return;
        // 跨零时玩家已回到 0 级，只有余量重新进入原版流程，避免重复计分。
        int remainder = NegativeLevelHandler.addExperienceWhileNegative(player, amount);
        if (remainder > 0) player.addExperience(remainder);
        ci.cancel();
    }

    @Inject(method = "addExperienceLevels", at = @At("HEAD"), cancellable = true)
    private void handleNegativeLevels(int levels, CallbackInfo ci) {
        var player = (PlayerEntity) (Object) this;
        if (PlayerExperienceHelper.getLevel(player) >= 0) return;
        NegativeLevelHandler.addLevelsWhileNegative(player, levels);
        ci.cancel();
    }

    @Inject(method = "getNextLevelExperience", at = @At("HEAD"), cancellable = true)
    private void getNextLevelExperience(CallbackInfoReturnable<Integer> cir) {
        int level = PlayerExperienceHelper.getLevel((PlayerEntity) (Object) this);
        cir.setReturnValue(PlayerExperienceCurve.getNextLevelExperience(level));
    }
}
