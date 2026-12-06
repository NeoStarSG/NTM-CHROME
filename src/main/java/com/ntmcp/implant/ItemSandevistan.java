package com.ntmcp.implant;

import com.ntmcp.sandevistan.SandevistanManager;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;

/** Сандевистан: стоит в слоте "Операционная система", включается клавишей импланта ОС. */
public class ItemSandevistan extends ItemImplant {

    public ItemSandevistan() {
        super(ImplantType.OPERATING_SYSTEM, 25F); // цена человечности — 25
    }

    @Override
    public void onOsKey(EntityPlayerMP player, ItemStack stack) {
        SandevistanManager.toggle(player);
    }
}
