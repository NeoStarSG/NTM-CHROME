package com.ntmcp.mantis;

import cpw.mods.fml.common.eventhandler.Event;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.DamageSource;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.EntityInteractEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Бой клинков-богомола (сервер). Пока клинки выдвинуты:
 *  - удар по существу наносит урон клинков (физический, как удар игрока: броня его уменьшает),
 *    а предмет из руки в ударе не участвует;
 *  - использовать предметы из руки нельзя (еда, блоки, лук, кормление...). Взаимодействие пустой рукой
 *    (двери, сундуки, кнопки) работает как обычно.
 */
public class MantisCombatHandler {

    /** Урон одного удара клинком (в единицах здоровья: 2 единицы = 1 сердце). */
    public static final float BLADE_DAMAGE = 8F;

    /** Пауза между ударами в тиках (20 тиков = 1 секунда). Защита от спама ударов. */
    public static final int ATTACK_COOLDOWN_TICKS = 12;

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

        // causePlayerDamage = обычный физический урон игрока (учитывает броню)
        target.attackEntityFrom(DamageSource.causePlayerDamage(player), BLADE_DAMAGE);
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
