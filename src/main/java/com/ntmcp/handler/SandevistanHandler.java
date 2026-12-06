package com.ntmcp.handler;

import com.ntmcp.sandevistan.SandevistanManager;
import com.ntmcp.sandevistan.SlowField;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.PlayerEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.relauncher.Side;
import net.minecraft.world.World;
import net.minecraftforge.event.entity.living.LivingEvent;

import java.util.HashMap;
import java.util.Map;

/** Сервер: применяет замедление Сандевистана к существам, пулям и турелям. */
public class SandevistanHandler {

    private final Map<Integer, SlowField> fields = new HashMap<Integer, SlowField>();

    private SlowField field(World world) {
        int dim = world.provider.dimensionId;
        SlowField f = fields.get(dim);
        if (f == null) {
            f = new SlowField();
            fields.put(dim, f);
        }
        return f;
    }

    /** Начало и конец тика каждого мира. */
    @SubscribeEvent
    public void onWorldTick(TickEvent.WorldTickEvent e) {
        if (e.side != Side.SERVER) return;
        SlowField f = field(e.world);
        if (e.phase == TickEvent.Phase.START) {
            f.begin(e.world, SandevistanManager.activeUsers(e.world), e.world.getTotalWorldTime());
        } else {
            f.end();
        }
    }

    /** Таймеры работы и перезарядки Сандевистана. */
    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent e) {
        if (e.phase == TickEvent.Phase.END) {
            SandevistanManager.tick();
        }
    }

    /** Пропуск обновления существ в зоне (кроме "живых" тиков). */
    @SubscribeEvent
    public void onLivingUpdate(LivingEvent.LivingUpdateEvent e) {
        if (e.entityLiving.worldObj.isRemote) return;
        SlowField f = fields.get(e.entityLiving.worldObj.provider.dimensionId);
        if (f != null && f.shouldSkipLiving(e.entityLiving)) {
            e.setCanceled(true);
        }
    }

    @SubscribeEvent
    public void onLogout(PlayerEvent.PlayerLoggedOutEvent e) {
        SandevistanManager.onLogout(e.player);
    }
}
