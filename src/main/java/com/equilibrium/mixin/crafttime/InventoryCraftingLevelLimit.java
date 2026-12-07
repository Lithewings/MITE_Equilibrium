package com.equilibrium.mixin.crafttime;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import static com.equilibrium.util.SharedConstant.INVALID_CRAFTING_TEXT;

import net.minecraft.client.gui.screens.inventory.EffectRenderingInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.recipebook.RecipeBookComponent;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

@Mixin(InventoryScreen.class)
//不再涉及合成耗时操作
public abstract class InventoryCraftingLevelLimit extends EffectRenderingInventoryScreen<InventoryMenu> {

	public InventoryCraftingLevelLimit(InventoryMenu screenHandler, Inventory playerInventory, Component text) {
		super(screenHandler, playerInventory, text);
	}

	@Final
	@Shadow
	private RecipeBookComponent recipeBookComponent;

	@Inject(method = "slotClicked", at = @At("HEAD"), cancellable = true)
	public void onMouseClick(Slot slot, int invSlot, int clickData, ClickType actionType,
			CallbackInfo info) {
		if (slot != null) {
			invSlot = slot.index;
		}
		if (invSlot == 0) {
			ItemStack resultItemStack = this.menu.getSlot(0).getItem();
			if (resultItemStack.get(DataComponents.LORE) != null) {
				for (Component text : resultItemStack.get(DataComponents.LORE).lines()) {
					if (text.contains(INVALID_CRAFTING_TEXT)) {
						info.cancel();
						return;
					}
				}
			}
		}
		this.recipeBookComponent.slotClicked(slot);
	}
}
