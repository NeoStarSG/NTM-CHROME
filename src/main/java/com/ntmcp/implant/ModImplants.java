package com.ntmcp.implant;

import com.ntmcp.CyberpunkNTM;
import cpw.mods.fml.common.registry.GameRegistry;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.item.Item;

public class ModImplants {

    /** Вкладка в креативе, чтобы импланты было легко достать для тестов. */
    public static final CreativeTabs TAB = new CreativeTabs("ntmcp") {
        @Override
        @SideOnly(Side.CLIENT)
        public Item getTabIconItem() {
            return kiroshiOptics;
        }
    };

    public static Item kiroshiOptics;        // оптика Kiroshi
    public static Item sandevistanMilitech;  // Sandevistan Militech
    public static Item mantisBlades;         // клинки-богомол (руки)

    // Кровеносная система
    public static Item adrenalineBooster;    // Адреналиновый ускоритель
    public static Item bioconductor;         // Биопроводник
    public static Item biomonitor;           // Биомонитор
    public static Item bioplasticVessels;    // Биопластиковые сосуды
    public static Item bloodPump;            // Кровяной насос
    public static Item feedbackCircuit;      // Цепь обратной связи
    public static Item microgenerator;       // Микрогенератор
    public static Item secondHeart;          // Второе сердце
    public static Item synLungs;             // Синтетические лёгкие

    public static void init() {
        // Второй параметр — цена человечности. Тип определяет, в какую категорию слотов встаёт имплант.
        kiroshiOptics = register("kiroshi_optics", new ItemImplant(ImplantType.FACE, 8F));
        sandevistanMilitech = register("sandevistan_militech", new ItemSandevistan());
        mantisBlades = register("mantis_blades", new ItemMantisBlades());

        // Кровеносная система (всего 3 слота). Второй параметр: цена человечности.
        adrenalineBooster = register("adrenaline_booster", new ItemImplant(ImplantType.CIRCULATORY, 4F));
        bioconductor = register("bioconductor", new ItemImplant(ImplantType.CIRCULATORY, 5F));
        biomonitor = register("biomonitor", new ItemImplant(ImplantType.CIRCULATORY, 6F));
        bioplasticVessels = register("bioplastic_vessels", new ItemImplant(ImplantType.CIRCULATORY, 4F));
        bloodPump = register("blood_pump", new ItemBloodPump());
        feedbackCircuit = register("feedback_circuit", new ItemImplant(ImplantType.CIRCULATORY, 5F));
        microgenerator = register("microgenerator", new ItemImplant(ImplantType.CIRCULATORY, 5F));
        secondHeart = register("second_heart", new ItemImplant(ImplantType.CIRCULATORY, 12F));
        synLungs = register("syn_lungs", new ItemImplant(ImplantType.CIRCULATORY, 4F));
        // TODO: рецепты GameRegistry.addRecipe(...) — когда определимся с крафтом
    }

    private static Item register(String name, Item item) {
        item.setUnlocalizedName(name);
        item.setTextureName(CyberpunkNTM.MODID + ":" + name);
        item.setCreativeTab(TAB);
        GameRegistry.registerItem(item, name);
        return item;
    }
}
