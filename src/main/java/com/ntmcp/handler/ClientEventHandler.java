package com.ntmcp.handler;

import com.ntmcp.client.MantisClient;
import com.ntmcp.client.OpticsVisuals;
import com.ntmcp.core.CyberPlayerProperties;
import com.ntmcp.implant.ModImplants;
import com.ntmcp.proxy.ClientProxy;
import cpw.mods.fml.common.eventhandler.Event;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.common.network.FMLNetworkEvent;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.StatCollector;
import net.minecraftforge.client.event.FOVUpdateEvent;
import net.minecraftforge.client.event.MouseEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.event.entity.player.EntityInteractEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import org.lwjgl.opengl.GL11;

/**
 * Всё, что происходит только на стороне игрока (клиента):
 *  - приём списка имплантов от сервера;
 *  - зум оптики Kiroshi (зажать Z, колесо мыши меняет кратность);
 *  - рамка и надпись зума на экране.
 */
@SideOnly(Side.CLIENT)
public class ClientEventHandler {

    // ---- Настройки зума (можно менять) ----
    private static final float ZOOM_MIN = 1.5F;   // минимальная кратность
    private static final float ZOOM_MAX = 8F;     // максимальная (больше 8 игра всё равно не даёт)
    private static final float ZOOM_STEP = 1.25F; // во сколько раз меняется кратность за один щелчок колеса
    private static final float ZOOM_DEFAULT = 3F; // кратность при первом включении
    private static final double HIGHLIGHT_RANGE = 64.0; // на каком расстоянии видно существ сквозь стены

    private float zoomLevel = ZOOM_DEFAULT;
    private boolean zooming;
    private float savedSensitivity;

    // ---- Данные от сервера ----
    private NBTTagCompound lastSync;
    private boolean syncDirty;
    private EntityPlayer syncedPlayer;

    /** Вызывается, когда от сервера пришёл список имплантов. */
    public void receiveSync(NBTTagCompound data) {
        this.lastSync = data;
        this.syncDirty = true;
    }

    private void applySync(Minecraft mc) {
        if (mc.thePlayer == null || lastSync == null) return;
        // Применяем данные, если они новые или если у нас появился новый объект игрока (респавн, смена мира)
        if (syncDirty || mc.thePlayer != syncedPlayer) {
            CyberPlayerProperties props = CyberPlayerProperties.get(mc.thePlayer);
            if (props != null) {
                props.loadNBTData(lastSync);
                syncedPlayer = mc.thePlayer;
                syncDirty = false;
            }
        }
    }

    @SubscribeEvent
    public void onDisconnect(FMLNetworkEvent.ClientDisconnectionFromServerEvent e) {
        lastSync = null;
        syncedPlayer = null;
        syncDirty = false;
        MantisClient.reset();
    }

    // ---- Зум ----

    private static boolean hasKiroshi(EntityPlayer player) {
        CyberPlayerProperties props = CyberPlayerProperties.get(player);
        return props != null && props.hasImplantItem(ModImplants.kiroshiOptics);
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getMinecraft();
        applySync(mc);
        MantisClient.tick(mc); // анимация клинков-богомола

        // Зум работает, пока: мы в мире, нет открытых окон, зажата клавиша и стоит оптика
        boolean want = mc.thePlayer != null
                && mc.currentScreen == null
                && ClientProxy.zoomKey != null
                && ClientProxy.zoomKey.getIsKeyPressed()
                && hasKiroshi(mc.thePlayer);

        if (want && !zooming) {
            zooming = true;
            savedSensitivity = mc.gameSettings.mouseSensitivity;
            updateSensitivity(mc);
        } else if (!want && zooming) {
            zooming = false;
            mc.gameSettings.mouseSensitivity = savedSensitivity; // возвращаем чувствительность мыши
        }
    }

    /** При зуме мышь должна вертеться медленнее, иначе целиться невозможно. */
    private void updateSensitivity(Minecraft mc) {
        float f = savedSensitivity * 0.6F + 0.2F;       // так игра считает чувствительность
        float effective = f * f * f * 8F / zoomLevel;   // делим на кратность зума
        float f2 = (float) Math.cbrt(effective / 8F);
        mc.gameSettings.mouseSensitivity = Math.max(0F, (f2 - 0.2F) / 0.6F);
    }

    /** Меняем угол обзора: чем больше зум, тем он меньше. Игра сама плавно подтягивает значение. */
    @SubscribeEvent
    public void onFov(FOVUpdateEvent e) {
        if (zooming) {
            e.newfov = e.fov / zoomLevel;
        }
    }

    /** Колесо мыши во время зума меняет кратность (и не листает хотбар). */
    @SubscribeEvent
    public void onMouse(MouseEvent e) {
        if (e.button == 0 && e.buttonstate) {
            Minecraft mc = Minecraft.getMinecraft();
            if (mc.currentScreen == null && mc.inGameHasFocus) MantisClient.onLeftClick(mc); // удар клинками
        }
        if (zooming && e.dwheel != 0) {
            zoomLevel = e.dwheel > 0 ? zoomLevel * ZOOM_STEP : zoomLevel / ZOOM_STEP;
            zoomLevel = Math.max(ZOOM_MIN, Math.min(ZOOM_MAX, zoomLevel));
            updateSensitivity(Minecraft.getMinecraft());
            e.setCanceled(true);
        }
    }

    // ---- Клинки-богомол: предметы в руке нельзя использовать, пока клинки выдвинуты ----

    private static boolean bladesBlockItem(EntityPlayer p) {
        return p.worldObj.isRemote && p == Minecraft.getMinecraft().thePlayer
                && MantisClient.isShown(p) && p.getHeldItem() != null;
    }

    /** ПКМ с предметом (еда, блоки, лук...): использование запрещено, действия с пустой рукой (двери, сундуки) работают. */
    @SubscribeEvent
    public void onInteract(PlayerInteractEvent e) {
        if (bladesBlockItem(e.entityPlayer)) {
            e.useItem = Event.Result.DENY;
        }
    }

    /** ПКМ по существу с предметом (кормление, стрижка). */
    @SubscribeEvent
    public void onEntityInteract(EntityInteractEvent e) {
        if (bladesBlockItem(e.entityPlayer)) {
            e.setCanceled(true);
        }
    }

    // ---- Цветокор и подсветка существ (работают, пока зажат зум) ----

    /** Цветокор экрана: рисуется под интерфейсом. */
    @SubscribeEvent
    public void onOverlayPre(RenderGameOverlayEvent.Pre e) {
        if (zooming && e.type == RenderGameOverlayEvent.ElementType.ALL) {
            OpticsVisuals.drawGrade(e.resolution.getScaledWidth(), e.resolution.getScaledHeight(),
                    0.55F, 0.92F, 1.0F, 1.0F, true);
        }
    }

    /** Контуры существ видны сквозь стены. */
    @SubscribeEvent
    public void onRenderWorldLast(RenderWorldLastEvent e) {
        if (zooming) {
            OpticsVisuals.drawEntityHighlights(e.partialTicks, HIGHLIGHT_RANGE);
        }
    }

    // ---- Рамка и надпись на экране ----

    @SubscribeEvent
    public void onOverlay(RenderGameOverlayEvent.Post e) {
        if (!zooming || e.type != RenderGameOverlayEvent.ElementType.ALL) return;
        Minecraft mc = Minecraft.getMinecraft();
        int w = e.resolution.getScaledWidth();
        int h = e.resolution.getScaledHeight();
        int cx = w / 2;
        int cy = h / 2;
        int bw = w / 6; // половина ширины рамки
        int bh = h / 6; // половина высоты рамки
        int len = 10;
        int cyan = 0xFF00FFFF;

        corner(cx - bw, cy - bh, 1, 1, len, cyan);
        corner(cx + bw, cy - bh, -1, 1, len, cyan);
        corner(cx - bw, cy + bh, 1, -1, len, cyan);
        corner(cx + bw, cy + bh, -1, -1, len, cyan);
        Gui.drawRect(cx - 4, cy, cx - 1, cy + 1, cyan); // маленький прицел
        Gui.drawRect(cx + 2, cy, cx + 5, cy + 1, cyan);

        String text = StatCollector.translateToLocalFormatted("ntmcp.hud.zoom", String.format("%.1f", zoomLevel));
        mc.fontRenderer.drawStringWithShadow(text, cx - mc.fontRenderer.getStringWidth(text) / 2, cy + bh + 5, cyan);
        GL11.glColor4f(1F, 1F, 1F, 1F);
    }

    /** Уголок рамки: (x, y) — вершина, sx/sy — в какую сторону идут линии. */
    private static void corner(int x, int y, int sx, int sy, int len, int color) {
        int x0 = sx > 0 ? x : x - 1;
        int y0 = sy > 0 ? y : y - 1;
        Gui.drawRect(Math.min(x, x + sx * len), y0, Math.max(x, x + sx * len), y0 + 1, color); // горизонталь
        Gui.drawRect(x0, Math.min(y, y + sy * len), x0 + 1, Math.max(y, y + sy * len), color); // вертикаль
    }
}
