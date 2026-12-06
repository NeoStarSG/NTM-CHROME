package com.ntmcp.gui;

import com.ntmcp.core.CyberPlayerProperties;
import com.ntmcp.implant.ImplantType;
import com.ntmcp.implant.ItemImplant;
import com.ntmcp.network.PacketHandler;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.ICrafting;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;

/**
 * "Мозг" окна: живёт и на сервере, и на клиенте. Решает, какие слоты есть,
 * что можно положить, и синхронизирует содержимое между сервером и клиентом.
 *
 * Номера слотов:
 *   0 .. TOTAL_SLOTS-1        — импланты
 *   дальше 27 штук            — основной инвентарь игрока
 *   последние 9               — хотбар
 */
public class ContainerImplants extends Container {

    private final CyberPlayerProperties props;
    private float lastHumanity = -1F;
    private float lastMax = -1F;

    public ContainerImplants(EntityPlayer player, CyberPlayerProperties props) {
        this.props = props;
        InventoryImplants inv = new InventoryImplants(props);

        for (int i = 0; i < ImplantType.TOTAL_SLOTS; i++) {
            addSlotToContainer(new SlotImplant(inv, i, ImplantType.forSlot(i)));
        }
        // инвентарь игрока (координаты тоже выставит окно)
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlotToContainer(new Slot(player.inventory, col + row * 9 + 9, 0, 0));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlotToContainer(new Slot(player.inventory, col, 0, 0));
        }
    }

    public CyberPlayerProperties getProps() {
        return props;
    }

    @Override
    public boolean canInteractWith(EntityPlayer player) {
        return true;
    }

    /** Сервер каждый тик сверяет данные и, если что-то поменялось, шлёт клиенту. */
    @Override
    public void detectAndSendChanges() {
        super.detectAndSendChanges();
        float h = props.getHumanity();
        float m = props.getMaxHumanity();
        if (h != lastHumanity || m != lastMax) {
            for (Object o : this.crafters) {
                ICrafting crafting = (ICrafting) o;
                crafting.sendProgressBarUpdate(this, 0, Math.round(h * 10F));
                crafting.sendProgressBarUpdate(this, 1, Math.round(m * 10F));
            }
            lastHumanity = h;
            lastMax = m;
        }
    }

    /** Клиент получает числа от сервера (умножены на 10, чтобы пролезла дробная часть). */
    @Override
    @SideOnly(Side.CLIENT)
    public void updateProgressBar(int id, int value) {
        if (id == 0) {
            props.setHumanityDirect(value / 10F, props.getMaxHumanity());
        } else if (id == 1) {
            props.setHumanityDirect(props.getHumanity(), value / 10F);
        }
    }

    /** Shift+клик: имплант из инвентаря сам встаёт в нужную категорию и обратно. */
    @Override
    public ItemStack transferStackInSlot(EntityPlayer player, int index) {
        Slot slot = (Slot) this.inventorySlots.get(index);
        if (slot == null || !slot.getHasStack()) return null;

        ItemStack stack = slot.getStack();
        ItemStack original = stack.copy();

        if (index < ImplantType.TOTAL_SLOTS) {
            // из слота имплантов -> в инвентарь игрока
            if (!this.mergeItemStack(stack, ImplantType.TOTAL_SLOTS, this.inventorySlots.size(), true)) return null;
        } else {
            // из инвентаря -> в слоты своей категории
            if (!(stack.getItem() instanceof ItemImplant)) return null;
            ImplantType type = ((ItemImplant) stack.getItem()).getImplantType();
            int first = type.getFirstSlot();
            if (!this.mergeItemStack(stack, first, first + type.getSlotCount(), false)) return null;
        }

        if (stack.stackSize == 0) {
            slot.putStack(null);
        } else {
            slot.onSlotChanged();
        }
        if (stack.stackSize == original.stackSize) return null;
        slot.onPickupFromSlot(player, stack);
        return original;
    }

    /** Окно закрыли: сервер отправляет клиенту итоговый список имплантов (для эффектов вроде зума). */
    @Override
    public void onContainerClosed(EntityPlayer player) {
        super.onContainerClosed(player);
        if (!player.worldObj.isRemote) {
            PacketHandler.syncToClient(player);
        }
    }
}
