package com.ntmcp.client;

import com.ntmcp.CyberpunkNTM;
import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.entity.RenderPlayer;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.event.RenderPlayerEvent;
import org.lwjgl.opengl.GL11;

/**
 * Клинки от третьего лица (на других игроках и на тебе в режиме F5).
 *  - пока клинки выдвинуты, руки игрока вытянуты вперёд;
 *  - клинки рисуются на руках и играют доставание/убирание (удар виден только от первого лица).
 */
@SideOnly(Side.CLIENT)
public class MantisThirdPerson {

    private static final ResourceLocation TEXTURE =
            new ResourceLocation(CyberpunkNTM.MODID, "textures/models/mantis_blades.png");
    private static final float SCALE = 0.0625F;

    private final ModelMantisBlades model = new ModelMantisBlades();

    // Предмет, который мы на время рисования игрока "убрали" из руки (вернём сразу после)
    private EntityPlayer hiddenOwner;
    private int hiddenIndex;
    private ItemStack hiddenStack;

    // Взмах руки, который мы на время рисования обнуляем (чтобы рука не махала при ударе клинками)
    private EntityPlayer swingOwner;
    private float savedSwing;
    private float savedPrevSwing;

    /**
     * Перед рисованием игрока: вытягиваем руки вперёд (поза "лук") и прячем предмет из руки.
     * Приоритет самый низкий, чтобы сработать после всех остальных модов (если кто-то отменит рисование,
     * мы вообще не будем ничего трогать).
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onPre(RenderPlayerEvent.Pre e) {
        if (!MantisClient.isShown(e.entityPlayer)) return;
        hideHeldItem(e.entityPlayer);
        suppressSwing(e.entityPlayer);
        RenderPlayer r = e.renderer;
        r.modelBipedMain.aimedBow = true;
        r.modelArmorChestplate.aimedBow = true; // чтобы броня повторяла позу
        r.modelArmor.aimedBow = true;
    }

    /** Убирает предмет из руки только на время рисования (на клиенте, это не меняет инвентарь на сервере). */
    private void hideHeldItem(EntityPlayer p) {
        int idx = p.inventory.currentItem;
        if (idx < 0 || idx >= p.inventory.mainInventory.length || p.inventory.mainInventory[idx] == null) return;
        hiddenOwner = p;
        hiddenIndex = idx;
        hiddenStack = p.inventory.mainInventory[idx];
        p.inventory.mainInventory[idx] = null;
    }

    /** Обнуляем взмах руки на время рисования: при ударе клинки играют свою анимацию, а сама рука не машет. */
    private void suppressSwing(EntityPlayer p) {
        swingOwner = p;
        savedSwing = p.swingProgress;
        savedPrevSwing = p.prevSwingProgress;
        p.swingProgress = 0F;
        p.prevSwingProgress = 0F;
    }

    /** Возвращаем предмет и взмах на место сразу после рисования. */
    @SubscribeEvent
    public void onPost(RenderPlayerEvent.Post e) {
        if (swingOwner != null) {
            swingOwner.swingProgress = savedSwing;
            swingOwner.prevSwingProgress = savedPrevSwing;
            swingOwner = null;
        }
        if (hiddenOwner != null) {
            hiddenOwner.inventory.mainInventory[hiddenIndex] = hiddenStack;
            hiddenOwner = null;
            hiddenStack = null;
        }
    }

    /** После рисования игрока: рисуем клинки на его руках. */
    @SubscribeEvent
    public void onSpecialsPost(RenderPlayerEvent.Specials.Post e) {
        EntityPlayer player = e.entityPlayer;
        MantisAnimation.Pose pose = MantisClient.poseFor(player, e.partialRenderTick, false);
        if (pose == null) return;

        model.applyPose(pose);
        Minecraft.getMinecraft().getTextureManager().bindTexture(TEXTURE);
        GL11.glColor4f(1F, 1F, 1F, 1F);

        // Правая рука: точка вращения (-5, 2, 0). Левая: (5, 2, 0). Рисуем клинки только там, где стоят импланты.
        int sides = MantisClient.sides(player);
        if ((sides & 1) != 0) drawOnArm(e.renderer.modelBipedMain.bipedRightArm, -5F, true);
        if ((sides & 2) != 0) drawOnArm(e.renderer.modelBipedMain.bipedLeftArm, 5F, false);
    }

    private void drawOnArm(ModelRenderer arm, float armPointX, boolean right) {
        GL11.glPushMatrix();
        arm.postRender(SCALE); // переходим в систему координат руки (учитывает её поворот)
        // Модель клинков записана в системе координат всего тела, возвращаем начало координат
        GL11.glTranslatef(-armPointX * SCALE, -2F * SCALE, 0F);
        if (right) {
            model.renderRight(SCALE);
        } else {
            model.renderLeft(SCALE);
        }
        GL11.glPopMatrix();
    }
}
