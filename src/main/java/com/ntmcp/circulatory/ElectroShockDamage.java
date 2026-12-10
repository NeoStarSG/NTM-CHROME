package com.ntmcp.circulatory;

import net.minecraft.entity.Entity;
import net.minecraft.util.EntityDamageSource;

/** Урон электрошока Микрогенератора: засчитывается игроку (убийство его), но не уменьшается бронёй. */
public class ElectroShockDamage extends EntityDamageSource {

    public ElectroShockDamage(Entity attacker) {
        super("player", attacker);
        setDamageBypassesArmor(); // электричество проходит сквозь броню
    }
}
