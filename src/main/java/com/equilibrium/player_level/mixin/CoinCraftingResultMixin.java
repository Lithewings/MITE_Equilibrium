package com.equilibrium.player_level.mixin;

import com.equilibrium.item.coin.BaseCoinItem;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(CraftingMenu.class)
public abstract class CoinCraftingResultMixin {
    // 背包调用原版 slotChangedCraftingGrid，在写入结果槽并发包前过滤硬币。
    @ModifyExpressionValue(method = "slotChangedCraftingGrid", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/crafting/CraftingRecipe;assemble(Lnet/minecraft/world/item/crafting/RecipeInput;Lnet/minecraft/core/HolderLookup$Provider;)Lnet/minecraft/world/item/ItemStack;"))
    private static ItemStack filterInventoryCoin(ItemStack result, AbstractContainerMenu menu, Level level, Player player) {
        if (menu instanceof InventoryMenu && !BaseCoinItem.canCraft(player, result)) {
            return ItemStack.EMPTY;
        }
        return result;
    }
}
