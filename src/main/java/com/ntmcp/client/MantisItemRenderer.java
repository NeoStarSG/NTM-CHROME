package com.ntmcp.client;

import com.ntmcp.CyberpunkNTM;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityClientPlayerMP;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.renderer.ItemRenderer;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.entity.RenderPlayer;
import net.minecraft.util.MathHelper;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;

/**
 * Рисование рук от первого лица.
 *
 * Пока клинки убраны, всё рисуется как в обычной игре (вызывается оригинальный код).
 * Когда клинки выдвинуты (или выдвигаются), рисуем свои две руки с клинками:
 * поза руки скопирована из ванильной, левая получена зеркальным отражением.
 * Предмет в руке при этом не показывается: руки "заняты" клинками.
 */
@SideOnly(Side.CLIENT)
public class MantisItemRenderer extends ItemRenderer {

    private static final ResourceLocation BLADE_TEXTURE =
            new ResourceLocation(CyberpunkNTM.MODID, "textures/models/mantis_blades.png");
    private static final float SCALE = 0.0625F; // 1 пиксель модели = 1/16 блока

    /**
     * Куда на руке ставить клинок: поворот вокруг руки (в градусах) и сдвиг наружу (в пикселях модели).
     * 0 = сбоку руки (как в модели), 45 = ровно сверху, 90 = на внешней грани.
     * Сдвиг нужен, чтобы клинок не врезался в угол руки.
     */
    private static final float BLADE_ROLL = 45F;
    private static final float BLADE_LIFT = 0.83F;

    private final Minecraft mc;
    private final ModelMantisBlades model = new ModelMantisBlades();

    public MantisItemRenderer(Minecraft mc) {
        super(mc);
        this.mc = mc;
    }

    @Override
    public void renderItemInFirstPerson(float partialTicks) {
        EntityClientPlayerMP player = mc.thePlayer;
        MantisAnimation.Pose pose = player == null || player.isInvisible()
                ? null : MantisClient.poseFor(player, partialTicks, true);
        if (pose == null) {
            super.renderItemInFirstPerson(partialTicks); // обычная рука
            return;
        }
        model.applyPose(pose); // ставим клинки в позу текущего кадра анимации

        // Направление света зависит от взгляда игрока (как в оригинале)
        float pitch = player.prevRotationPitch + (player.rotationPitch - player.prevRotationPitch) * partialTicks;
        float yaw = player.prevRotationYaw + (player.rotationYaw - player.prevRotationYaw) * partialTicks;
        GL11.glPushMatrix();
        GL11.glRotatef(pitch, 1F, 0F, 0F);
        GL11.glRotatef(yaw, 0F, 1F, 0F);
        RenderHelper.enableStandardItemLighting();
        GL11.glPopMatrix();

        // Лёгкое покачивание рук при повороте головы (как в оригинале)
        float armPitch = player.prevRenderArmPitch + (player.renderArmPitch - player.prevRenderArmPitch) * partialTicks;
        float armYaw = player.prevRenderArmYaw + (player.renderArmYaw - player.prevRenderArmYaw) * partialTicks;
        GL11.glRotatef((player.rotationPitch - armPitch) * 0.1F, 1F, 0F, 0F);
        GL11.glRotatef((player.rotationYaw - armYaw) * 0.1F, 0F, 1F, 0F);

        // Освещённость места, где стоит игрок
        int light = mc.theWorld.getLightBrightnessForSkyBlocks(
                MathHelper.floor_double(player.posX), MathHelper.floor_double(player.posY), MathHelper.floor_double(player.posZ), 0);
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, (float) (light % 65536), (float) (light / 65536));
        GL11.glColor4f(1F, 1F, 1F, 1F);

        GL11.glEnable(GL12.GL_RESCALE_NORMAL);
        RenderPlayer renderPlayer = (RenderPlayer) RenderManager.instance.getEntityRenderObject(player);

        int sides = MantisClient.sides(player); // на каких руках стоят клинки
        boolean swingRight = MantisClient.swingRight(player);
        if ((sides & 1) != 0) drawArm(player, renderPlayer, partialTicks, 1, swingRight);   // правая
        if ((sides & 2) != 0) drawArm(player, renderPlayer, partialTicks, -1, !swingRight); // левая

        GL11.glDisable(GL12.GL_RESCALE_NORMAL);
        RenderHelper.disableStandardItemLighting();
    }

    /**
     * side = 1 — правая рука, side = -1 — левая.
     * Позиция и повороты скопированы из ванильного кода пустой руки. Для левой руки все смещения по X
     * и повороты вокруг осей Y и Z взяты с обратным знаком, это и есть зеркальное отражение позы.
     */
    private void drawArm(EntityClientPlayerMP p, RenderPlayer renderPlayer, float pt, int side, boolean swinging) {
        float s = side;
        // Взмах руки (ванильный) двигает только ту руку, которая бьёт
        float swing = swinging ? p.getSwingProgress(pt) : 0F;
        float a = MathHelper.sin(swing * (float) Math.PI);
        float b = MathHelper.sin(MathHelper.sqrt_float(swing) * (float) Math.PI);
        float c = MathHelper.sin(swing * swing * (float) Math.PI);

        GL11.glPushMatrix();
        // Смещение при взмахе
        GL11.glTranslatef(-b * 0.3F * s, MathHelper.sin(MathHelper.sqrt_float(swing) * (float) Math.PI * 2F) * 0.4F, -a * 0.4F);
        // Положение руки перед камерой
        GL11.glTranslatef(0.64F * s, -0.6F, -0.72F);
        GL11.glRotatef(45F * s, 0F, 1F, 0F);
        GL11.glRotatef(b * 70F * s, 0F, 1F, 0F);
        GL11.glRotatef(-c * 20F * s, 0F, 0F, 1F);

        mc.getTextureManager().bindTexture(p.getLocationSkin());
        GL11.glTranslatef(-1F * s, 3.6F, 3.5F);
        GL11.glRotatef(120F * s, 0F, 0F, 1F);
        GL11.glRotatef(200F, 1F, 0F, 0F);
        GL11.glRotatef(-135F * s, 0F, 1F, 0F);
        GL11.glTranslatef(5.6F * s, 0F, 0F);

        // Сама рука (скин игрока)
        if (side > 0) {
            renderPlayer.renderFirstPersonArm(p);
        } else {
            ModelBiped biped = renderPlayer.modelBipedMain;
            GL11.glColor3f(1F, 1F, 1F);
            biped.onGround = 0F;
            biped.setRotationAngles(0F, 0F, 0F, 0F, 0F, SCALE, p);
            biped.bipedLeftArm.render(SCALE);
        }

        // Клинок на этой руке (в той же системе координат, что и рука)
        mc.getTextureManager().bindTexture(BLADE_TEXTURE);
        GL11.glColor4f(1F, 1F, 1F, 1F);
        // Поворачиваем клинок вокруг руки, чтобы он лежал сверху, а не сбоку
        float armX = side > 0 ? -6F : 6F; // ось руки в системе координат модели
        GL11.glTranslatef(armX * SCALE, 0F, 0F);
        GL11.glRotatef(BLADE_ROLL * s, 0F, 1F, 0F);
        GL11.glTranslatef(0F, 0F, -BLADE_LIFT * SCALE);
        GL11.glTranslatef(-armX * SCALE, 0F, 0F);
        if (side > 0) {
            model.renderRight(SCALE);
        } else {
            model.renderLeft(SCALE);
        }
        GL11.glPopMatrix();
    }
}
