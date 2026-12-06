package com.ntmcp;

import com.ntmcp.core.PlayerTracker;
import com.ntmcp.handler.MantisHandler;
import com.ntmcp.handler.SandevistanHandler;
import com.ntmcp.handler.SyncHandler;
import com.ntmcp.implant.ModImplants;
import com.ntmcp.network.PacketHandler;
import com.ntmcp.proxy.CommonProxy;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.SidedProxy;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;
import cpw.mods.fml.common.network.NetworkRegistry;
import net.minecraftforge.common.MinecraftForge;

@Mod(modid = CyberpunkNTM.MODID, name = CyberpunkNTM.NAME, version = "0.1.2",
     dependencies = "required-after:hbm") // HBM NTM как обязательная зависимость
public class CyberpunkNTM {

    public static final String MODID = "ntmcp";
    public static final String NAME = "NTM Chrome";

    @Mod.Instance(MODID)
    public static CyberpunkNTM instance;

    @SidedProxy(clientSide = "com.ntmcp.proxy.ClientProxy",
                serverSide = "com.ntmcp.proxy.CommonProxy")
    public static CommonProxy proxy;

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent e) {
        ModImplants.init();      // предметы-импланты
        PacketHandler.init();    // сеть
        proxy.preInit(e);
    }

    @Mod.EventHandler
    public void init(FMLInitializationEvent e) {
        // Регистрируем систему свойств игрока (слоты + человечность)
        MinecraftForge.EVENT_BUS.register(new PlayerTracker());
        SandevistanHandler sandevistan = new SandevistanHandler(); // замедление времени Сандевистана
        MinecraftForge.EVENT_BUS.register(sandevistan);
        FMLCommonHandler.instance().bus().register(sandevistan);
        FMLCommonHandler.instance().bus().register(new MantisHandler()); // клинки-богомол
        FMLCommonHandler.instance().bus().register(new SyncHandler()); // отправка имплантов клиенту при входе/респавне
        NetworkRegistry.INSTANCE.registerGuiHandler(instance, proxy.getGuiHandler());
        proxy.init(e);
    }
}
