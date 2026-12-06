package com.ntmcp.gui;

import com.ntmcp.core.CyberPlayerProperties;
import com.ntmcp.implant.ImplantType;
import com.ntmcp.implant.ItemImplant;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;

/**
 * "Переходник": окно Майнкрафта умеет работать только с инвентарями (IInventory),
 * а наши импланты лежат в CyberPlayerProperties. Этот класс просто пересылает запросы туда.
 */
public class InventoryImplants implements IInventory {

    private final CyberPlayerProperties props;

    public InventoryImplants(CyberPlayerProperties props) {
        this.props = props;
    }

    @Override
    public int getSizeInventory() {
        return CyberPlayerProperties.SLOT_COUNT;
    }

    @Override
    public ItemStack getStackInSlot(int slot) {
        return props.getImplant(slot);
    }

    @Override
    public ItemStack decrStackSize(int slot, int amount) {
        ItemStack stack = props.getImplant(slot);
        if (stack == null) return null;
        props.setImplant(slot, null); // имплант всегда один, забираем целиком
        return stack;
    }

    @Override
    public ItemStack getStackInSlotOnClosing(int slot) {
        return null;
    }

    @Override
    public void setInventorySlotContents(int slot, ItemStack stack) {
        props.setImplant(slot, stack);
    }

    @Override
    public String getInventoryName() {
        return "container.ntmcp.implants";
    }

    @Override
    public boolean hasCustomInventoryName() {
        return false;
    }

    @Override
    public int getInventoryStackLimit() {
        return 1;
    }

    @Override
    public void markDirty() {}

    @Override
    public boolean isUseableByPlayer(EntityPlayer player) {
        return true;
    }

    @Override
    public void openInventory() {}

    @Override
    public void closeInventory() {}

    @Override
    public boolean isItemValidForSlot(int slot, ItemStack stack) {
        return stack != null
                && stack.getItem() instanceof ItemImplant
                && ((ItemImplant) stack.getItem()).getImplantType() == ImplantType.forSlot(slot);
    }
}
