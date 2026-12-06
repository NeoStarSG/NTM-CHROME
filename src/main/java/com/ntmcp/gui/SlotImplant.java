package com.ntmcp.gui;

import com.ntmcp.implant.ImplantType;
import com.ntmcp.implant.ItemImplant;
import net.minecraft.inventory.IInventory;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;

/** Слот импланта: принимает только имплант своей категории. */
public class SlotImplant extends Slot {

    private final ImplantType type;

    public SlotImplant(IInventory inventory, int index, ImplantType type) {
        super(inventory, index, 0, 0); // координаты выставит окно (GuiImplants), оно знает размер экрана
        this.type = type;
    }

    public ImplantType getType() {
        return type;
    }

    @Override
    public boolean isItemValid(ItemStack stack) {
        return stack != null
                && stack.getItem() instanceof ItemImplant
                && ((ItemImplant) stack.getItem()).getImplantType() == type;
    }

    @Override
    public int getSlotStackLimit() {
        return 1;
    }
}
