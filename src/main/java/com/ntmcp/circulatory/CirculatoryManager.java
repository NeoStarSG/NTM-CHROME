package com.ntmcp.circulatory;

import com.ntmcp.core.CyberPlayerProperties;
import com.ntmcp.implant.ImplantType;
import com.ntmcp.implant.ItemImplant;
import com.ntmcp.implant.ModImplants;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.DamageSource;
import net.minecraft.util.FoodStats;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Импланты кровеносной системы (сервер). Список и эффекты взяты из Cyberpunk 2077, числа подобраны под
 * Майнкрафт (20 здоровья = 10 сердец). Все настройки лежат ниже, их можно менять.
 *
 * ВАЖНО: если поменяешь числа, поправь и описания в lang-файлах (item.<имя>.desc), там они написаны текстом.
 */
public class CirculatoryManager {

    // ---------------- Настройки ----------------

    /** Порог "здоровье упало": доля от максимума (0.15 = 15%). Для Биомонитора и Микрогенератора. */
    public static final float LOW_HEALTH_FRACTION = 0.15F;

    /** Биомонитор: сколько здоровья возвращает (доля от максимума) и перезарядка в секундах. */
    public static final float BIOMONITOR_HEAL = 0.5F;
    public static final int BIOMONITOR_COOLDOWN_S = 180;

    /** Кровяной насос (по клавише): доля здоровья и перезарядка. */
    public static final float BLOOD_PUMP_HEAL = 0.7F;
    public static final int BLOOD_PUMP_COOLDOWN_S = 90;

    /** Второе сердце: вместо смерти здоровье восстанавливается полностью. Перезарядка. */
    public static final int SECOND_HEART_COOLDOWN_S = 120;

    /** Биопластиковые сосуды: сколько здоровья в секунду вне боя и через сколько секунд без урона бой считается оконченным. */
    public static final float BIOPLASTIC_REGEN_PER_SECOND = 1.0F;
    public static final int COMBAT_TIMEOUT_S = 10;

    /** Адреналиновый ускоритель: сколько еды и насыщения даёт убийство. */
    public static final int ADRENALINE_FOOD = 4;
    public static final float ADRENALINE_SATURATION = 2.0F;

    /** Биопроводник: на сколько короче все перезарядки (0.2 = на 20%). Действует и на Сандевистан. */
    public static final float BIOCONDUCTOR_REDUCTION = 0.2F;

    /** Микрогенератор: радиус, доля максимального здоровья цели, потолок урона и перезарядка. */
    public static final double MICROGENERATOR_RADIUS = 4.0;
    public static final float MICROGENERATOR_DAMAGE_FRACTION = 0.4F;
    public static final float MICROGENERATOR_MAX_DAMAGE = 60F;
    public static final int MICROGENERATOR_COOLDOWN_S = 60;

    /** Синтетические лёгкие: на сколько меньше тратится сытости на бег и прыжки. */
    public static final float SYN_LUNGS_REDUCTION = 0.2F;

    /** Цепь обратной связи: доля здоровья после выстрела из лука на полной натяжке. */
    public static final float FEEDBACK_CIRCUIT_HEAL = 0.06F;

    // ---------------- Состояние ----------------

    private static long tickCounter;
    private static final Map<UUID, Map<String, Long>> READY_AT = new HashMap<UUID, Map<String, Long>>();
    private static final Map<UUID, Long> LAST_COMBAT = new HashMap<UUID, Long>();
    private static final Map<UUID, Float> LAST_EXHAUSTION = new HashMap<UUID, Float>();

    // ---------------- Вспомогательное ----------------

    public static boolean has(EntityPlayer p, Item item) {
        CyberPlayerProperties props = CyberPlayerProperties.get(p);
        return props != null && item != null && props.hasImplantItem(item);
    }

    /** Во сколько раз умножаются перезарядки у этого игрока (с Биопроводником короче). */
    public static float cooldownFactor(EntityPlayer p) {
        return has(p, ModImplants.bioconductor) ? 1F - BIOCONDUCTOR_REDUCTION : 1F;
    }

    private static boolean ready(EntityPlayer p, String key) {
        Map<String, Long> m = READY_AT.get(p.getUniqueID());
        if (m == null) return true;
        Long at = m.get(key);
        return at == null || tickCounter >= at;
    }

    private static int secondsLeft(EntityPlayer p, String key) {
        Map<String, Long> m = READY_AT.get(p.getUniqueID());
        Long at = m == null ? null : m.get(key);
        return at == null ? 0 : (int) Math.max(0, (at - tickCounter + 19) / 20);
    }

    private static void startCooldown(EntityPlayer p, String key, int seconds) {
        Map<String, Long> m = READY_AT.get(p.getUniqueID());
        if (m == null) {
            m = new HashMap<String, Long>();
            READY_AT.put(p.getUniqueID(), m);
        }
        m.put(key, tickCounter + Math.round(seconds * 20F * cooldownFactor(p)));
    }

    private static void say(EntityPlayerMP p, Item item, String key, Object... args) {
        Object[] all = new Object[args.length + 1];
        all[0] = new ChatComponentTranslation(item.getUnlocalizedName() + ".name");
        System.arraycopy(args, 0, all, 1, args.length);
        p.addChatMessage(new ChatComponentTranslation(key, all));
    }

    // ---------------- Каждый тик сервера ----------------

    @SuppressWarnings("rawtypes")
    public static void tick() {
        tickCounter++;
        MinecraftServer server = MinecraftServer.getServer();
        if (server == null) return;
        for (Object o : server.getConfigurationManager().playerEntityList) {
            EntityPlayerMP p = (EntityPlayerMP) o;
            CyberPlayerProperties props = CyberPlayerProperties.get(p);
            if (props == null || p.getHealth() <= 0F) continue;

            float hp = p.getHealth();
            float max = p.getMaxHealth();

            // Здоровье упало до порога: Биомонитор лечит, Микрогенератор бьёт током
            if (hp <= max * LOW_HEALTH_FRACTION) {
                if (props.hasImplantItem(ModImplants.biomonitor) && ready(p, "biomonitor")) {
                    p.heal(max * BIOMONITOR_HEAL);
                    startCooldown(p, "biomonitor", BIOMONITOR_COOLDOWN_S);
                    say(p, ModImplants.biomonitor, "ntmcp.circ.triggered");
                }
                if (props.hasImplantItem(ModImplants.microgenerator) && ready(p, "microgenerator")) {
                    shock(p);
                    startCooldown(p, "microgenerator", MICROGENERATOR_COOLDOWN_S);
                    say(p, ModImplants.microgenerator, "ntmcp.circ.triggered");
                }
            }

            // Биопластиковые сосуды: раз в секунду лечат, если игрок вне боя
            if (tickCounter % 20 == 0 && props.hasImplantItem(ModImplants.bioplasticVessels)
                    && hp < max && !inCombat(p)) {
                p.heal(BIOPLASTIC_REGEN_PER_SECOND);
            }

            // Синтетические лёгкие: часть потраченной на бег/прыжки сытости возвращается
            if (props.hasImplantItem(ModImplants.synLungs)) {
                spareExhaustion(p);
            } else {
                LAST_EXHAUSTION.remove(p.getUniqueID());
            }
        }
    }

    private static boolean inCombat(EntityPlayer p) {
        Long last = LAST_COMBAT.get(p.getUniqueID());
        return last != null && tickCounter - last < COMBAT_TIMEOUT_S * 20L;
    }

    /** Игрок получил или нанёс урон: бой идёт (для Биопластиковых сосудов). */
    public static void markCombat(EntityPlayer p) {
        LAST_COMBAT.put(p.getUniqueID(), tickCounter);
    }

    /** "Усталость" в Майнкрафте: бег и прыжки копят её, и за каждые 4 единицы убывает еда. Уменьшаем прирост усталости. */
    private static void spareExhaustion(EntityPlayerMP p) {
        FoodStats food = p.getFoodStats();
        NBTTagCompound tag = new NBTTagCompound();
        food.writeNBT(tag);
        float now = tag.getFloat("foodExhaustionLevel");
        Float last = LAST_EXHAUSTION.get(p.getUniqueID());
        if (last != null && now > last) {
            now -= (now - last) * SYN_LUNGS_REDUCTION;
            tag.setFloat("foodExhaustionLevel", now);
            food.readNBT(tag);
        }
        LAST_EXHAUSTION.put(p.getUniqueID(), now);
    }

    // ---------------- Способности ----------------

    /** Клавиша активных имплантов кровеносной системы (по умолчанию G). */
    public static void activate(EntityPlayerMP p) {
        CyberPlayerProperties props = CyberPlayerProperties.get(p);
        if (props == null) return;
        ImplantType t = ImplantType.CIRCULATORY;
        Set<Item> done = new HashSet<Item>(); // два одинаковых импланта срабатывают один раз
        for (int i = 0; i < t.getSlotCount(); i++) {
            ItemStack s = props.getImplant(t.getFirstSlot() + i);
            if (s != null && s.getItem() instanceof ItemImplant && done.add(s.getItem())) {
                ((ItemImplant) s.getItem()).onCirculatoryKey(p, s);
            }
        }
    }

    /** Кровяной насос. */
    public static void bloodPump(EntityPlayerMP p) {
        if (!ready(p, "blood_pump")) {
            say(p, ModImplants.bloodPump, "ntmcp.circ.cooldown", Integer.valueOf(secondsLeft(p, "blood_pump")));
            return;
        }
        if (p.getHealth() >= p.getMaxHealth()) return; // здоровье и так полное: перезарядку не тратим
        p.heal(p.getMaxHealth() * BLOOD_PUMP_HEAL);
        startCooldown(p, "blood_pump", BLOOD_PUMP_COOLDOWN_S);
    }

    /** Второе сердце: вызывается, когда игрок должен умереть. true = смерть отменяется. */
    public static boolean trySecondHeart(EntityPlayerMP p, DamageSource source) {
        if (source.canHarmInCreative()) return false; // пустота и /kill не отменяем
        if (!has(p, ModImplants.secondHeart) || !ready(p, "second_heart")) return false;
        p.setHealth(p.getMaxHealth());
        p.hurtResistantTime = 40; // пара секунд защиты от следующего удара
        p.extinguish();
        startCooldown(p, "second_heart", SECOND_HEART_COOLDOWN_S);
        say(p, ModImplants.secondHeart, "ntmcp.circ.triggered");
        return true;
    }

    /** Игрок убил существо: Адреналиновый ускоритель возвращает сытость. */
    public static void onKill(EntityPlayerMP killer) {
        if (has(killer, ModImplants.adrenalineBooster)) {
            killer.getFoodStats().addStats(ADRENALINE_FOOD, ADRENALINE_SATURATION);
        }
    }

    /** Игрок выстрелил из лука. charge = сколько тиков тянул тетиву (полная натяжка = 20). */
    public static void onBowShot(EntityPlayer p, int charge) {
        if (charge >= 20 && has(p, ModImplants.feedbackCircuit) && p.getHealth() < p.getMaxHealth()) {
            p.heal(p.getMaxHealth() * FEEDBACK_CIRCUIT_HEAL);
        }
    }

    /** Микрогенератор: электрошок по враждебным существам рядом. */
    @SuppressWarnings("rawtypes")
    private static void shock(EntityPlayerMP p) {
        AxisAlignedBB area = p.boundingBox.expand(MICROGENERATOR_RADIUS, MICROGENERATOR_RADIUS / 2.0, MICROGENERATOR_RADIUS);
        for (Object o : p.worldObj.getEntitiesWithinAABB(EntityLivingBase.class, area)) {
            EntityLivingBase target = (EntityLivingBase) o;
            if (target == p || target.isDead || target.getHealth() <= 0F || !(target instanceof IMob)) continue;
            if (target.getDistanceToEntity(p) > MICROGENERATOR_RADIUS) continue;
            float damage = Math.min(target.getMaxHealth() * MICROGENERATOR_DAMAGE_FRACTION, MICROGENERATOR_MAX_DAMAGE);
            target.attackEntityFrom(new ElectroShockDamage(p), damage);
        }
        p.worldObj.playSoundAtEntity(p, "ambient.weather.thunder", 0.4F, 2.0F);
    }
}
