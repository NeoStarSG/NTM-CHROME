package com.ntmcp.implant;

import com.ntmcp.circulatory.CirculatoryManager;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;

/** Кровяной насос: активный имплант, срабатывает по клавише импланта кровеносной системы (по умолчанию G). */
public class ItemBloodPump extends ItemImplant {

    public ItemBloodPump() {
        super(ImplantType.CIRCULATORY, 6F);
    }

    @Override
    public void onCirculatoryKey(EntityPlayerMP player, ItemStack stack) {
        CirculatoryManager.bloodPump(player);
    }
}
