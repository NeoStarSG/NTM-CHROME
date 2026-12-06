package com.ntmcp.implant;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.StatCollector;

import java.util.List;

/**
 * Клинки-богомол. Какая рука получит клинок, зависит от слота:
 * правый слот рук даёт правый клинок, левый слот даёт левый (см. MantisManager).
 */
public class ItemMantisBlades extends ItemImplant {

    public ItemMantisBlades() {
        super(ImplantType.ARMS, 15F); // цена человечности за один клинок
    }

    @Override
    @SideOnly(Side.CLIENT)
    @SuppressWarnings({"unchecked", "rawtypes"})
    public void addInformation(ItemStack stack, EntityPlayer player, List list, boolean advanced) {
        super.addInformation(stack, player, list, advanced);
        list.add(EnumChatFormatting.GRAY + StatCollector.translateToLocal("ntmcp.tooltip.mantis_side"));
    }
}
