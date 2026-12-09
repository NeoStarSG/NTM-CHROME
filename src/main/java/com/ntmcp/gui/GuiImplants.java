package com.ntmcp.gui;

import com.ntmcp.CyberpunkNTM;
import com.ntmcp.core.CyberPlayerProperties;
import com.ntmcp.implant.ImplantType;
import com.ntmcp.proxy.ClientProxy;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.inventory.Slot;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.StatCollector;
import org.lwjgl.opengl.GL11;

import java.util.List;

/**
 * Окно имплантов (клавиша I). Только рисование — вся логика слотов в ContainerImplants.
 *
 * Окно занимает весь экран. Фон — картинка textures/gui/implant_hud.png (1920x1080),
 * она масштабируется под экран с сохранением пропорций. Слоты расставляются
 * вокруг силуэта по раскладке из референса: слева категории, справа категории,
 * по бокам две вертикальные полоски, снизу инвентарь игрока.
 */
@SideOnly(Side.CLIENT)
public class GuiImplants extends GuiContainer {

    // ---- Картинка фона и где на ней силуэт (в пикселях исходной картинки) ----
    private static final ResourceLocation BACKGROUND =
            new ResourceLocation(CyberpunkNTM.MODID, "textures/gui/implant_hud.png");
    private static final double IMG_W = 1920.0;
    private static final double IMG_H = 1080.0;
    private static final double FIGURE_HALF_WIDTH = 208.0; // силуэт: x от 752 до 1168, центр 960

    // ---- Размеры интерфейса (в "масштабированных" пикселях Майнкрафта) ----
    private static final int P = 18;        // клетка слота (16 предмет + рамка)
    private static final int TITLE_H = 11;  // высота названия категории над слотами
    private static final int BAR_W = 8;     // ширина боковых полосок
    private static final int INV_H = 3 * P + 4 + P; // высота блока инвентаря игрока

    // ---- Цвета (ARGB). Стиль: циан #00FFFF и красный #FF003C ----
    private static final int BG_TOP = 0xFF1D0F14;
    private static final int BG_BOTTOM = 0xFF050B12;
    private static final int CYAN = 0xFF00FFFF;
    private static final int RED = 0xFFFF003C;
    private static final int RED_DIM = 0xAAFF003C;
    private static final int TEXT_TITLE = 0xFFFF5566;
    private static final int SLOT_FILL = 0xCC080A10;
    private static final int INV_BORDER = 0xFF2A3340;
    private static final int LABEL_BACK = 0x99000000;

    private final ContainerImplants container;

    // Считаются в layout() при каждом открытии/изменении размера окна
    private double bgX, bgY, bgW, bgH;
    private int leftEdge;     // правый край левых слотов
    private int rightStart;   // левый край правых слотов
    private int blocksTop;    // верх первого ряда категорий
    private int blockH;       // высота одного ряда категорий
    private int invLeft, invTop;

    // ---- Анимация открытия (полсекунды) ----
    private static final long OPEN_MS = 500L; // сколько длится анимация
    private static final int SLIDE_X = 70;    // с какого расстояния выезжают слоты по бокам
    private static final int SLIDE_Y = 40;    // с какого расстояния поднимается инвентарь снизу

    private final long openStart = Minecraft.getSystemTime();
    private float anim = 0F;                  // ход анимации: 0 = только открыли, 1 = закончена
    private int[] baseX = new int[0];         // настоящие позиции слотов (без смещения анимации)
    private int[] baseY = new int[0];

    public GuiImplants(ContainerImplants container) {
        super(container);
        this.container = container;
    }

    @Override
    public void initGui() {
        // Окно на весь экран. Нужно выставить размеры ДО super.initGui(),
        // тогда guiLeft и guiTop станут 0 и координаты слотов = координаты на экране.
        this.xSize = this.width;
        this.ySize = this.height;
        super.initGui();
        layout();
    }

    /** Расставляет все слоты по экрану. Сервер координаты слотов не использует — только клиент. */
    private void layout() {
        final int w = this.width;
        final int h = this.height;

        // Фон "вписываем" в экран с сохранением пропорций
        double s = Math.min(w / IMG_W, h / IMG_H);
        bgW = IMG_W * s;
        bgH = IMG_H * s;
        bgX = (w - bgW) / 2.0;
        bgY = (h - bgH) / 2.0;
        int figureHalf = (int) (FIGURE_HALF_WIDTH * s);

        int centerX = w / 2;
        leftEdge = centerX - figureHalf - 10;
        rightStart = centerX + figureHalf + 10;

        // Инвентарь игрока — внизу по центру
        invTop = h - INV_H - 6;
        invLeft = centerX - (9 * P) / 2;

        // Пять рядов категорий делят место между верхом экрана и инвентарём
        int topMargin = 6;
        int area = invTop - 4 - topMargin;
        blockH = Math.max(TITLE_H + P, Math.min(36, area / 5));
        blocksTop = topMargin;

        List slots = this.inventorySlots.inventorySlots;

        for (ImplantType t : ImplantType.values()) {
            int boxY = blocksTop + t.getRow() * blockH + TITLE_H;
            int n = t.getSlotCount();
            for (int k = 0; k < n; k++) {
                // Слоты рук отзеркалены: правый слот ("П") стоит справа, левый ("Л") слева
                int pos = (t == ImplantType.ARMS && n == 2) ? (n - 1 - k) : k;
                int boxX = t.isLeftColumn() ? leftEdge - (n - pos) * P : rightStart + pos * P;
                Slot slot = (Slot) slots.get(t.getFirstSlot() + k);
                slot.xDisplayPosition = boxX + 1;
                slot.yDisplayPosition = boxY + 1;
            }
        }

        int base = ImplantType.TOTAL_SLOTS;
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                Slot slot = (Slot) slots.get(base + col + row * 9);
                slot.xDisplayPosition = invLeft + col * P + 1;
                slot.yDisplayPosition = invTop + row * P + 1;
            }
        }
        for (int col = 0; col < 9; col++) {
            Slot slot = (Slot) slots.get(base + 27 + col);
            slot.xDisplayPosition = invLeft + col * P + 1;
            slot.yDisplayPosition = invTop + 3 * P + 4 + 1;
        }

        // Запоминаем настоящие позиции: во время анимации слоты временно смещаются, потом возвращаются сюда
        baseX = new int[slots.size()];
        baseY = new int[slots.size()];
        for (int i = 0; i < slots.size(); i++) {
            Slot saved = (Slot) slots.get(i);
            baseX[i] = saved.xDisplayPosition;
            baseY[i] = saved.yDisplayPosition;
        }
    }

    /** На сколько сейчас смещены боковые элементы (0, когда анимация закончилась). */
    private int slideX() {
        return (int) ((1F - anim) * SLIDE_X);
    }

    private int slideY() {
        return (int) ((1F - anim) * SLIDE_Y);
    }

    /** Каждый кадр: считаем ход анимации и сдвигаем слоты. Слоты слева выезжают слева, справа справа, инвентарь снизу. */
    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        float p = Math.min(1F, (Minecraft.getSystemTime() - openStart) / (float) OPEN_MS);
        float rest = 1F - p;
        anim = 1F - rest * rest * rest; // быстрый старт и плавная остановка
        applySlide();
        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    private void applySlide() {
        List slots = this.inventorySlots.inventorySlots;
        if (baseX.length != slots.size()) return;
        int sx = slideX();
        int sy = slideY();
        for (int i = 0; i < slots.size(); i++) {
            Slot s = (Slot) slots.get(i);
            if (i < ImplantType.TOTAL_SLOTS) {
                s.xDisplayPosition = baseX[i] + (ImplantType.forSlot(i).isLeftColumn() ? -sx : sx);
                s.yDisplayPosition = baseY[i];
            } else {
                s.xDisplayPosition = baseX[i];
                s.yDisplayPosition = baseY[i] + sy;
            }
        }
    }

    /** Поверх всего во время анимации: затемнение, которое уходит, и циановая линия сканирования сверху вниз. */
    @Override
    protected void drawGuiContainerForegroundLayer(int mouseX, int mouseY) {
        if (anim >= 1F) return;
        boolean light = GL11.glIsEnabled(GL11.GL_LIGHTING);
        boolean depth = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        GL11.glDisable(GL11.GL_LIGHTING);
        GL11.glDisable(GL11.GL_DEPTH_TEST);

        int alpha = (int) (255F * (1F - anim));
        if (alpha > 0) {
            drawRect(0, 0, this.width, this.height, alpha << 24);
        }
        int y = (int) (anim * this.height);
        drawGradientRect(0, Math.max(0, y - 30), this.width, y, 0x0000FFFF, 0x5500FFFF); // шлейф за линией
        drawRect(0, y, this.width, y + 1, CYAN);

        if (light) GL11.glEnable(GL11.GL_LIGHTING);
        if (depth) GL11.glEnable(GL11.GL_DEPTH_TEST);
    }

    @Override
    protected void drawGuiContainerBackgroundLayer(float partialTicks, int mouseX, int mouseY) {
        // 1. Фон: градиент на весь экран + картинка с силуэтом
        drawGradientRect(0, 0, this.width, this.height, BG_TOP, BG_BOTTOM);
        GL11.glColor4f(1F, 1F, 1F, 1F);
        this.mc.getTextureManager().bindTexture(BACKGROUND);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
        drawImage(bgX, bgY, bgW, bgH);

        // 2. Подложка под инвентарь игрока
        drawRect(invLeft - 6, invTop - 6 + slideY(), invLeft + 9 * P + 6, invTop + INV_H + 4 + slideY(), 0x99000000);

        // 3. Рамки слотов
        List slots = this.inventorySlots.inventorySlots;
        for (int i = 0; i < slots.size(); i++) {
            Slot s = (Slot) slots.get(i);
            int bx = s.xDisplayPosition - 1;
            int by = s.yDisplayPosition - 1;
            int border;
            if (i < ImplantType.TOTAL_SLOTS) {
                border = s.getHasStack() ? CYAN : RED_DIM;
            } else {
                border = INV_BORDER;
            }
            drawRect(bx, by, bx + P, by + P, border);
            drawRect(bx + 1, by + 1, bx + P - 1, by + P - 1, SLOT_FILL);
        }

        // 4. Названия категорий (слева — прижаты вправо, справа — влево) + буквы П/Л у рук
        for (ImplantType t : ImplantType.values()) {
            String title = StatCollector.translateToLocal(t.getLangKey());
            int tw = this.fontRendererObj.getStringWidth(title);
            int ty = blocksTop + t.getRow() * blockH;
            int tx = t.isLeftColumn() ? leftEdge - tw - slideX() : rightStart + slideX();
            drawRect(tx - 2, ty, tx + tw + 2, ty + 10, LABEL_BACK);
            this.fontRendererObj.drawString(title, tx, ty + 1, TEXT_TITLE);

            if (t == ImplantType.ARMS && t.getSlotCount() == 2) {
                for (int k = 0; k < t.getSlotCount(); k++) {
                    Slot s = (Slot) slots.get(t.getFirstSlot() + k);
                    if (s.getHasStack()) continue;
                    String side = StatCollector.translateToLocal(k == 0 ? "ntmcp.slot.right" : "ntmcp.slot.left");
                    int sw = this.fontRendererObj.getStringWidth(side);
                    this.fontRendererObj.drawString(side, s.xDisplayPosition + 16 - sw, s.yDisplayPosition + 8, TEXT_TITLE);
                }
            }
        }

        // 5. Боковые полоски
        drawBars();
    }

    private void drawBars() {
        CyberPlayerProperties p = this.container.getProps();
        int sx = slideX(); // смещение полосок во время анимации
        int barTop = 28;
        int barBottom = this.height - 10;
        int barHeight = barBottom - barTop;

        // Левая: сколько слотов занято
        int installed = p.getInstalledCount();
        String leftLabel = StatCollector.translateToLocal("ntmcp.gui.implants");
        String leftValue = installed + " / " + ImplantType.TOTAL_SLOTS;
        this.fontRendererObj.drawString(leftLabel, 6 - sx, 4, TEXT_TITLE);
        this.fontRendererObj.drawString(leftValue, 6 - sx, 15, CYAN);
        drawBar(8 - sx, barTop, barBottom);
        int fill = (int) (barHeight * (installed / (float) ImplantType.TOTAL_SLOTS));
        drawRect(8 - sx, barBottom - fill, 8 - sx + BAR_W, barBottom, RED);

        // Правая: человечность (циан), красным сверху — часть, "отданная" имплантам
        float hum = p.getHumanity();
        float max = p.getMaxHumanity();
        String rightLabel = StatCollector.translateToLocal("ntmcp.gui.humanity");
        String rightValue = Math.round(hum) + " / " + Math.round(max);
        this.fontRendererObj.drawString(rightLabel, this.width - 6 + sx - this.fontRendererObj.getStringWidth(rightLabel), 4, TEXT_TITLE);
        this.fontRendererObj.drawString(rightValue, this.width - 6 + sx - this.fontRendererObj.getStringWidth(rightValue), 15, CYAN);
        int rx = this.width - 8 + sx - BAR_W;
        drawBar(rx, barTop, barBottom);
        int locked = (int) (barHeight * (1F - max / CyberPlayerProperties.BASE_HUMANITY));
        drawRect(rx, barTop, rx + BAR_W, barTop + locked, RED_DIM);
        int cyanFill = (int) (barHeight * (hum / CyberPlayerProperties.BASE_HUMANITY));
        drawRect(rx, barBottom - cyanFill, rx + BAR_W, barBottom, CYAN);
    }

    /** Пустая рамка полоски. */
    private void drawBar(int x, int top, int bottom) {
        drawRect(x - 1, top - 1, x + BAR_W + 1, bottom + 1, INV_BORDER);
        drawRect(x, top, x + BAR_W, bottom, 0xFF05080F);
    }

    /** Рисует всю картинку фона прямоугольником (стандартный метод Майнкрафта умеет только 256x256). */
    private void drawImage(double x, double y, double w, double h) {
        Tessellator t = Tessellator.instance;
        t.startDrawingQuads();
        t.addVertexWithUV(x, y + h, this.zLevel, 0.0, 1.0);
        t.addVertexWithUV(x + w, y + h, this.zLevel, 1.0, 1.0);
        t.addVertexWithUV(x + w, y, this.zLevel, 1.0, 0.0);
        t.addVertexWithUV(x, y, this.zLevel, 0.0, 0.0);
        t.draw();
    }

    /** Та же клавиша (I), что открыла окно, его и закрывает. */
    @Override
    protected void keyTyped(char typedChar, int keyCode) {
        if (ClientProxy.openImplants != null && keyCode == ClientProxy.openImplants.getKeyCode()) {
            this.mc.thePlayer.closeScreen();
            return;
        }
        super.keyTyped(typedChar, keyCode);
    }
}
