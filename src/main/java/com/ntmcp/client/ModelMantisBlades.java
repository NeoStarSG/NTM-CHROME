package com.ntmcp.client;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelRenderer;

import java.util.ArrayList;
import java.util.List;

/**
 * Модель клинков-богомола из Blockbench, приведённая к виду для Minecraft 1.7.10.
 *
 * Отличия от Java-экспорта Blockbench:
 *  - исправлены имена (в Java нельзя пробелы) и вместо ModelBox(..., false) используется addBox();
 *  - точки вращения костей взяты из самого проекта Blockbench (в Java-экспорте для кости bone2 она потерялась,
 *    а твоя анимация удара вращает именно её);
 *  - кости называются так же, как в Blockbench, чтобы анимации находили их по имени.
 *
 * Модель рисуется в системе координат игрока (как рука): правый клинок у правой руки, левый у левой.
 */
@SideOnly(Side.CLIENT)
public class ModelMantisBlades extends ModelBase {

    /** Кость, которую двигает анимация, и её исходное положение. */
    private static class Part {
        final String name;
        final ModelRenderer renderer;
        final float baseX, baseY, baseZ;
        final float baseRotX, baseRotY, baseRotZ;

        Part(String name, ModelRenderer r) {
            this.name = name;
            this.renderer = r;
            this.baseX = r.rotationPointX;
            this.baseY = r.rotationPointY;
            this.baseZ = r.rotationPointZ;
            this.baseRotX = r.rotateAngleX;
            this.baseRotY = r.rotateAngleY;
            this.baseRotZ = r.rotateAngleZ;
        }
    }

    private final List<Part> parts = new ArrayList<Part>();
    private final ModelRenderer rightRoot;
    private final ModelRenderer leftRoot;

    public ModelMantisBlades() {
        // ВАЖНО: размер текстуры задаём до создания частей
        this.textureWidth = 64;
        this.textureHeight = 64;

        // Правый клинок: названия костей и координаты текстуры (U, V) корпуса, шарнира, лезвия и острия
        rightRoot = buildSide(0F, new String[]{"mantis blade_r", "bone2", "bone", "bone3"},
                40, 16, 32, 32, 40, 26, 40, 33);
        // Левый: сдвинут на 12 пикселей вправо, своя часть текстуры
        leftRoot = buildSide(12F, new String[]{"mantis_blade_l", "bone4", "bone5", "bone6"},
                40, 21, 32, 36, 32, 40, 36, 40);
    }

    private ModelRenderer buildSide(float xOffset, String[] n,
                                    int hu, int hv, int ju, int jv, int mu, int mv, int tu, int tv) {
        // Корпус (браслет на предплечье)
        ModelRenderer housing = new ModelRenderer(this);
        housing.setRotationPoint(xOffset, 24F, 0F);
        housing.setTextureOffset(hu, hv).addBox(-7F, -19F, -2.5F, 2, 4, 1);

        // Шарнир и лезвие. Точка вращения bone2 — в центре корпуса (как в Blockbench)
        ModelRenderer bone2 = new ModelRenderer(this);
        bone2.setRotationPoint(-6F, -17F, -2F);
        housing.addChild(bone2);

        ModelRenderer joint = new ModelRenderer(this);
        joint.setRotationPoint(0F, 0F, -2F);
        joint.rotateAngleX = -0.7854F;
        joint.setTextureOffset(ju, jv).addBox(-0.5F, -1.5F, -1.5F, 1, 1, 3);
        bone2.addChild(joint);

        ModelRenderer bone = new ModelRenderer(this);
        bone.setRotationPoint(0F, -2F, -2.575F);
        bone2.addChild(bone);

        ModelRenderer main = new ModelRenderer(this);
        main.setRotationPoint(0F, 3.9933F, -0.7303F);
        main.rotateAngleX = -0.0873F;
        main.setTextureOffset(mu, mv).addBox(-0.5F, -5F, 0F, 1, 6, 1);
        bone.addChild(main);

        ModelRenderer bone3 = new ModelRenderer(this);
        bone3.setRotationPoint(0F, 5.3933F, -0.3303F);
        bone.addChild(bone3);

        ModelRenderer tip = new ModelRenderer(this);
        tip.setRotationPoint(-0.5F, 0.5F, -0.05F);
        tip.rotateAngleX = -0.0873F;
        tip.setTextureOffset(tu, tv).addBox(0.5F, -1.0003F, -0.5349F, 0, 5, 1);
        bone3.addChild(tip);

        // Эти кости двигает анимация
        parts.add(new Part(n[0], housing));
        parts.add(new Part(n[1], bone2));
        parts.add(new Part(n[2], bone));
        parts.add(new Part(n[3], bone3));
        return housing;
    }

    /**
     * Ставит модель в позу из анимации. pose == null: исходное положение.
     * Blockbench и Minecraft считают оси по-разному (X и Y перевёрнуты), поэтому знаки меняются здесь.
     */
    public void applyPose(MantisAnimation.Pose pose) {
        for (Part p : parts) {
            float[] pos = pose == null ? null : pose.pos.get(p.name);
            float[] rot = pose == null ? null : pose.rot.get(p.name);
            p.renderer.rotationPointX = p.baseX - (pos == null ? 0F : pos[0]);
            p.renderer.rotationPointY = p.baseY - (pos == null ? 0F : pos[1]);
            p.renderer.rotationPointZ = p.baseZ + (pos == null ? 0F : pos[2]);
            p.renderer.rotateAngleX = p.baseRotX - (rot == null ? 0F : (float) Math.toRadians(rot[0]));
            p.renderer.rotateAngleY = p.baseRotY - (rot == null ? 0F : (float) Math.toRadians(rot[1]));
            p.renderer.rotateAngleZ = p.baseRotZ + (rot == null ? 0F : (float) Math.toRadians(rot[2]));
        }
    }

    public void renderRight(float scale) {
        rightRoot.render(scale);
    }

    public void renderLeft(float scale) {
        leftRoot.render(scale);
    }
}
