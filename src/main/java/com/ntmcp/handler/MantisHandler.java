package com.ntmcp.handler;

import com.ntmcp.compat.NtmCompat;
import com.ntmcp.mantis.MantisCombatHandler;
import com.ntmcp.mantis.MantisManager;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.PlayerEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import net.minecraftforge.common.MinecraftForge;

/** Сервер: следит за клинками-богомолом (тик, выход игрока). */
public class MantisHandler {

    public MantisHandler() {
        // Бой клинков и запрет предметов живут на другой шине событий (Forge). Подключаем их здесь,
        // чтобы не менять главный файл мода CyberpunkNTM.java.
        MinecraftForge.EVENT_BUS.register(new MantisCombatHandler());

        // Импланты кровеносной системы тоже подключаем здесь (обработчик слушает обе шины событий)
        CirculatoryHandler circulatory = new CirculatoryHandler();
        MinecraftForge.EVENT_BUS.register(circulatory);
        FMLCommonHandler.instance().bus().register(circulatory);
    }

    private boolean ntmHooked;

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent e) {
        if (!ntmHooked) {
            ntmHooked = true;
            NtmCompat.installKeybindFilter(); // блокировка оружия NTM, пока клинки выдвинуты
        }
        if (e.phase == TickEvent.Phase.END) {
            MantisCombatHandler.processPending(); // вторые удары двойной атаки
            MantisManager.tick();
        }
    }

    @SubscribeEvent
    public void onLogout(PlayerEvent.PlayerLoggedOutEvent e) {
        MantisManager.onLogout(e.player);
    }
}
