package com.ntmcp.network;

import com.ntmcp.CyberpunkNTM;
import com.ntmcp.core.CyberPlayerProperties;
import cpw.mods.fml.common.network.NetworkRegistry;
import cpw.mods.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import cpw.mods.fml.relauncher.Side;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;

public class PacketHandler {

    public static final SimpleNetworkWrapper INSTANCE =
            NetworkRegistry.INSTANCE.newSimpleChannel(CyberpunkNTM.MODID);

    private static int packetId = 0;

    public static void init() {
        // Клиент -> сервер: открыть окно имплантов (клавиша I)
        INSTANCE.registerMessage(OpenImplantGuiPacket.Handler.class, OpenImplantGuiPacket.class, packetId++, Side.SERVER);
        // Сервер -> клиент: актуальные импланты и человечность игрока
        INSTANCE.registerMessage(SyncPlayerPacket.Handler.class, SyncPlayerPacket.class, packetId++, Side.CLIENT);
        // Клиент -> сервер: нажата клавиша импланта ОС
        INSTANCE.registerMessage(ActivateOsPacket.Handler.class, ActivateOsPacket.class, packetId++, Side.SERVER);
        // Сервер -> клиент: Сандевистан включился/выключился у какого-то игрока
        INSTANCE.registerMessage(SandevistanPacket.Handler.class, SandevistanPacket.class, packetId++, Side.CLIENT);
        // Клиент -> сервер: нажата клавиша клинков-богомола
        INSTANCE.registerMessage(ToggleMantisPacket.Handler.class, ToggleMantisPacket.class, packetId++, Side.SERVER);
        // Сервер -> клиент: у игрока клинки выдвинуты / убраны
        INSTANCE.registerMessage(MantisStatePacket.Handler.class, MantisStatePacket.class, packetId++, Side.CLIENT);
        // Клиент -> сервер: нажата клавиша активных имплантов кровеносной системы
        INSTANCE.registerMessage(ActivateCirculatoryPacket.Handler.class, ActivateCirculatoryPacket.class, packetId++, Side.SERVER);
    }

    /** Отправить игроку его актуальные данные (вызывать только на сервере). */
    public static void syncToClient(EntityPlayer player) {
        if (!(player instanceof EntityPlayerMP)) return;
        CyberPlayerProperties props = CyberPlayerProperties.get(player);
        if (props == null) return;
        INSTANCE.sendTo(new SyncPlayerPacket(props), (EntityPlayerMP) player);
    }
}
