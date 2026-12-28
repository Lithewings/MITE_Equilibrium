package com.equilibrium.player_level.mixin;

import com.equilibrium.player_level.NegativeLevelHandler;
import com.equilibrium.player_level.PlayerDeathPenalty;
import com.equilibrium.player_level.PlayerExperienceCurve;
import com.equilibrium.player_level.PlayerExperienceHelper;
import com.equilibrium.server_and_client.server.persistent_state.StateSaverAndLoader;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.ref.LocalIntRef;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Player.class)
public abstract class PlayerExperienceMixin extends LivingEntity {
    protected PlayerExperienceMixin(EntityType<? extends LivingEntity> entityType, Level world) {
        super(entityType, world);
    }

    @Shadow protected abstract void destroyVanishingCursedItems();

    @Override
    public void dropEquipment() {
        super.dropEquipment();
        var player = (Player) (Object) this;
        var serverState = StateSaverAndLoader.getServerState(this.getServer());
        // ServerPlayerEntityMixin 已在死亡开始时累加本存档的死亡次数。
        boolean firstDeath = serverState.playerDeathTimes == 1;
        int level = PlayerExperienceHelper.getLevel(player);
        boolean keepInventory = PlayerDeathPenalty.shouldKeepInventory(level, firstDeath);
        this.level().getGameRules().getRule(GameRules.RULE_KEEPINVENTORY).set(keepInventory, this.getServer());
        if (!keepInventory) {
            this.destroyVanishingCursedItems();
            player.getInventory().dropAll();
        }
        PlayerDeathPenalty.applyDeathPenalty(player, firstDeath);
    }

    // 先让 NeoForge 事件决定实际收支。跨零时将余量交回当前调用，避免再次发布经验事件。
    @Inject(method = "giveExperiencePoints", cancellable = true, at = @At(value = "INVOKE_ASSIGN",
            target = "Lnet/neoforged/neoforge/event/entity/player/PlayerXpEvent$XpChange;getAmount()I", remap = false))
    private void handleNegativeExperience(CallbackInfo ci, @Local(argsOnly = true) LocalIntRef amount) {
        var player = (Player) (Object) this;
        if (PlayerExperienceHelper.getLevel(player) >= 0) return;
        int remainder = NegativeLevelHandler.addExperienceWhileNegative(player, amount.get());
        if (remainder == 0) ci.cancel();
        else amount.set(remainder);
    }

    @Inject(method = "giveExperienceLevels", cancellable = true, at = @At(value = "INVOKE_ASSIGN",
            target = "Lnet/neoforged/neoforge/event/entity/player/PlayerXpEvent$LevelChange;getLevels()I", remap = false))
    private void handleNegativeLevels(int levels, CallbackInfo ci) {
        var player = (Player) (Object) this;
        if (PlayerExperienceHelper.getLevel(player) >= 0) return;
        NegativeLevelHandler.addLevelsWhileNegative(player, levels);
        ci.cancel();
    }

    @Inject(method = "getXpNeededForNextLevel", at = @At("HEAD"), cancellable = true)
    private void getNextLevelExperience(CallbackInfoReturnable<Integer> cir) {
        int level = PlayerExperienceHelper.getLevel((Player) (Object) this);
        cir.setReturnValue(PlayerExperienceCurve.getNextLevelExperience(level));
    }
}
