package com.ntmcp.core;

import com.ntmcp.implant.ImplantType;
import com.ntmcp.implant.ItemImplant;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.world.World;
import net.minecraftforge.common.IExtendedEntityProperties;

import java.util.Arrays;

public class CyberPlayerProperties implements IExtendedEntityProperties {

    public static final String ID = "NTMCyber";

    /** Сколько всего слотов — берётся из ImplantType (там сумма по всем категориям). */
    public static final int SLOT_COUNT = ImplantType.TOTAL_SLOTS;

    /** Человечность без имплантов. */
    public static final float BASE_HUMANITY = 100F;

    private final EntityPlayer player;
    private final ItemStack[] implants = new ItemStack[SLOT_COUNT];

    private float maxHumanity = BASE_HUMANITY;
    private float humanity = BASE_HUMANITY;

    public CyberPlayerProperties(EntityPlayer player) {
        this.player = player;
    }

    public static CyberPlayerProperties get(EntityPlayer player) {
        return (CyberPlayerProperties) player.getExtendedProperties(ID);
    }

    public static void register(EntityPlayer player) {
        player.registerExtendedProperties(ID, new CyberPlayerProperties(player));
    }

    // ---- СЛОТЫ ----

    public ItemStack getImplant(int slot) {
        if (slot < 0 || slot >= SLOT_COUNT) return null;
        return implants[slot];
    }

    /** Сколько слотов сейчас занято (для левой полоски в окне). */
    public int getInstalledCount() {
        int n = 0;
        for (ItemStack s : implants) {
            if (s != null) n++;
        }
        return n;
    }

    /** Прямая запись в слот (используется окном имплантов). Пересчитывает человечность. */
    public void setImplant(int slot, ItemStack stack) {
        if (slot < 0 || slot >= SLOT_COUNT) return;
        implants[slot] = stack;
        recalcHumanity();
    }

    /** Поставить имплант. Возвращает false, если слот занят или тип не подходит. */
    public boolean installImplant(int slot, ItemStack stack) {
        if (slot < 0 || slot >= SLOT_COUNT || implants[slot] != null) return false;
        if (!(stack.getItem() instanceof ItemImplant)) return false;
        if (((ItemImplant) stack.getItem()).getImplantType() != ImplantType.forSlot(slot)) return false;
        implants[slot] = stack.copy();
        implants[slot].stackSize = 1;
        recalcHumanity();
        return true;
    }

    public ItemStack removeImplant(int slot) {
        if (slot < 0 || slot >= SLOT_COUNT || implants[slot] == null) return null;
        ItemStack removed = implants[slot];
        implants[slot] = null;
        recalcHumanity();
        return removed;
    }

    /** Поиск: установлен ли имплант данного класса (для логики эффектов). */
    public boolean hasImplant(Class<? extends ItemImplant> clazz) {
        for (ItemStack s : implants) {
            if (s != null && clazz.isInstance(s.getItem())) return true;
        }
        return false;
    }

    /** Установлен ли конкретный предмет-имплант (например, оптика Kiroshi). */
    public boolean hasImplantItem(Item item) {
        for (ItemStack s : implants) {
            if (s != null && s.getItem() == item) return true;
        }
        return false;
    }

    // ---- ЧЕЛОВЕЧНОСТЬ ----

    public float getHumanity() { return humanity; }
    public float getMaxHumanity() { return maxHumanity; }

    /** Пересчёт максимальной человечности от установленных имплантов. */
    public void recalcHumanity() {
        float cost = 0F;
        for (ItemStack s : implants) {
            if (s != null && s.getItem() instanceof ItemImplant) {
                cost += ((ItemImplant) s.getItem()).getHumanityCost();
            }
        }
        maxHumanity = BASE_HUMANITY - cost; // чем больше хрома, тем ниже потолок
        if (humanity > maxHumanity) humanity = maxHumanity;
        // TODO: синхронизация с клиентом (пакеты) — следующий этап
    }

    /** Трата/восстановление человечности (препараты, эффекты). */
    public void modifyHumanity(float delta) {
        humanity = Math.max(0F, Math.min(humanity + delta, maxHumanity));
    }

    /** Только для клиента: окно имплантов получает значения от сервера и записывает сюда. */
    public void setHumanityDirect(float humanity, float maxHumanity) {
        this.humanity = humanity;
        this.maxHumanity = maxHumanity;
    }

    // ---- СОХРАНЕНИЕ ----

    @Override
    public void saveNBTData(NBTTagCompound compound) {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setFloat("maxHumanity", maxHumanity);
        tag.setFloat("humanity", humanity);

        NBTTagList list = new NBTTagList();
        for (int i = 0; i < SLOT_COUNT; i++) {
            if (implants[i] != null) {
                NBTTagCompound slotTag = new NBTTagCompound();
                slotTag.setInteger("Slot", i);
                implants[i].writeToNBT(slotTag);
                list.appendTag(slotTag);
            }
        }
        tag.setTag("Implants", list);
        compound.setTag(ID, tag);
    }

    @Override
    public void loadNBTData(NBTTagCompound compound) {
        if (!compound.hasKey(ID)) return; // у игрока ещё нет данных мода — оставляем значения по умолчанию
        NBTTagCompound tag = compound.getCompoundTag(ID);
        Arrays.fill(implants, null); // сначала очищаем: данные от сервера заменяют старые целиком
        maxHumanity = tag.getFloat("maxHumanity");
        humanity = tag.getFloat("humanity");

        NBTTagList list = tag.getTagList("Implants", 10); // 10 = NBTTagCompound
        for (int i = 0; i < list.tagCount(); i++) {
            NBTTagCompound slotTag = list.getCompoundTagAt(i);
            int slot = slotTag.getInteger("Slot");
            if (slot >= 0 && slot < SLOT_COUNT) {
                implants[slot] = ItemStack.loadItemStackFromNBT(slotTag);
            }
        }
        recalcHumanity();
    }

    @Override
    public void init(Entity entity, World world) {}
}
