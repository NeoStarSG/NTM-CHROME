package com.ntmcp.compat;

import com.ntmcp.mantis.MantisManager;
import cpw.mods.fml.common.network.NetworkRegistry;
import io.netty.channel.Channel;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInboundHandlerAdapter;
import io.netty.channel.ChannelPipeline;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.network.INetHandler;
import net.minecraft.network.NetHandlerPlayServer;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/**
 * Совместимость с NTM (проверено на HBM-NTM 1.0.27 X5853).
 *
 * Как оружие NTM получает нажатия: клиент шлёт серверу пакет KeybindPacket, а сервер передаёт клавишу
 * предмету, который сейчас в руке. Пока клинки выдвинуты, мы встаём на пути этого пакета и не пропускаем
 * клавиши стрельбы (ЛКМ, ПКМ, СКМ, перезарядка). Остальные клавиши NTM (джетпак, рывок и т.д.) работают.
 * Предмет в слоте при этом не подменяется и не пропадает.
 *
 * Всё сделано через рефлексию (по именам классов), поэтому мод компилируется без NTM. Если в другой версии NTM
 * эти классы называются иначе, фильтр просто не включится (в логе будет сообщение), игра не упадёт.
 */
public class NtmCompat {

    private static final String NETWORK_HANDLER = "com.hbm.main.NetworkHandler";
    private static final String KEYBIND_PACKET = "com.hbm.packet.toserver.KeybindPacket";
    private static final String ENUM_KEYBIND = "com.hbm.handler.HbmKeybinds$EnumKeybind";
    private static final String KEYBINDS_SERVER = "com.hbm.handler.HbmKeybindsServer";

    /** Клавиши, которые блокируются, пока клинки выдвинуты. */
    private static final Set<String> GUN_KEYS =
            new HashSet<String>(Arrays.asList("GUN_PRIMARY", "GUN_SECONDARY", "GUN_TERTIARY", "RELOAD"));

    private static boolean installed;

    /** Встраивает фильтр в сетевую цепочку NTM. Безопасно вызывать много раз: сработает один раз. */
    public static synchronized void installKeybindFilter() {
        if (installed) return;
        try {
            Class<?> handlerClass = Class.forName(NETWORK_HANDLER);
            Field f = handlerClass.getDeclaredField("serverChannel");
            f.setAccessible(true);
            Object channel = f.get(null);
            if (channel == null) return; // NTM ещё не успел создать канал, попробуем позже
            ChannelPipeline pipeline = ((Channel) channel).pipeline();
            for (String name : pipeline.names()) {
                if (name.contains("KeybindPacket")) {
                    pipeline.addBefore(name, "ntmcp_keybind_filter", new KeybindFilter());
                    installed = true;
                    System.out.println("[ntmcp] Фильтр клавиш стрельбы NTM включён (клинки блокируют оружие).");
                    return;
                }
            }
            installed = true; // канал есть, но пакета клавиш нет: больше не пробуем
            System.err.println("[ntmcp] В сетевой цепочке NTM не найден пакет клавиш: оружие NTM клинками не блокируется.");
        } catch (Throwable t) {
            installed = true;
            System.err.println("[ntmcp] Не удалось включить фильтр клавиш NTM (оружие NTM клинками не блокируется): " + t);
        }
    }

    /** Отпускает уже зажатые клавиши стрельбы (чтобы пушка не продолжила стрелять, если клинки выдвинули посреди очереди). */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static void releaseGunKeys(EntityPlayer player) {
        try {
            Class keybind = Class.forName(ENUM_KEYBIND);
            Method m = Class.forName(KEYBINDS_SERVER).getMethod("onPressedServer", EntityPlayer.class, keybind, boolean.class);
            for (String key : GUN_KEYS) {
                m.invoke(null, player, Enum.valueOf(keybind, key), false);
            }
        } catch (Throwable ignored) {
            // NTM другой версии или не загружен: ничего страшного
        }
    }

    /** Стоит в цепочке перед обработчиком клавиш NTM и выбрасывает нажатия клавиш стрельбы у игроков с клинками. */
    private static class KeybindFilter extends ChannelInboundHandlerAdapter {

        private Field keyField;
        private Field pressedField;
        private Object[] keybinds;

        @Override
        public void channelRead(ChannelHandlerContext ctx, Object msg) throws Exception {
            if (msg != null && KEYBIND_PACKET.equals(msg.getClass().getName()) && shouldBlock(ctx, msg)) {
                return; // сообщение не передаём дальше: NTM его не увидит
            }
            ctx.fireChannelRead(msg);
        }

        private boolean shouldBlock(ChannelHandlerContext ctx, Object msg) {
            try {
                if (keyField == null) {
                    keyField = msg.getClass().getDeclaredField("key");
                    keyField.setAccessible(true);
                    pressedField = msg.getClass().getDeclaredField("pressed");
                    pressedField.setAccessible(true);
                    keybinds = Class.forName(ENUM_KEYBIND).getEnumConstants();
                }
                if (!pressedField.getBoolean(msg)) return false; // отпускание клавиши пропускаем всегда
                int key = keyField.getInt(msg);
                if (key < 0 || key >= keybinds.length) return false;
                if (!GUN_KEYS.contains(((Enum<?>) keybinds[key]).name())) return false;

                INetHandler handler = ctx.channel().attr(NetworkRegistry.NET_HANDLER).get();
                if (!(handler instanceof NetHandlerPlayServer)) return false;
                EntityPlayerMP player = ((NetHandlerPlayServer) handler).playerEntity;
                return player != null && MantisManager.isExtended(player);
            } catch (Throwable t) {
                return false; // при любой странности лучше не мешать игре
            }
        }
    }
}
