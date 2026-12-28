package com.equilibrium.player_level.mixin;

import com.equilibrium.item.extend_item.BaseCoinItem;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.CraftingScreenHandler;
import net.minecraft.screen.PlayerScreenHandler;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(CraftingScreenHandler.class)
public abstract class CoinCraftingResultMixin {
    // 背包调用原版 updateResult，在写入结果槽并发包前过滤硬币。
    @ModifyExpressionValue(method = "updateResult", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/recipe/CraftingRecipe;craft(Lnet/minecraft/recipe/input/RecipeInput;Lnet/minecraft/registry/RegistryWrapper$WrapperLookup;)Lnet/minecraft/item/ItemStack;"))
    private static ItemStack filterInventoryCoin(ItemStack result, ScreenHandler handler, World world, PlayerEntity player) {
        if (handler instanceof PlayerScreenHandler && !BaseCoinItem.canCraft(player, result)) {
            return ItemStack.EMPTY;
        }
        return result;
    }
}
