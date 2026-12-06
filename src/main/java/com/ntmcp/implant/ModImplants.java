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

    public static void init() {
        // Второй параметр — цена человечности. Тип определяет, в какую категорию слотов встаёт имплант.
        kiroshiOptics = register("kiroshi_optics", new ItemImplant(ImplantType.FACE, 8F));
        sandevistanMilitech = register("sandevistan_militech", new ItemSandevistan());
        mantisBlades = register("mantis_blades", new ItemMantisBlades());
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
