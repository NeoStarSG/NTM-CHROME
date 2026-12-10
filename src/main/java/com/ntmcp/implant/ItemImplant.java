package com.ntmcp.implant;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.StatCollector;

import java.util.List;

public class ItemImplant extends Item {

    private final ImplantType type;
    private final float humanityCost; // цена человечности за установку

    public ItemImplant(ImplantType type, float humanityCost) {
        this.type = type;
        this.humanityCost = humanityCost;
        setMaxStackSize(1); // имплант — один на стак
    }

    public ImplantType getImplantType() {
        return type;
    }

    public float getHumanityCost() {
        return humanityCost;
    }

    /**
     * Вызывается на сервере, когда игрок жмёт клавишу "имплант ОС" (по умолчанию V)
     * и этот имплант стоит в слоте Операционной системы.
     * Сандевистан, а в будущем кибердеки и квикхаки переопределяют этот метод.
     */
    public void onOsKey(EntityPlayerMP player, ItemStack stack) {}

    /**
     * Вызывается на сервере, когда игрок жмёт клавишу активных имплантов кровеносной системы (по умолчанию G)
     * и этот имплант стоит в слоте кровеносной системы. Кровяной насос переопределяет этот метод.
     */
    public void onCirculatoryKey(EntityPlayerMP player, ItemStack stack) {}

    /** Подсказка при наведении на предмет: в какой слот ставится и сколько стоит. */
    @Override
    @SideOnly(Side.CLIENT)
    @SuppressWarnings({"unchecked", "rawtypes"})
    public void addInformation(ItemStack stack, EntityPlayer player, List list, boolean advanced) {
        String cost = humanityCost == (int) humanityCost
                ? String.valueOf((int) humanityCost)
                : String.valueOf(humanityCost);
        list.add(EnumChatFormatting.AQUA + StatCollector.translateToLocal(type.getLangKey()));
        list.add(EnumChatFormatting.RED + StatCollector.translateToLocalFormatted("ntmcp.tooltip.humanity_cost", cost));
        // Описание эффекта: строка item.<имя>.desc в lang-файле (если есть)
        String descKey = getUnlocalizedName() + ".desc";
        if (StatCollector.canTranslate(descKey)) {
            list.add(EnumChatFormatting.GRAY + StatCollector.translateToLocal(descKey));
        }
    }
}
