package com.equilibrium.player_level.mixin;

import com.equilibrium.block.crafting_table.ModCraftingScreenHandler;
import com.equilibrium.item.coin.BaseCoinItem;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.ClickType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractContainerMenu.class)
public abstract class CoinCraftingCostMixin {
    // 取出前再次校验，避免客户端预扣和服务端发放过期的合成结果。
    @Inject(method = "doClick", at = @At("HEAD"), cancellable = true)
    private void checkCoinCost(int slotIndex, int button, ClickType actionType, Player player, CallbackInfo ci) {
        if (slotIndex != 0) return;
        AbstractContainerMenu menu = (AbstractContainerMenu) (Object) this;
        if (!(menu instanceof InventoryMenu || menu instanceof ModCraftingScreenHandler)) return;

        Slot result = menu.getSlot(0);
        if (!BaseCoinItem.canCraft(player, result.getItem())) {
            result.set(ItemStack.EMPTY);
            ci.cancel();
        }
    }
}
