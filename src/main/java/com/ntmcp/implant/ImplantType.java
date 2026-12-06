package com.ntmcp.implant;

/**
 * Категории слотов имплантов (как в Cyberpunk 2077).
 *
 * ВАЖНО: порядок категорий здесь = порядок на экране.
 * Чётные (0, 2, 4...) стоят слева, нечётные (1, 3, 5...) справа,
 * по две категории в ряд:
 *   ряд 1: Лобная кора      | Операционная система
 *   ряд 2: Руки             | Лицо
 *   ряд 3: Скелет           | Кисти
 *   ряд 4: Нервная система  | Кровеносная система
 *   ряд 5: Кожный покров    | Ноги
 *
 * Число в скобках — сколько слотов в категории.
 * Хочешь больше/меньше слотов — меняй только это число, остальное подстроится само.
 */
public enum ImplantType {
    FRONTAL_CORTEX("frontal_cortex", 3),
    OPERATING_SYSTEM("operating_system", 1),
    ARMS("arms", 2),
    FACE("face", 2),
    SKELETON("skeleton", 3),
    HANDS("hands", 2),
    NERVOUS("nervous", 3),
    CIRCULATORY("circulatory", 3),
    INTEGUMENTARY("integumentary", 3),
    LEGS("legs", 1);

    /** Сколько всего слотов у игрока (считается автоматически). */
    public static final int TOTAL_SLOTS;

    private final String key;
    private final int slotCount;
    private int firstSlot; // номер первого слота этой категории среди всех слотов

    ImplantType(String key, int slotCount) {
        this.key = key;
        this.slotCount = slotCount;
    }

    static {
        int n = 0;
        for (ImplantType t : values()) {
            t.firstSlot = n;
            n += t.slotCount;
        }
        TOTAL_SLOTS = n;
    }

    public int getSlotCount() {
        return slotCount;
    }

    public int getFirstSlot() {
        return firstSlot;
    }

    /** Ключ для файла перевода (lang): ntmcp.slot.<key> */
    public String getLangKey() {
        return "ntmcp.slot." + key;
    }

    /** Слева ли стоит категория на экране. */
    public boolean isLeftColumn() {
        return ordinal() % 2 == 0;
    }

    /** Номер ряда на экране (0..4). */
    public int getRow() {
        return ordinal() / 2;
    }

    /** По номеру слота узнаём его категорию. */
    public static ImplantType forSlot(int slot) {
        for (ImplantType t : values()) {
            if (slot >= t.firstSlot && slot < t.firstSlot + t.slotCount) return t;
        }
        return null;
    }
}
