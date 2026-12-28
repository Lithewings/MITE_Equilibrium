package com.equilibrium.player_level.mixin;

import com.equilibrium.block.crafting_table.ModCraftingScreenHandler;
import com.equilibrium.item.coin.BaseCoinItem;
import com.equilibrium.player_level.NegativeLevelHandler;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerPlayer.class)
public abstract class ServerPlayerExperienceMixin extends Player {
    protected ServerPlayerExperienceMixin(Level world, BlockPos pos, float yaw, GameProfile gameProfile) {
        super(world, pos, yaw, gameProfile);
    }

    @Shadow private int lastSentExp;

    // 关闭保留物品时原版不复制经验，重生必须单独继承死亡时已结算的负经验。
    @Inject(method = "restoreFrom", at = @At("TAIL"))
    private void copyNegativeExperience(ServerPlayer oldPlayer, boolean alive, CallbackInfo ci) {
        if (!alive && oldPlayer.experienceLevel < 0) {
            NegativeLevelHandler.setNonPositiveExperience(this, oldPlayer.totalExperience);
        }
    }

    @Inject(method = {"setExperienceLevels", "setExperiencePoints"}, at = @At("TAIL"))
    private void updateNegativeCommandExperience(CallbackInfo ci) {
        if (this.totalExperience < 0 || this.experienceLevel < 0) {
            NegativeLevelHandler.updateExperienceAfterLevelCommand(this);
        }
    }

    // 原版用 -1 表示经验待同步，但 -1 也是合法的总经验值。
    @Inject(method = {"giveExperiencePoints", "giveExperienceLevels", "setExperienceLevels", "setExperiencePoints", "restoreFrom"},
            at = @At("TAIL"))
    private void markExperienceForSync(CallbackInfo ci) {
        if (this.totalExperience == -1) this.lastSentExp = Integer.MIN_VALUE;
    }

    // 材料不变时，经验跨过硬币门槛也要刷新结果槽。
    @Inject(method = "doTick", at = @At(value = "NEW",
            target = "Lnet/minecraft/network/protocol/game/ClientboundSetExperiencePacket;"))
    private void refreshCoinResult(CallbackInfo ci) {
        var handler = this.containerMenu;
        if (!(handler instanceof InventoryMenu || handler instanceof ModCraftingScreenHandler)) return;

        var input = handler.getSlot(1).container;
        if (input.isEmpty()) return;
        var result = handler.getSlot(0);
        if (!(result.container instanceof ResultContainer inventory)) return;
        var recipe = inventory.getRecipeUsed();
        if (recipe == null) return;

        var output = recipe.value().getResultItem(this.registryAccess());
        if (output.getItem() instanceof BaseCoinItem && result.hasItem() != BaseCoinItem.canCraft(this, output)) {
            handler.slotsChanged(input);
        }
    }
}
