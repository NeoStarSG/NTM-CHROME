package com.ntmcp.sandevistan;

import com.ntmcp.circulatory.CirculatoryManager;
import com.ntmcp.core.CyberPlayerProperties;
import com.ntmcp.implant.ModImplants;
import com.ntmcp.network.PacketHandler;
import com.ntmcp.network.SandevistanPacket;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Серверная часть Сандевистана: кто сейчас включён, сколько осталось, перезарядка. */
public class SandevistanManager {

    /** Сколько работает: 10 секунд. */
    public static final int DURATION_TICKS = 10 * 20;
    /** Перезарядка после выключения: 30 секунд. */
    public static final int COOLDOWN_TICKS = 30 * 20;

    private static class State {
        boolean active;
        int ticksLeft;
        int cooldown;
    }

    private static final Map<UUID, State> STATES = new HashMap<UUID, State>();

    private static boolean hasSandevistan(EntityPlayer p) {
        CyberPlayerProperties props = CyberPlayerProperties.get(p);
        return props != null && props.hasImplantItem(ModImplants.sandevistanMilitech);
    }

    /** Нажатие клавиши импланта ОС: включить или выключить. */
    public static void toggle(EntityPlayerMP p) {
        if (!hasSandevistan(p)) return;
        State s = STATES.get(p.getUniqueID());
        if (s == null) {
            s = new State();
            STATES.put(p.getUniqueID(), s);
        }
        if (s.active) {
            stop(p, s);
            return;
        }
        if (s.cooldown > 0) {
            p.addChatMessage(new ChatComponentTranslation("ntmcp.sandevistan.cooldown", Integer.valueOf((s.cooldown + 19) / 20)));
            return;
        }
        s.active = true;
        s.ticksLeft = DURATION_TICKS;
        broadcast(p, true, s.ticksLeft);
    }

    private static void stop(EntityPlayer p, State s) {
        s.active = false;
        s.ticksLeft = 0;
        s.cooldown = Math.round(COOLDOWN_TICKS * CirculatoryManager.cooldownFactor(p)); // Биопроводник сокращает перезарядку
        broadcast(p, false, s.cooldown);
    }

    private static void broadcast(EntityPlayer p, boolean active, int ticks) {
        PacketHandler.INSTANCE.sendToAll(new SandevistanPacket(p.getEntityId(), active, ticks));
    }

    /** Игроки в этом мире с включённым Сандевистаном — центры областей замедления. */
    public static List<Entity> activeUsers(World world) {
        List<Entity> users = new ArrayList<Entity>();
        if (STATES.isEmpty()) return users;
        for (Object o : world.playerEntities) {
            EntityPlayer p = (EntityPlayer) o;
            State s = STATES.get(p.getUniqueID());
            if (s != null && s.active) users.add(p);
        }
        return users;
    }

    /** Каждый тик сервера: отсчёт времени работы и перезарядки. */
    @SuppressWarnings("rawtypes")
    public static void tick() {
        if (STATES.isEmpty()) return;
        MinecraftServer server = MinecraftServer.getServer();
        if (server == null) return;
        for (Object o : server.getConfigurationManager().playerEntityList) {
            EntityPlayerMP p = (EntityPlayerMP) o;
            State s = STATES.get(p.getUniqueID());
            if (s == null) continue;
            if (s.active) {
                if (p.isDead || p.getHealth() <= 0F || !hasSandevistan(p)) {
                    stop(p, s); // умер или сняли имплант
                } else if (--s.ticksLeft <= 0) {
                    stop(p, s);
                }
            } else if (s.cooldown > 0) {
                s.cooldown--;
            }
        }
    }

    /** Игрок вышел из игры: выключаем, чтобы зона не осталась висеть. */
    public static void onLogout(EntityPlayer p) {
        State s = STATES.get(p.getUniqueID());
        if (s != null && s.active) stop(p, s);
    }

    /** Зашёл новый игрок: сообщаем ему, у кого сейчас включён Сандевистан. */
    @SuppressWarnings("rawtypes")
    public static void sendStatesTo(EntityPlayerMP joiner) {
        MinecraftServer server = MinecraftServer.getServer();
        if (server == null) return;
        for (Object o : server.getConfigurationManager().playerEntityList) {
            EntityPlayerMP p = (EntityPlayerMP) o;
            State s = STATES.get(p.getUniqueID());
            if (s != null && s.active) {
                PacketHandler.INSTANCE.sendTo(new SandevistanPacket(p.getEntityId(), true, s.ticksLeft), joiner);
            }
        }
    }
}
