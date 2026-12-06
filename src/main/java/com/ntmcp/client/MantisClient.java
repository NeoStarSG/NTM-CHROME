package com.ntmcp.client;

import com.ntmcp.CyberpunkNTM;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.EntityRenderer;
import net.minecraft.client.renderer.ItemRenderer;
import net.minecraft.entity.player.EntityPlayer;

import java.lang.reflect.Field;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Состояние клинков-богомола на стороне клиента: у каких игроков они выдвинуты (приходит от сервера),
 * плавная анимация доставания/убирания и анимация удара (только для самого игрока, от первого лица).
 * Также при первом тике подменяет "рисовальщика руки" от первого лица на нашего.
 */
@SideOnly(Side.CLIENT)
public class MantisClient {

    /** Чередовать удары правым и левым клинком. Поставь false, чтобы бить обоими сразу. */
    public static final boolean ALTERNATE_ATTACK = true;

    private static class State {
        volatile boolean extended;
        volatile int sides;   // на каких руках клинки: бит 1 = правая, бит 2 = левая
        float phase;      // 0 = убраны, 1 = выдвинуты
        float prevPhase;
    }

    private static final Map<Integer, State> STATES = new ConcurrentHashMap<Integer, State>();

    // Удар (только свой)
    private static boolean attackActive;
    private static float attackTicks;
    private static float prevAttackTicks;
    private static boolean attackRight; // какой клинок бьёт сейчас
    private static boolean attackBoth;  // бьют оба сразу

    private static boolean installTried;

    // ---------- Состояние от сервера ----------

    /** Сервер сообщил: у игрока с таким id клинки выдвинуты / убраны. */
    public static void setState(int entityId, boolean extended, int sides) {
        State s = STATES.get(entityId);
        if (s == null) {
            s = new State();
            STATES.put(entityId, s);
        }
        s.sides = sides;
        s.extended = extended;
    }

    /** На каких руках у игрока клинки: бит 1 = правая, бит 2 = левая. */
    public static int sides(EntityPlayer p) {
        State s = state(p);
        return s == null ? 0 : s.sides;
    }

    public static void reset() {
        STATES.clear();
        attackActive = false;
    }

    private static State state(EntityPlayer p) {
        return p == null ? null : STATES.get(p.getEntityId());
    }

    public static float phase(EntityPlayer p, float partialTicks) {
        State s = state(p);
        if (s == null) return 0F;
        return s.prevPhase + (s.phase - s.prevPhase) * partialTicks;
    }

    /** Нужно ли рисовать клинки на этом игроке (выдвинуты или ещё анимируются). */
    public static boolean isShown(EntityPlayer p) {
        State s = state(p);
        return s != null && (s.extended || s.phase > 0.001F || s.prevPhase > 0.001F);
    }

    // ---------- Удар ----------

    /** Нажата левая кнопка мыши. */
    public static void onLeftClick(Minecraft mc) {
        State s = state(mc.thePlayer);
        if (s == null || !s.extended || s.phase < 0.999F || attackActive) return;
        int sides = s.sides;
        if (sides == 0) return;
        attackBoth = false;
        if (sides == 1) {
            attackRight = true;           // клинок только на правой руке
        } else if (sides == 2) {
            attackRight = false;          // только на левой
        } else if (ALTERNATE_ATTACK) {
            attackRight = !attackRight;   // два клинка: бьём по очереди
        } else {
            attackBoth = true;            // два клинка: бьём сразу обоими
        }
        attackActive = true;
        attackTicks = 0F;
        prevAttackTicks = 0F;
    }

    /** Какая рука делает ванильный взмах (двигается сама рука): бьющая, а без удара правая (или левая, если правой нет). */
    public static boolean swingRight(EntityPlayer p) {
        if (attackActive && !attackBoth) return attackRight;
        return (sides(p) & 1) != 0 || sides(p) == 0;
    }

    public static boolean isAttacking() {
        return attackActive;
    }


    // ---------- Поза ----------

    /** Поза клинков для данного игрока. null, если клинки не нужно рисовать. */
    public static MantisAnimation.Pose poseFor(EntityPlayer p, float partialTicks, boolean withAttack) {
        State s = state(p);
        if (s == null) return null;
        float phase = s.prevPhase + (s.phase - s.prevPhase) * partialTicks;
        if (phase <= 0.001F) return null;
        MantisAnimation.Pose pose = MantisAnimation.base(phase, s.extended);
        if (withAttack && attackActive) {
            float t = (prevAttackTicks + (attackTicks - prevAttackTicks) * partialTicks) / 20F;
            if (attackBoth) {
                MantisAnimation.overlayAttack(pose, t, true);
                MantisAnimation.overlayAttack(pose, t, false);
            } else {
                MantisAnimation.overlayAttack(pose, t, attackRight);
            }
        }
        return pose;
    }

    // ---------- Тик ----------

    public static void tick(Minecraft mc) {
        install(mc);

        for (Iterator<Map.Entry<Integer, State>> it = STATES.entrySet().iterator(); it.hasNext(); ) {
            State s = it.next().getValue();
            s.prevPhase = s.phase;
            float dur = s.extended ? MantisAnimation.extractDuration() : MantisAnimation.retractDuration();
            float step = 1F / (Math.max(0.1F, dur) * 20F);
            s.phase = Math.max(0F, Math.min(1F, s.phase + (s.extended ? step : -step)));
            if (!s.extended && s.phase <= 0F && s.prevPhase <= 0F) it.remove(); // совсем убраны: забываем
        }

        if (attackActive) {
            prevAttackTicks = attackTicks;
            attackTicks += 1F;
            if (attackTicks >= MantisAnimation.attackDuration() * 20F) attackActive = false;
        }
    }

    /**
     * Подменяем рисовальщика руки от первого лица. Поле в игре называется по-разному в разных сборках,
     * поэтому ищем его по типу (ItemRenderer), а не по имени.
     */
    private static void install(Minecraft mc) {
        if (installTried || mc.entityRenderer == null) return;
        installTried = true;
        try {
            for (Field f : EntityRenderer.class.getDeclaredFields()) {
                if (f.getType() == ItemRenderer.class) {
                    f.setAccessible(true);
                    f.set(mc.entityRenderer, new MantisItemRenderer(mc));
                    return;
                }
            }
            System.err.println("[" + CyberpunkNTM.MODID + "] Не нашёл ItemRenderer в EntityRenderer: клинки от первого лица отключены");
        } catch (Throwable t) {
            System.err.println("[" + CyberpunkNTM.MODID + "] Не удалось подменить рисование руки: клинки от первого лица отключены");
            t.printStackTrace();
        }
    }
}
