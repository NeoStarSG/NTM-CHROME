package com.ntmcp.handler;

import com.ntmcp.mantis.MantisManager;
import com.ntmcp.network.PacketHandler;
import com.ntmcp.sandevistan.SandevistanManager;
import net.minecraft.entity.player.EntityPlayerMP;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.PlayerEvent;

/** Серверная сторона: когда нужно, отправляем клиенту его импланты. */
public class SyncHandler {

    @SubscribeEvent
    public void onLogin(PlayerEvent.PlayerLoggedInEvent e) {
        PacketHandler.syncToClient(e.player);
        if (e.player instanceof EntityPlayerMP) {
            SandevistanManager.sendStatesTo((EntityPlayerMP) e.player);
            MantisManager.sendStatesTo((EntityPlayerMP) e.player);
        }
    }

    @SubscribeEvent
    public void onRespawn(PlayerEvent.PlayerRespawnEvent e) {
        PacketHandler.syncToClient(e.player);
    }

    @SubscribeEvent
    public void onChangeDimension(PlayerEvent.PlayerChangedDimensionEvent e) {
        PacketHandler.syncToClient(e.player);
    }
}
