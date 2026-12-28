package com.equilibrium.player_level.mixin;

import com.equilibrium.block.crafting_table.ModCraftingScreenHandler;
import com.equilibrium.item.extend_item.BaseCoinItem;
import com.equilibrium.player_level.NegativeLevelHandler;
import com.mojang.authlib.GameProfile;
import net.minecraft.util.math.BlockPos;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.screen.PlayerScreenHandler;
import net.minecraft.inventory.CraftingResultInventory;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerPlayerEntity.class)
public abstract class ServerPlayerExperienceMixin extends PlayerEntity {
    protected ServerPlayerExperienceMixin(World world, BlockPos pos, float yaw, GameProfile gameProfile) {
        super(world, pos, yaw, gameProfile);
    }

    @Shadow private int syncedExperience;

    // 关闭保留物品时原版不复制经验，重生必须单独继承死亡时已结算的负经验。
    @Inject(method = "copyFrom", at = @At("TAIL"))
    private void copyNegativeExperience(ServerPlayerEntity oldPlayer, boolean alive, CallbackInfo ci) {
        if (!alive && oldPlayer.experienceLevel < 0) {
            NegativeLevelHandler.setNonPositiveExperience(this, oldPlayer.totalExperience);
        }
    }

    @Inject(method = {"setExperienceLevel", "setExperiencePoints"}, at = @At("TAIL"))
    private void updateNegativeCommandExperience(CallbackInfo ci) {
        if (this.totalExperience < 0 || this.experienceLevel < 0) {
            NegativeLevelHandler.updateExperienceAfterLevelCommand(this);
        }
    }

    // 原版用 -1 表示经验待同步，但 -1 也是合法的总经验值。
    @Inject(method = {"addExperience", "addExperienceLevels", "setExperienceLevel", "setExperiencePoints", "copyFrom"},
            at = @At("TAIL"))
    private void markExperienceForSync(CallbackInfo ci) {
        if (this.totalExperience == -1) this.syncedExperience = Integer.MIN_VALUE;
    }

    // 材料不变时，经验跨过硬币门槛也要刷新结果槽。
    @Inject(method = "playerTick", at = @At(value = "NEW",
            target = "Lnet/minecraft/network/packet/s2c/play/ExperienceBarUpdateS2CPacket;"))
    private void refreshCoinResult(CallbackInfo ci) {
        var handler = this.currentScreenHandler;
        if (!(handler instanceof PlayerScreenHandler || handler instanceof ModCraftingScreenHandler)) return;

        var input = handler.getSlot(1).inventory;
        if (input.isEmpty()) return;
        var result = handler.getSlot(0);
        if (!(result.inventory instanceof CraftingResultInventory inventory)) return;
        var recipe = inventory.getLastRecipe();
        if (recipe == null) return;

        var output = recipe.value().getResult(this.getWorld().getRegistryManager());
        if (output.getItem() instanceof BaseCoinItem && result.hasStack() != BaseCoinItem.canCraft(this, output)) {
            handler.onContentChanged(input);
        }
    }
}
