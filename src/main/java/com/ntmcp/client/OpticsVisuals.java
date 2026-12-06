package com.ntmcp.client;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.player.EntityPlayer;
import org.lwjgl.opengl.GL11;

/** Рисование эффектов оптики: цветокоррекция экрана и подсветка существ сквозь стены. */
@SideOnly(Side.CLIENT)
public class OpticsVisuals {

    // ---------------- Цветокор ----------------

    /**
     * Накладывает на экран "киберпанковский" цветокор: холодный циановый тон, розовая подсветка сверху,
     * тёмная виньетка по краям и тонкие линии развёртки.
     *
     * tr/tg/tb — цвет тонировки (1.0 = без изменений), strength — сила эффекта 0..1.
     */
    public static void drawGrade(int w, int h, float tr, float tg, float tb, float strength, boolean scanlines) {
        // Событие Pre(ALL) срабатывает ДО того, как игра переключается на 2D-рисование интерфейса.
        // Включаем 2D-режим сами, иначе всё нарисованное ниже окажется в 3D-проекции мира и будет невидимо.
        Minecraft.getMinecraft().entityRenderer.setupOverlayRendering();

        Tessellator t = Tessellator.instance;
        boolean blendWas = GL11.glIsEnabled(GL11.GL_BLEND);
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        GL11.glDisable(GL11.GL_ALPHA_TEST);
        GL11.glEnable(GL11.GL_BLEND);

        // 1. Умножение цвета: вымываем тёплые тона, картинка уходит в холодный циан
        GL11.glBlendFunc(GL11.GL_DST_COLOR, GL11.GL_ZERO);
        t.startDrawingQuads();
        t.setColorRGBA_F(1F - (1F - tr) * strength, 1F - (1F - tg) * strength, 1F - (1F - tb) * strength, 1F);
        quad(t, 0, 0, w, h);
        t.draw();

        // 2. Добавляем свечение: розово-красное сверху, голубое снизу (как неоновая подсветка)
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
        t.startDrawingQuads();
        vGradient(t, 0, 0, w, h * 0.55F, 1F, 0.10F, 0.45F, 0.16F * strength, 0F);
        vGradient(t, 0, h * 0.45F, w, h, 0F, 0.60F, 1F, 0F, 0.14F * strength);
        t.draw();

        // 3. Виньетка: затемнение по краям
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        float vw = w * 0.22F;
        float vh = h * 0.22F;
        float va = 0.65F * strength;
        t.startDrawingQuads();
        hGradient(t, 0, 0, vw, h, 0F, 0F, 0F, va, 0F);
        hGradient(t, w - vw, 0, w, h, 0F, 0F, 0F, 0F, va);
        vGradient(t, 0, 0, w, vh, 0F, 0F, 0F, va, 0F);
        vGradient(t, 0, h - vh, w, h, 0F, 0F, 0F, 0F, va);
        t.draw();

        // 4. Линии развёртки
        if (scanlines) {
            t.startDrawingQuads();
            t.setColorRGBA_F(0F, 0F, 0F, 0.13F * strength);
            for (int y = 0; y < h; y += 2) {
                quad(t, 0, y, w, y + 1);
            }
            t.draw();
        }

        GL11.glEnable(GL11.GL_TEXTURE_2D);
        GL11.glEnable(GL11.GL_ALPHA_TEST);
        if (!blendWas) GL11.glDisable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GL11.glColor4f(1F, 1F, 1F, 1F);
    }

    private static void quad(Tessellator t, float x0, float y0, float x1, float y1) {
        t.addVertex(x0, y1, 0);
        t.addVertex(x1, y1, 0);
        t.addVertex(x1, y0, 0);
        t.addVertex(x0, y0, 0);
    }

    /** Прямоугольник с плавным изменением прозрачности сверху вниз. */
    private static void vGradient(Tessellator t, float x0, float y0, float x1, float y1,
                                  float r, float g, float b, float aTop, float aBottom) {
        t.setColorRGBA_F(r, g, b, aBottom);
        t.addVertex(x0, y1, 0);
        t.addVertex(x1, y1, 0);
        t.setColorRGBA_F(r, g, b, aTop);
        t.addVertex(x1, y0, 0);
        t.addVertex(x0, y0, 0);
    }

    /** Прямоугольник с плавным изменением прозрачности слева направо. */
    private static void hGradient(Tessellator t, float x0, float y0, float x1, float y1,
                                  float r, float g, float b, float aLeft, float aRight) {
        t.setColorRGBA_F(r, g, b, aLeft);
        t.addVertex(x0, y1, 0);
        t.setColorRGBA_F(r, g, b, aRight);
        t.addVertex(x1, y1, 0);
        t.addVertex(x1, y0, 0);
        t.setColorRGBA_F(r, g, b, aLeft);
        t.addVertex(x0, y0, 0);
    }

    // ---------------- Подсветка существ сквозь стены ----------------

    /**
     * Рисует контуры существ поверх всего мира, игнорируя стены.
     * Враги красные, игроки голубые, остальные жёлтые.
     */
    @SuppressWarnings("rawtypes")
    public static void drawEntityHighlights(float partialTicks, double range) {
        Minecraft mc = Minecraft.getMinecraft();
        EntityPlayer self = mc.thePlayer;
        if (self == null || mc.theWorld == null) return;

        boolean tex = GL11.glIsEnabled(GL11.GL_TEXTURE_2D);
        boolean light = GL11.glIsEnabled(GL11.GL_LIGHTING);
        boolean depth = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        boolean blend = GL11.glIsEnabled(GL11.GL_BLEND);

        GL11.glDisable(GL11.GL_TEXTURE_2D);
        GL11.glDisable(GL11.GL_LIGHTING);
        GL11.glDisable(GL11.GL_DEPTH_TEST); // вот это и даёт "видно сквозь стены"
        GL11.glDepthMask(false);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GL11.glLineWidth(2F);

        double rangeSq = range * range;
        Tessellator t = Tessellator.instance;

        for (Object o : mc.theWorld.loadedEntityList) {
            if (!(o instanceof EntityLivingBase) || o == self) continue;
            EntityLivingBase e = (EntityLivingBase) o;
            if (e.isDead || e.getDistanceSqToEntity(self) > rangeSq) continue;

            float r, g, b;
            if (e instanceof IMob) {
                r = 1F; g = 0F; b = 0.24F;
            } else if (e instanceof EntityPlayer) {
                r = 0F; g = 1F; b = 1F;
            } else {
                r = 1F; g = 0.9F; b = 0F;
            }

            double x = e.lastTickPosX + (e.posX - e.lastTickPosX) * partialTicks - RenderManager.renderPosX;
            double y = e.lastTickPosY + (e.posY - e.lastTickPosY) * partialTicks - RenderManager.renderPosY;
            double z = e.lastTickPosZ + (e.posZ - e.lastTickPosZ) * partialTicks - RenderManager.renderPosZ;
            double hw = e.width / 2.0;
            double x0 = x - hw, x1 = x + hw, y0 = y, y1 = y + e.height, z0 = z - hw, z1 = z + hw;

            // Лёгкая заливка
            t.startDrawingQuads();
            t.setColorRGBA_F(r, g, b, 0.09F);
            box(t, x0, y0, z0, x1, y1, z1);
            t.draw();

            // Контур
            t.startDrawing(GL11.GL_LINES);
            t.setColorRGBA_F(r, g, b, 0.95F);
            edges(t, x0, y0, z0, x1, y1, z1);
            t.draw();
        }

        GL11.glLineWidth(1F);
        GL11.glDepthMask(true);
        if (!blend) GL11.glDisable(GL11.GL_BLEND);
        if (depth) GL11.glEnable(GL11.GL_DEPTH_TEST);
        if (light) GL11.glEnable(GL11.GL_LIGHTING);
        if (tex) GL11.glEnable(GL11.GL_TEXTURE_2D);
        GL11.glColor4f(1F, 1F, 1F, 1F);
    }

    private static void box(Tessellator t, double x0, double y0, double z0, double x1, double y1, double z1) {
        t.addVertex(x0, y0, z0); t.addVertex(x1, y0, z0); t.addVertex(x1, y0, z1); t.addVertex(x0, y0, z1); // низ
        t.addVertex(x0, y1, z0); t.addVertex(x0, y1, z1); t.addVertex(x1, y1, z1); t.addVertex(x1, y1, z0); // верх
        t.addVertex(x0, y0, z0); t.addVertex(x0, y1, z0); t.addVertex(x1, y1, z0); t.addVertex(x1, y0, z0); // север
        t.addVertex(x0, y0, z1); t.addVertex(x1, y0, z1); t.addVertex(x1, y1, z1); t.addVertex(x0, y1, z1); // юг
        t.addVertex(x0, y0, z0); t.addVertex(x0, y0, z1); t.addVertex(x0, y1, z1); t.addVertex(x0, y1, z0); // запад
        t.addVertex(x1, y0, z0); t.addVertex(x1, y1, z0); t.addVertex(x1, y1, z1); t.addVertex(x1, y0, z1); // восток
    }

    private static void edges(Tessellator t, double x0, double y0, double z0, double x1, double y1, double z1) {
        line(t, x0, y0, z0, x1, y0, z0); line(t, x1, y0, z0, x1, y0, z1);
        line(t, x1, y0, z1, x0, y0, z1); line(t, x0, y0, z1, x0, y0, z0);
        line(t, x0, y1, z0, x1, y1, z0); line(t, x1, y1, z0, x1, y1, z1);
        line(t, x1, y1, z1, x0, y1, z1); line(t, x0, y1, z1, x0, y1, z0);
        line(t, x0, y0, z0, x0, y1, z0); line(t, x1, y0, z0, x1, y1, z0);
        line(t, x1, y0, z1, x1, y1, z1); line(t, x0, y0, z1, x0, y1, z1);
    }

    private static void line(Tessellator t, double ax, double ay, double az, double bx, double by, double bz) {
        t.addVertex(ax, ay, az);
        t.addVertex(bx, by, bz);
    }
}
