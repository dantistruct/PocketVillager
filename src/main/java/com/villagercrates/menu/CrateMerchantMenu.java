package com.villagercrates.menu;

import com.villagercrates.block.entity.VillagerCrateBlockEntity;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Custom MerchantMenu for VillagerCrateBlockEntity.
 * Vanilla MerchantMenu.playTradeSound() casts the Merchant to Entity during Shift+Click quickMoveStack,
 * throwing a ClassCastException for BlockEntity merchants and aborting bulk stack trades after 1 trade.
 */
public class CrateMerchantMenu extends MerchantMenu {
    private final VillagerCrateBlockEntity crate;

    public CrateMerchantMenu(int syncId, Inventory playerInventory, VillagerCrateBlockEntity crate) {
        super(syncId, playerInventory, crate);
        this.crate = crate;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (index != 2) {
            return super.quickMoveStack(player, index);
        }

        ItemStack result = ItemStack.EMPTY;
        Slot slot = this.slots.get(index);
        if (slot != null && slot.hasItem()) {
            ItemStack slotStack = slot.getItem();
            result = slotStack.copy();

            if (!this.moveItemStackTo(slotStack, 3, 39, true)) {
                return ItemStack.EMPTY;
            }

            slot.onQuickCraft(slotStack, result);

            Level level = this.crate.getLevel();
            if (level != null && !level.isClientSide()) {
                level.playSound(
                        null,
                        this.crate.getBlockPos(),
                        this.crate.getNotifyTradeSound(),
                        SoundSource.NEUTRAL,
                        1.0f,
                        1.0f
                );
            }

            if (slotStack.isEmpty()) {
                slot.setByPlayer(ItemStack.EMPTY);
            } else {
                slot.setChanged();
            }

            if (slotStack.getCount() == result.getCount()) {
                return ItemStack.EMPTY;
            }

            slot.onTake(player, slotStack);
        }
        return result;
    }
}
