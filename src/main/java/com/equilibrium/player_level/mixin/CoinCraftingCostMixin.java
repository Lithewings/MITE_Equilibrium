package com.equilibrium.player_level.mixin;

import com.equilibrium.block.crafting_table.ModCraftingScreenHandler;
import com.equilibrium.item.extend_item.BaseCoinItem;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.PlayerScreenHandler;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ScreenHandler.class)
public abstract class CoinCraftingCostMixin {
    // 取出前再次校验，避免客户端预扣和服务端发放过期的合成结果。
    @Inject(method = "internalOnSlotClick", at = @At("HEAD"), cancellable = true)
    private void checkCoinCost(int slotIndex, int button, SlotActionType actionType, PlayerEntity player, CallbackInfo ci) {
        if (slotIndex != 0) return;
        ScreenHandler handler = (ScreenHandler) (Object) this;
        if (!(handler instanceof PlayerScreenHandler || handler instanceof ModCraftingScreenHandler)) return;

        Slot result = handler.getSlot(0);
        if (!BaseCoinItem.canCraft(player, result.getStack())) {
            result.setStack(ItemStack.EMPTY);
            ci.cancel();
        }
    }
}
