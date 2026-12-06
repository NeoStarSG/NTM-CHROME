package com.ntmcp.handler;

import com.ntmcp.client.OpticsVisuals;
import com.ntmcp.core.CyberPlayerProperties;
import com.ntmcp.implant.ModImplants;
import com.ntmcp.sandevistan.SlowField;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.common.network.FMLNetworkEvent;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.StatCollector;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.event.entity.living.LivingEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Клиентская часть Сандевистана:
 *  - помнит, у кого он включён;
 *  - замедляет пули и турели на экране (чтобы картинка не дёргалась);
 *  - замедляет самого игрока, если он попал в чужую зону;
 *  - рисует индикатор и лёгкий цветокор для того, у кого он включён.
 */
@SideOnly(Side.CLIENT)
public class SandevistanClientHandler {

    /** id игрока -> {1 если включён, сколько тиков осталось (работы или перезарядки)} */
    private final Map<Integer, int[]> states = new ConcurrentHashMap<Integer, int[]>();

    private final SlowField field = new SlowField();
    private long tick;
    private List<Entity> users = new ArrayList<Entity>();

    // Замедление самого игрока (если он в чужой зоне)
    private boolean localSlowed;
    private boolean cycleValid;
    private final double[] cycle = new double[6];
    private final double[] tickStart = new double[3];

    /** Пришло сообщение от сервера. */
    public void receive(int entityId, boolean active, int ticks) {
        states.put(entityId, new int[]{active ? 1 : 0, ticks});
    }

    @SubscribeEvent
    public void onDisconnect(FMLNetworkEvent.ClientDisconnectionFromServerEvent e) {
        states.clear();
        users = new ArrayList<Entity>();
        localSlowed = false;
        cycleValid = false;
    }

    private List<Entity> collectUsers(Minecraft mc) {
        List<Entity> list = new ArrayList<Entity>();
        for (Map.Entry<Integer, int[]> en : states.entrySet()) {
            if (en.getValue()[0] == 1) {
                Entity u = mc.theWorld.getEntityByID(en.getKey());
                if (u != null) list.add(u);
            }
        }
        return list;
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent e) {
        Minecraft mc = Minecraft.getMinecraft();
        if (e.phase == TickEvent.Phase.START) {
            if (mc.theWorld == null || mc.thePlayer == null) {
                users = new ArrayList<Entity>();
                localSlowed = false;
                return;
            }
            tick++;
            for (int[] s : states.values()) {
                if (s[1] > 0) s[1]--; // локальный отсчёт для индикатора
            }
            users = collectUsers(mc);
            field.begin(mc.theWorld, users, tick);
            localSlowed = !users.isEmpty()
                    && !users.contains(mc.thePlayer)
                    && mc.thePlayer.ridingEntity == null
                    && SlowField.inZone(mc.thePlayer, users);
        } else {
            field.end();
        }
    }

    /** Игрок в чужой зоне "живёт" только раз в несколько тиков. */
    @SubscribeEvent
    public void onLivingUpdate(LivingEvent.LivingUpdateEvent e) {
        if (!e.entityLiving.worldObj.isRemote) return;
        if (localSlowed && e.entityLiving == Minecraft.getMinecraft().thePlayer && !field.isLogicTick()) {
            e.setCanceled(true);
        }
    }

    /** Плавность: между "живыми" тиками игрок плавно доезжает до новой точки. */
    @SubscribeEvent
    public void onPlayerTick(TickEvent.PlayerTickEvent e) {
        Minecraft mc = Minecraft.getMinecraft();
        if (e.player != mc.thePlayer || !e.player.worldObj.isRemote) return;
        EntityPlayer p = e.player;

        if (e.phase == TickEvent.Phase.START) {
            tickStart[0] = p.posX;
            tickStart[1] = p.posY;
            tickStart[2] = p.posZ;
            if (localSlowed && field.isLogicTick()) {
                cycle[0] = p.posX; cycle[1] = p.posY; cycle[2] = p.posZ;
                cycle[3] = p.posX; cycle[4] = p.posY; cycle[5] = p.posZ;
                cycleValid = true;
            }
        } else {
            if (!localSlowed) {
                cycleValid = false;
                return;
            }
            if (!cycleValid) return;
            int k = field.phase();
            if (k == 0) {
                cycle[3] = p.posX; cycle[4] = p.posY; cycle[5] = p.posZ;
            }
            double t = (k + 1.0) / SlowField.DIVISOR;
            p.setPosition(cycle[0] + (cycle[3] - cycle[0]) * t,
                    cycle[1] + (cycle[4] - cycle[1]) * t,
                    cycle[2] + (cycle[5] - cycle[2]) * t);
            // На пропущенных тиках игра сама не обновляет "прошлую позицию" — делаем это за неё, чтобы камера не дёргалась
            p.lastTickPosX = tickStart[0]; p.lastTickPosY = tickStart[1]; p.lastTickPosZ = tickStart[2];
            p.prevPosX = tickStart[0]; p.prevPosY = tickStart[1]; p.prevPosZ = tickStart[2];
        }
    }

    // ---------- Интерфейс ----------

    private boolean ownActive(Minecraft mc) {
        if (mc.thePlayer == null) return false;
        int[] s = states.get(mc.thePlayer.getEntityId());
        return s != null && s[0] == 1;
    }

    /** Цветокор для того, у кого включён Сандевистан (под интерфейсом). */
    @SubscribeEvent
    public void onOverlayPre(RenderGameOverlayEvent.Pre e) {
        if (e.type != RenderGameOverlayEvent.ElementType.ALL) return;
        if (ownActive(Minecraft.getMinecraft())) {
            OpticsVisuals.drawGrade(e.resolution.getScaledWidth(), e.resolution.getScaledHeight(),
                    0.70F, 0.88F, 1.0F, 0.55F, false);
        }
    }

    /** Индикатор состояния Сандевистана в левом нижнем углу. */
    @SubscribeEvent
    public void onOverlayPost(RenderGameOverlayEvent.Post e) {
        if (e.type != RenderGameOverlayEvent.ElementType.ALL) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.thePlayer == null) return;
        CyberPlayerProperties props = CyberPlayerProperties.get(mc.thePlayer);
        if (props == null || !props.hasImplantItem(ModImplants.sandevistanMilitech)) return;

        int[] s = states.get(mc.thePlayer.getEntityId());
        String text;
        int color;
        if (s != null && s[0] == 1) {
            text = StatCollector.translateToLocalFormatted("ntmcp.hud.sandevistan.active", String.format("%.1f", s[1] / 20F));
            color = 0xFF00FFFF;
        } else if (s != null && s[1] > 0) {
            text = StatCollector.translateToLocalFormatted("ntmcp.hud.sandevistan.cooldown", String.format("%.1f", s[1] / 20F));
            color = 0xFFFF003C;
        } else {
            text = StatCollector.translateToLocal("ntmcp.hud.sandevistan.ready");
            color = 0xFF88CCCC;
        }
        mc.fontRenderer.drawStringWithShadow(text, 6, e.resolution.getScaledHeight() - 20, color);
    }
}
