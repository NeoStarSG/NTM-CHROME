package com.ntmcp.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Проигрыватель анимаций из Blockbench.
 *
 * Читает файл assets/ntmcp/animations/mantis_blade.bbmodel (твой проект из Blockbench, просто положенный в мод)
 * и берёт из него анимации "extract" (доставание), "retract" (убирание) и "atack"/"attack" (удар).
 * Чтобы обновить анимации: сохрани проект в Blockbench поверх этого файла и пересобери мод.
 */
@SideOnly(Side.CLIENT)
public class MantisAnimation {

    private static final String RESOURCE = "/assets/ntmcp/animations/mantis_blade.bbmodel";

    /** Кости правого и левого клинка (названия из Blockbench). Левые — зеркальные копии правых. */
    public static final String[] RIGHT_BONES = {"mantis blade_r", "bone2", "bone", "bone3"};
    public static final String[] LEFT_BONES = {"mantis_blade_l", "bone4", "bone5", "bone6"};

    /** Ключевые кадры одного канала (позиция или поворот) одной кости. */
    public static class Track {
        final float[] time;
        final float[][] value;

        Track(List<float[]> keys) { // каждый ключ: {время, x, y, z}
            Collections.sort(keys, new java.util.Comparator<float[]>() {
                public int compare(float[] a, float[] b) { return Float.compare(a[0], b[0]); }
            });
            time = new float[keys.size()];
            value = new float[keys.size()][];
            for (int i = 0; i < keys.size(); i++) {
                time[i] = keys.get(i)[0];
                value[i] = new float[]{keys.get(i)[1], keys.get(i)[2], keys.get(i)[3]};
            }
        }

        float[] sample(float t) {
            int n = time.length;
            if (t <= time[0]) return value[0].clone();
            if (t >= time[n - 1]) return value[n - 1].clone();
            for (int i = 0; i < n - 1; i++) {
                if (t >= time[i] && t <= time[i + 1]) {
                    float span = time[i + 1] - time[i];
                    float f = span <= 0F ? 0F : (t - time[i]) / span; // линейная интерполяция
                    float[] a = value[i];
                    float[] b = value[i + 1];
                    return new float[]{a[0] + (b[0] - a[0]) * f, a[1] + (b[1] - a[1]) * f, a[2] + (b[2] - a[2]) * f};
                }
            }
            return value[n - 1].clone();
        }
    }

    static class Bone {
        Track position;
        Track rotation;

        boolean isEmpty() { return position == null && rotation == null; }
    }

    static class Clip {
        final Map<String, Bone> bones = new HashMap<String, Bone>();
        float duration; // длительность = время последнего ключевого кадра
    }

    /** Итоговая "поза": на сколько сдвинуть/повернуть каждую кость (в системе координат Blockbench). */
    public static class Pose {
        public final Map<String, float[]> pos = new HashMap<String, float[]>();
        public final Map<String, float[]> rot = new HashMap<String, float[]>();
    }

    private static final Map<String, Clip> CLIPS = new HashMap<String, Clip>();
    private static boolean loaded;

    // ---------- Загрузка ----------

    private static synchronized void load() {
        if (loaded) return;
        loaded = true;
        try {
            InputStream in = MantisAnimation.class.getResourceAsStream(RESOURCE);
            if (in == null) {
                System.err.println("[ntmcp] Не найден файл анимаций " + RESOURCE);
                return;
            }
            JsonObject root = new JsonParser().parse(new InputStreamReader(in, "UTF-8")).getAsJsonObject();
            in.close();
            JsonArray anims = root.getAsJsonArray("animations");
            for (JsonElement ae : anims) {
                JsonObject a = ae.getAsJsonObject();
                Clip clip = new Clip();
                JsonObject animators = a.getAsJsonObject("animators");
                if (animators != null) {
                    for (Map.Entry<String, JsonElement> en : animators.entrySet()) {
                        parseAnimator(clip, en.getValue().getAsJsonObject());
                    }
                }
                mirrorMissing(clip);
                CLIPS.put(a.get("name").getAsString(), clip);
            }
        } catch (Throwable t) {
            System.err.println("[ntmcp] Не удалось прочитать анимации клинков:");
            t.printStackTrace();
        }
    }

    private static void parseAnimator(Clip clip, JsonObject animator) {
        if (!animator.has("name") || !animator.has("keyframes")) return;
        String name = animator.get("name").getAsString();
        List<float[]> pos = new ArrayList<float[]>();
        List<float[]> rot = new ArrayList<float[]>();
        for (JsonElement ke : animator.getAsJsonArray("keyframes")) {
            JsonObject kf = ke.getAsJsonObject();
            String channel = kf.get("channel").getAsString();
            JsonArray points = kf.getAsJsonArray("data_points");
            if (points.size() == 0) continue;
            JsonObject p = points.get(0).getAsJsonObject();
            float[] key = {num(kf.get("time")), num(p.get("x")), num(p.get("y")), num(p.get("z"))};
            if (key[0] > clip.duration) clip.duration = key[0];
            if ("position".equals(channel)) pos.add(key);
            else if ("rotation".equals(channel)) rot.add(key);
        }
        Bone bone = clip.bones.get(name);
        if (bone == null) {
            bone = new Bone();
            clip.bones.put(name, bone);
        }
        if (!pos.isEmpty()) bone.position = new Track(pos);
        if (!rot.isEmpty()) bone.rotation = new Track(rot);
    }

    /** Если у левого клинка нет анимации, а у правого есть, копируем (клинки зеркальные). */
    private static void mirrorMissing(Clip clip) {
        for (int i = 0; i < RIGHT_BONES.length; i++) {
            Bone r = clip.bones.get(RIGHT_BONES[i]);
            Bone l = clip.bones.get(LEFT_BONES[i]);
            if (r != null && !r.isEmpty() && (l == null || l.isEmpty())) {
                clip.bones.put(LEFT_BONES[i], r);
            }
        }
    }

    /** Число из файла Blockbench (бывает числом, бывает строкой). */
    private static float num(JsonElement e) {
        if (e == null || e.isJsonNull()) return 0F;
        try {
            return e.getAsFloat();
        } catch (Exception ex) {
            return 0F;
        }
    }

    private static Clip clip(String... names) {
        load();
        for (String n : names) {
            Clip c = CLIPS.get(n);
            if (c != null) return c;
        }
        return null;
    }

    // ---------- Длительности (в секундах) ----------

    public static float extractDuration() {
        Clip c = clip("extract");
        return c != null && c.duration > 0.05F ? c.duration : 0.8F;
    }

    public static float retractDuration() {
        Clip c = clip("retract");
        return c != null && c.duration > 0.05F ? c.duration : extractDuration();
    }

    public static float attackDuration() {
        Clip c = clip("attack", "atack");
        return c != null && c.duration > 0.05F ? c.duration : 0.5F;
    }

    // ---------- Позы ----------

    /**
     * Поза доставания/убирания. phase: 0 = клинки убраны, 1 = выдвинуты.
     * При доставании играет "extract" вперёд, при убирании "retract" вперёд (с того места, где остановилась прошлая анимация).
     */
    public static Pose base(float phase, boolean extending) {
        Pose pose = new Pose();
        Clip extract = clip("extract");
        Clip retract = clip("retract");
        if (extending) {
            if (extract != null) apply(pose, extract, phase * extract.duration, null);
        } else if (retract != null) {
            apply(pose, retract, (1F - phase) * retract.duration, null);
        } else if (extract != null) {
            apply(pose, extract, phase * extract.duration, null); // нет "retract": проигрываем доставание задом наперёд
        }
        return pose;
    }

    /** Накладывает анимацию удара на выдвинутый клинок. Только для одной стороны. */
    public static void overlayAttack(Pose pose, float timeSeconds, boolean rightSide) {
        Clip attack = clip("attack", "atack");
        if (attack != null) apply(pose, attack, timeSeconds, rightSide ? RIGHT_BONES : LEFT_BONES);
    }

    private static void apply(Pose pose, Clip clip, float t, String[] onlyBones) {
        for (Map.Entry<String, Bone> en : clip.bones.entrySet()) {
            String name = en.getKey();
            if (onlyBones != null && !contains(onlyBones, name)) continue;
            Bone b = en.getValue();
            if (b.position != null) pose.pos.put(name, b.position.sample(t));
            if (b.rotation != null) pose.rot.put(name, b.rotation.sample(t));
        }
    }

    private static boolean contains(String[] arr, String s) {
        for (String a : arr) {
            if (a.equals(s)) return true;
        }
        return false;
    }
}
