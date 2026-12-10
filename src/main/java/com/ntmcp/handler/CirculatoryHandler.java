package com.ntmcp.handler;

import com.ntmcp.circulatory.CirculatoryManager;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.ArrowLooseEvent;

/** События для имплантов кровеносной системы: смерть, урон, выстрел из лука и тик сервера. */
public class CirculatoryHandler {

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent e) {
        if (e.phase == TickEvent.Phase.END) {
            CirculatoryManager.tick();
        }
    }

    /** Смерть: Второе сердце может её отменить, а убийца с Адреналиновым ускорителем получает сытость. */
    @SubscribeEvent
    public void onDeath(LivingDeathEvent e) {
        EntityLivingBase dead = e.entityLiving;
        if (dead.worldObj.isRemote) return;
        if (dead instanceof EntityPlayerMP && CirculatoryManager.trySecondHeart((EntityPlayerMP) dead, e.source)) {
            e.setCanceled(true);
            return;
        }
        Entity killer = e.source.getEntity();
        if (killer instanceof EntityPlayerMP) {
            CirculatoryManager.onKill((EntityPlayerMP) killer);
        }
    }

    /** Урон: бой идёт, если игрок получил или нанёс урон (Биопластиковые сосуды лечат только вне боя). */
    @SubscribeEvent
    public void onHurt(LivingHurtEvent e) {
        if (e.entityLiving.worldObj.isRemote) return;
        if (e.entityLiving instanceof EntityPlayer) {
            CirculatoryManager.markCombat((EntityPlayer) e.entityLiving);
        }
        Entity attacker = e.source.getEntity();
        if (attacker instanceof EntityPlayer) {
            CirculatoryManager.markCombat((EntityPlayer) attacker);
        }
    }

    /** Выстрел из лука на полной натяжке: Цепь обратной связи. */
    @SubscribeEvent
    public void onArrow(ArrowLooseEvent e) {
        if (e.entityPlayer.worldObj.isRemote) return;
        CirculatoryManager.onBowShot(e.entityPlayer, e.charge);
    }
}
