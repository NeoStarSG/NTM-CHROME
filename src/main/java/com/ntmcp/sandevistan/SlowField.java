package com.ntmcp.sandevistan;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.IProjectile;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.projectile.EntityFireball;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Область замедления Сандевистана. Один объект = один мир (сервер: по объекту на измерение, клиент: один).
 *
 * Как это работает (простыми словами):
 *  - Существа и пули "живут" только раз в DIVISOR тиков. В остальные тики их обновление пропускается целиком
 *    (физика, ИИ, таймеры, всё). Поэтому гравитация, сопротивление и дальность полёта остаются точно такими же,
 *    как без замедления, просто растянутыми по времени.
 *  - Чтобы движение не дёргалось, между "живыми" тиками позиция плавно "доезжает" до новой точки.
 *  - Турели NTM: на пропущенных тиках временно убираются из списка обновляемых блоков.
 *  - Всё остальное (машины NTM, реакторы, обычные блоки) вообще не трогаем.
 */
public class SlowField {

    /** Во сколько раз замедляем: 5 = всё в зоне идёт на 20% скорости. */
    public static final int DIVISOR = 5;

    /** Радиус области: 6 чанков = 96 блоков. */
    public static final double RADIUS = 96.0;
    private static final double RADIUS_SQ = RADIUS * RADIUS;

    /**
     * Не замедлять пули, которые выпустил сам владелец Сандевистана (иначе его собственные выстрелы
     * ползли бы так же медленно, как у всех). Поставь false, если нужно замедлять и их.
     */
    public static final boolean EXEMPT_OWN_PROJECTILES = true;

    /**
     * Какие классы NTM считаются пулями и турелями (по началу имени класса).
     * Если в твоей версии NTM пакеты называются иначе — поправь здесь.
     */
    private static final String[] PROJECTILE_PREFIXES = {"com.hbm.entity.projectile."};
    private static final String[] TURRET_PREFIXES = {"com.hbm.tileentity.turret."};

    private final Set<Entity> slowed = Collections.newSetFromMap(new IdentityHashMap<Entity, Boolean>());
    /** Для каждого замедленного: {x0,y0,z0 (начало цикла), x1,y1,z1 (конец цикла), x,y,z (начало этого тика)} */
    private final Map<Entity, double[]> cycles = new IdentityHashMap<Entity, double[]>();
    /** Пуля -> true, если её выпустил владелец (решаем один раз, когда впервые увидели). */
    private final Map<Entity, Boolean> shotOwners = new IdentityHashMap<Entity, Boolean>();
    private final List<TileEntity> pausedTiles = new ArrayList<TileEntity>();
    private final List<Entity> pausedEntities = new ArrayList<Entity>();

    private World world;
    private long tickIndex;
    private boolean begun;

    /** Тик, в который существа "живут" по-настоящему. */
    public boolean isLogicTick() {
        return tickIndex % DIVISOR == 0;
    }

    /** Номер тика внутри цикла: 0 .. DIVISOR-1. */
    public int phase() {
        return (int) (tickIndex % DIVISOR);
    }

    /** Нужно ли пропустить обновление этого существа в текущий тик. */
    public boolean shouldSkipLiving(Entity e) {
        return begun && !isLogicTick() && slowed.contains(e);
    }

    // ---------- Начало тика мира ----------

    @SuppressWarnings({"rawtypes", "unchecked"})
    public void begin(World world, List<Entity> users, long time) {
        restorePaused(); // на случай, если прошлый тик не дошёл до end()
        this.world = world;
        this.tickIndex = time;
        this.begun = true;
        slowed.clear();
        if (users.isEmpty()) {
            cycles.clear();
            shotOwners.clear();
            return;
        }
        boolean logic = isLogicTick();

        for (Iterator<Entity> it = shotOwners.keySet().iterator(); it.hasNext(); ) {
            Entity e = it.next();
            if (e.isDead || e.worldObj != world) it.remove();
        }

        for (Object o : world.loadedEntityList) {
            Entity e = (Entity) o;
            if (e.isDead || users.contains(e)) continue;
            boolean projectile = isProjectile(e);
            if (!projectile && !isSlowableLiving(e)) continue;
            if (!inZone(e.posX, e.posY, e.posZ, users)) continue;
            if (projectile && EXEMPT_OWN_PROJECTILES && isOwnShot(e, users)) continue;

            slowed.add(e);
            double[] c = cycles.get(e);
            if (logic) {
                c = new double[]{e.posX, e.posY, e.posZ, e.posX, e.posY, e.posZ, 0, 0, 0};
                cycles.put(e, c);
            }
            if (c != null) {
                c[6] = e.posX;
                c[7] = e.posY;
                c[8] = e.posZ;
            }
            // Пули пропускают тик, просто убираясь на время из списка обновляемых сущностей
            if (projectile && !logic) {
                pausedEntities.add(e);
            }
        }
        cycles.keySet().retainAll(slowed);

        if (!pausedEntities.isEmpty()) {
            world.loadedEntityList.removeAll(new HashSet<Entity>(pausedEntities));
        }

        // Турели: на пропущенных тиках убираем из списка обновляемых
        if (!logic) {
            List tiles = world.loadedTileEntityList;
            for (Iterator it = tiles.iterator(); it.hasNext(); ) {
                TileEntity te = (TileEntity) it.next();
                if (startsWithAny(te.getClass().getName(), TURRET_PREFIXES)
                        && inZone(te.xCoord + 0.5, te.yCoord + 0.5, te.zCoord + 0.5, users)) {
                    pausedTiles.add(te);
                    it.remove();
                }
            }
        }
    }

    /** Вылетела ли эта пуля прямо из рук владельца (проверяем один раз, пока она совсем "свежая"). */
    private boolean isOwnShot(Entity e, List<Entity> users) {
        Boolean known = shotOwners.get(e);
        if (known != null) return known;
        boolean own = false;
        if (e.ticksExisted <= 3) {
            double sx = e.posX - e.motionX * e.ticksExisted; // примерная точка вылета
            double sy = e.posY - e.motionY * e.ticksExisted;
            double sz = e.posZ - e.motionZ * e.ticksExisted;
            for (Entity u : users) {
                double dx = sx - u.posX;
                double dy = sy - (u.boundingBox.minY + u.boundingBox.maxY) / 2.0;
                double dz = sz - u.posZ;
                if (dx * dx + dy * dy + dz * dz <= 16.0) {
                    own = true;
                    break;
                }
            }
        }
        shotOwners.put(e, own);
        return own;
    }

    // ---------- Конец тика мира ----------

    public void end() {
        if (!begun) return;
        begun = false;
        restorePaused();

        int k = phase();
        for (Map.Entry<Entity, double[]> en : cycles.entrySet()) {
            Entity e = en.getKey();
            if (e.isDead) continue;
            double[] c = en.getValue();
            if (k == 0) { // только что "прожили" шаг: запоминаем, куда нужно доехать к концу цикла
                c[3] = e.posX;
                c[4] = e.posY;
                c[5] = e.posZ;
            }
            double t = (k + 1.0) / DIVISOR;
            e.setPosition(c[0] + (c[3] - c[0]) * t, c[1] + (c[4] - c[1]) * t, c[2] + (c[5] - c[2]) * t);
            // На пропущенных тиках игра сама не обновляет "прошлую позицию". Делаем это за неё, чтобы не дёргалась картинка.
            e.lastTickPosX = c[6];
            e.lastTickPosY = c[7];
            e.lastTickPosZ = c[8];
        }
    }

    /** Возвращает пули и турели в списки обновляемых (если они не пропали за это время). */
    @SuppressWarnings("unchecked")
    private void restorePaused() {
        if (world == null) return;
        if (!pausedEntities.isEmpty()) {
            for (Entity e : pausedEntities) {
                // Возвращаем, только если чанк пули всё ещё загружен (иначе она уже выгружена вместе с чанком)
                int cx = MathHelper.floor_double(e.posX) >> 4;
                int cz = MathHelper.floor_double(e.posZ) >> 4;
                if (world.getChunkProvider().chunkExists(cx, cz) && world.getChunkFromChunkCoords(cx, cz).isChunkLoaded) {
                    world.loadedEntityList.add(e);
                }
            }
            pausedEntities.clear();
        }
        if (!pausedTiles.isEmpty()) {
            for (TileEntity te : pausedTiles) {
                if (!te.isInvalid() && world.getChunkProvider().chunkExists(te.xCoord >> 4, te.zCoord >> 4)) {
                    world.loadedTileEntityList.add(te);
                }
            }
            pausedTiles.clear();
        }
    }

    // ---------- Что замедляем ----------

    public static boolean isProjectile(Entity e) {
        return e instanceof IProjectile
                || e instanceof EntityFireball
                || startsWithAny(e.getClass().getName(), PROJECTILE_PREFIXES);
    }

    /** Существа и мобы. Игроки здесь не участвуют: их замедляет их собственный клиент. */
    public static boolean isSlowableLiving(Entity e) {
        return e instanceof EntityLivingBase
                && !(e instanceof EntityPlayer)
                && e.ridingEntity == null
                && e.riddenByEntity == null;
    }

    public static boolean inZone(Entity e, List<Entity> users) {
        return inZone(e.posX, e.posY, e.posZ, users);
    }

    public static boolean inZone(double x, double y, double z, List<Entity> users) {
        for (Entity u : users) {
            double dx = x - u.posX;
            double dy = y - u.posY;
            double dz = z - u.posZ;
            if (dx * dx + dy * dy + dz * dz <= RADIUS_SQ) return true;
        }
        return false;
    }

    private static boolean startsWithAny(String name, String[] prefixes) {
        for (String p : prefixes) {
            if (name.startsWith(p)) return true;
        }
        return false;
    }
}
