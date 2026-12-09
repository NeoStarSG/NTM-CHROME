package com.ntmcp.mantis;

import cpw.mods.fml.common.eventhandler.Event;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.passive.EntityTameable;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.DamageSource;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.EntityInteractEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Бой клинков-богомола (сервер). Пока клинки выдвинуты:
 *  - удар по существу наносит урон клинков (физический, как удар игрока: броня его уменьшает)
 *    и задевает остальных рядом (сплеш), а предмет из руки в ударе не участвует;
 *  - с двумя клинками урон двух клинков суммируется в один удар (см. SUM_DAMAGE);
 *  - использовать предметы из руки нельзя (еда, блоки, лук, кормление...). Взаимодействие пустой рукой
 *    (двери, сундуки, кнопки) работает как обычно.
 */
public class MantisCombatHandler {

    /** Урон одного удара клинком (в единицах здоровья: 2 единицы = 1 сердце). */
    public static final float BLADE_DAMAGE = 8F;

    /** Радиус сплеш-урона вокруг цели (в блоках) и какая доля урона достаётся остальным (0.5 = половина). */
    public static final double SPLASH_RADIUS = 2.5;
    public static final float SPLASH_DAMAGE_FACTOR = 0.5F;

    /** Пауза между кликами в тиках (20 тиков = 1 секунда). Защита от спама ударов. */
    public static final int ATTACK_COOLDOWN_TICKS = 12;

    /**
     * Что даёт второй клинок (оба клинка в любом случае бьют сразу, меняется только урон):
     *   true  = СУММА УРОНА: один удар, урон = BLADE_DAMAGE * DUAL_DAMAGE_MULTIPLIER (по умолчанию 8 * 2 = 16);
     *   false = ДВА ОТДЕЛЬНЫХ УДАРА подряд, каждый по BLADE_DAMAGE (второй через DOUBLE_ATTACK_DELAY_TICKS тиков).
     */
    public static final boolean SUM_DAMAGE = true;

    /** Во сколько раз растёт урон с двумя клинками в режиме суммы (2 = ровно сумма двух клинков). */
    public static final float DUAL_DAMAGE_MULTIPLIER = 2F;

    /** Через сколько тиков идёт второй удар в режиме двух отдельных ударов (SUM_DAMAGE = false). */
    public static final int DOUBLE_ATTACK_DELAY_TICKS = 4;

    private static class PendingHit {
        final EntityPlayer player;
        final Entity target;
        final long dueTick;

        PendingHit(EntityPlayer player, Entity target, long dueTick) {
            this.player = player;
            this.target = target;
            this.dueTick = dueTick;
        }
    }

    private static final List<PendingHit> PENDING = new ArrayList<PendingHit>();
    private final Map<UUID, Long> lastAttack = new HashMap<UUID, Long>();

    /** Удар игрока по существу. */
    @SubscribeEvent
    public void onAttack(AttackEntityEvent e) {
        EntityPlayer player = e.entityPlayer;
        if (player.worldObj.isRemote || !MantisManager.isExtended(player)) return;

        e.setCanceled(true); // обычный удар рукой или предметом отменяем: бьют клинки

        Entity target = e.target;
        if (!target.canAttackWithItem() || target.hitByEntity(player)) return; // как в обычной игре

        long now = player.worldObj.getTotalWorldTime();
        Long last = lastAttack.get(player.getUniqueID());
        if (last != null && now - last < ATTACK_COOLDOWN_TICKS) return; // слишком быстро
        lastAttack.put(player.getUniqueID(), now);

        boolean twoBlades = MantisManager.extendedSides(player) == (MantisManager.RIGHT | MantisManager.LEFT);
        float damage = BLADE_DAMAGE;
        if (twoBlades && SUM_DAMAGE) {
            damage *= DUAL_DAMAGE_MULTIPLIER; // урон двух клинков складывается в один удар
        }

        strike(player, target, damage, false);

        if (twoBlades && !SUM_DAMAGE) {
            // Второй отдельный удар: чуть позже, обработает processPending()
            PENDING.add(new PendingHit(player, target, now + DOUBLE_ATTACK_DELAY_TICKS));
        }
    }

    /** Вызывается каждый тик сервера: отрабатывает отложенные вторые удары. */
    public static void processPending() {
        if (PENDING.isEmpty()) return;
        for (Iterator<PendingHit> it = PENDING.iterator(); it.hasNext(); ) {
            PendingHit h = it.next();
            if (h.player.worldObj.getTotalWorldTime() < h.dueTick) continue;
            it.remove();
            // Бьём, только если всё ещё актуально: клинки выдвинуты, игрок жив, цель жива и рядом
            if (h.player.isDead || h.player.getHealth() <= 0F || !MantisManager.isExtended(h.player)) continue;
            if (h.target.isDead || h.target.worldObj != h.player.worldObj) continue;
            if (h.player.getDistanceToEntity(h.target) > 7.0F) continue;
            strike(h.player, h.target, BLADE_DAMAGE, true);
        }
    }

    /**
     * Один удар: урон цели и сплеш по остальным рядом.
     * resetInvulnerability: у только что раненого существа в Minecraft есть короткая неуязвимость,
     * из-за неё второй удар сразу за первым не прошёл бы. Для второго удара двойной атаки она сбрасывается.
     */
    private static void strike(EntityPlayer player, Entity target, float damage, boolean resetInvulnerability) {
        hit(player, target, damage, resetInvulnerability);
        if (target instanceof EntityLivingBase) {
            splash(player, (EntityLivingBase) target, damage * SPLASH_DAMAGE_FACTOR, resetInvulnerability);
        }
    }

    private static void hit(EntityPlayer player, Entity victim, float damage, boolean resetInvulnerability) {
        if (resetInvulnerability && victim instanceof EntityLivingBase) {
            ((EntityLivingBase) victim).hurtResistantTime = 0;
        }
        // causePlayerDamage = обычный физический урон игрока (учитывает броню)
        victim.attackEntityFrom(DamageSource.causePlayerDamage(player), damage);
    }

    /** Сплеш: клинок задевает и остальных существ рядом с целью (себя, цель и своих прирученных питомцев не трогает). */
    @SuppressWarnings("rawtypes")
    private static void splash(EntityPlayer player, EntityLivingBase target, float damage, boolean resetInvulnerability) {
        AxisAlignedBB area = target.boundingBox.expand(SPLASH_RADIUS, 1.0, SPLASH_RADIUS);
        for (Object o : player.worldObj.getEntitiesWithinAABB(EntityLivingBase.class, area)) {
            EntityLivingBase other = (EntityLivingBase) o;
            if (other == player || other == target || other.isDead || other.getHealth() <= 0F) continue;
            if (other.getDistanceToEntity(target) > SPLASH_RADIUS) continue;
            if (other instanceof EntityTameable && ((EntityTameable) other).getOwner() == player) continue;
            hit(player, other, damage, resetInvulnerability);
        }
    }

    /** ЛКМ/ПКМ с предметом в руке: использование предмета запрещено (блоки и двери при этом работают). */
    @SubscribeEvent
    public void onInteract(PlayerInteractEvent e) {
        EntityPlayer player = e.entityPlayer;
        if (player.worldObj.isRemote || !MantisManager.isExtended(player)) return;
        if (player.getHeldItem() != null) {
            e.useItem = Event.Result.DENY;
        }
    }

    /** ПКМ по существу с предметом (кормление, стрижка и т.п.). */
    @SubscribeEvent
    public void onEntityInteract(EntityInteractEvent e) {
        EntityPlayer player = e.entityPlayer;
        if (player.worldObj.isRemote || !MantisManager.isExtended(player)) return;
        if (player.getHeldItem() != null) {
            e.setCanceled(true);
        }
    }
}
