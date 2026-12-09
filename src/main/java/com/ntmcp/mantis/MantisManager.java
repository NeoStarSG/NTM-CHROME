package com.ntmcp.mantis;

import com.ntmcp.compat.NtmCompat;
import com.ntmcp.core.CyberPlayerProperties;
import com.ntmcp.implant.ImplantType;
import com.ntmcp.implant.ModImplants;
import com.ntmcp.network.MantisStatePacket;
import com.ntmcp.network.PacketHandler;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Серверная часть клинков-богомола: у кого они сейчас выдвинуты и на каких руках.
 * Сервер главный: игрок только просит переключить, а сервер проверяет импланты и сообщает всем.
 *
 * Сторона клинка зависит от слота: имплант в правом слоте рук (подписан "П") даёт правый клинок,
 * в левом ("Л") даёт левый. Если в категории рук всего один слот, один имплант даёт оба клинка.
 */
public class MantisManager {

    public static final int RIGHT = 1;
    public static final int LEFT = 2;

    /** Игроки с выдвинутыми клинками -> на каких руках (маска RIGHT | LEFT). */
    private static final Map<UUID, Integer> EXTENDED = new ConcurrentHashMap<UUID, Integer>(); // читается и из сетевого потока (фильтр клавиш NTM)

    private static boolean isMantis(ItemStack s) {
        return s != null && s.getItem() == ModImplants.mantisBlades;
    }

    /** Маска рук, на которых стоят клинки: по слотам категории "Руки". */
    public static int sidesOf(EntityPlayer p) {
        CyberPlayerProperties props = CyberPlayerProperties.get(p);
        if (props == null) return 0;
        int first = ImplantType.ARMS.getFirstSlot();
        if (ImplantType.ARMS.getSlotCount() < 2) {
            return isMantis(props.getImplant(first)) ? (RIGHT | LEFT) : 0; // один слот: клинки на обеих руках
        }
        int mask = 0;
        if (isMantis(props.getImplant(first))) mask |= RIGHT;     // первый слот = правая рука
        if (isMantis(props.getImplant(first + 1))) mask |= LEFT;  // второй слот = левая рука
        return mask;
    }

    /** Игрок нажал клавишу: выдвинуть или убрать клинки. */
    public static void toggle(EntityPlayerMP p) {
        Integer current = EXTENDED.remove(p.getUniqueID());
        if (current != null) {
            broadcast(p, false, current);
            return;
        }
        int sides = sidesOf(p);
        if (sides == 0 || p.getHealth() <= 0F) return;
        EXTENDED.put(p.getUniqueID(), sides);
        NtmCompat.releaseGunKeys(p); // если зажата стрельба из NTM, отпускаем
        broadcast(p, true, sides);
    }

    /** На каких руках у игрока сейчас выдвинуты клинки (маска RIGHT | LEFT), 0 если не выдвинуты. */
    public static int extendedSides(EntityPlayer p) {
        Integer sides = EXTENDED.get(p.getUniqueID());
        return sides == null ? 0 : sides;
    }

    /** Выдвинуты ли сейчас клинки у этого игрока (по данным сервера). */
    public static boolean isExtended(EntityPlayer p) {
        return EXTENDED.containsKey(p.getUniqueID());
    }

    private static void broadcast(EntityPlayer p, boolean extended, int sides) {
        PacketHandler.INSTANCE.sendToAll(new MantisStatePacket(p.getEntityId(), extended, sides));
    }

    /** Каждый тик: клинки убираются при смерти или если сняли все импланты; меняется набор рук, если переложили импланты. */
    @SuppressWarnings("rawtypes")
    public static void tick() {
        if (EXTENDED.isEmpty()) return;
        MinecraftServer server = MinecraftServer.getServer();
        if (server == null) return;
        for (Object o : server.getConfigurationManager().playerEntityList) {
            EntityPlayerMP p = (EntityPlayerMP) o;
            Integer old = EXTENDED.get(p.getUniqueID());
            if (old == null) continue;
            int now = sidesOf(p);
            if (p.getHealth() <= 0F || now == 0) {
                EXTENDED.remove(p.getUniqueID());
                broadcast(p, false, old);       // старая маска, чтобы убирающиеся клинки дорисовались правильно
            } else if (now != old) {
                EXTENDED.put(p.getUniqueID(), now);
                broadcast(p, true, now);
            }
        }
    }

    /** Игрок вышел из игры. */
    public static void onLogout(EntityPlayer p) {
        Integer old = EXTENDED.remove(p.getUniqueID());
        if (old != null) {
            broadcast(p, false, old);
        }
    }

    /** Зашёл новый игрок: сообщаем ему, у кого сейчас выдвинуты клинки. */
    @SuppressWarnings("rawtypes")
    public static void sendStatesTo(EntityPlayerMP joiner) {
        if (EXTENDED.isEmpty()) return;
        MinecraftServer server = MinecraftServer.getServer();
        if (server == null) return;
        for (Object o : server.getConfigurationManager().playerEntityList) {
            EntityPlayerMP p = (EntityPlayerMP) o;
            Integer sides = EXTENDED.get(p.getUniqueID());
            if (sides != null) {
                PacketHandler.INSTANCE.sendTo(new MantisStatePacket(p.getEntityId(), true, sides), joiner);
            }
        }
    }
}
