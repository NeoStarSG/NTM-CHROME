package com.ntmcp.core;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraftforge.event.entity.EntityEvent;

public class PlayerTracker {

    @SubscribeEvent
    public void onEntityConstructing(EntityEvent.EntityConstructing e) {
        if (e.entity instanceof EntityPlayer && CyberPlayerProperties.get((EntityPlayer) e.entity) == null) {
            CyberPlayerProperties.register((EntityPlayer) e.entity);
        }
    }
}
