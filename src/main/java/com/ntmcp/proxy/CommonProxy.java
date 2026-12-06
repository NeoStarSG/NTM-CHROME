package com.ntmcp.proxy;

import com.ntmcp.gui.GuiHandler;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;
import net.minecraft.nbt.NBTTagCompound;

public class CommonProxy {

    private final GuiHandler guiHandler = new GuiHandler();

    public void preInit(FMLPreInitializationEvent e) {}

    public void init(FMLInitializationEvent e) {}

    public GuiHandler getGuiHandler() {
        return guiHandler;
    }

    /** Данные имплантов пришли от сервера. На сервере ничего не делаем, клиент переопределяет. */
    public void handleSync(NBTTagCompound data) {}

    /** Сообщение о клинках-богомоле от сервера. На сервере ничего не делаем, клиент переопределяет. */
    public void handleMantis(int entityId, boolean extended, int sides) {}

    /** Сообщение о Сандевистане от сервера. На сервере ничего не делаем, клиент переопределяет. */
    public void handleSandevistan(int entityId, boolean active, int ticks) {}
}
