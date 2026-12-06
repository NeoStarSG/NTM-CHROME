package com.ntmcp.gui;

import com.ntmcp.core.CyberPlayerProperties;
import cpw.mods.fml.common.network.IGuiHandler;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.world.World;

public class GuiHandler implements IGuiHandler {

    public static final int GUI_IMPLANTS = 0;

    private static CyberPlayerProperties props(EntityPlayer player) {
        CyberPlayerProperties p = CyberPlayerProperties.get(player);
        if (p == null) {
            CyberPlayerProperties.register(player);
            p = CyberPlayerProperties.get(player);
        }
        return p;
    }

    /** Сервер: создаёт "мозг" окна. */
    @Override
    public Object getServerGuiElement(int id, EntityPlayer player, World world, int x, int y, int z) {
        if (id == GUI_IMPLANTS) {
            return new ContainerImplants(player, props(player));
        }
        return null;
    }

    /** Клиент: создаёт картинку окна поверх такого же "мозга". */
    @Override
    public Object getClientGuiElement(int id, EntityPlayer player, World world, int x, int y, int z) {
        if (id == GUI_IMPLANTS) {
            return new GuiImplants(new ContainerImplants(player, props(player)));
        }
        return null;
    }
}
