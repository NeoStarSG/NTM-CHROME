package com.ntmcp.proxy;

import com.ntmcp.client.MantisClient;
import com.ntmcp.client.MantisThirdPerson;
import com.ntmcp.handler.ClientEventHandler;
import com.ntmcp.handler.KeyInputHandler;
import com.ntmcp.handler.SandevistanClientHandler;
import cpw.mods.fml.client.registry.ClientRegistry;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.common.MinecraftForge;
import org.lwjgl.input.Keyboard;

public class ClientProxy extends CommonProxy {

    public static KeyBinding openImplants; // клавиша открытия интерфейса имплантов
    public static KeyBinding zoomKey;      // клавиша зума оптики Kiroshi (удерживать)
    public static KeyBinding circulatoryKey; // клавиша активных имплантов кровеносной системы (Кровяной насос)
    public static KeyBinding mantisKey;    // клавиша выдвижения клинков-богомола
    public static KeyBinding osKey;        // клавиша импланта Операционной системы (Сандевистан, в будущем кибердеки)

    private final ClientEventHandler clientEvents = new ClientEventHandler();
    private final SandevistanClientHandler sandevistanClient = new SandevistanClientHandler();

    @Override
    public void init(FMLInitializationEvent e) {
        openImplants = new KeyBinding("key.ntmcp.implants", Keyboard.KEY_I, "key.categories.ntmcp");
        zoomKey = new KeyBinding("key.ntmcp.zoom", Keyboard.KEY_Z, "key.categories.ntmcp");
        mantisKey = new KeyBinding("key.ntmcp.mantis", Keyboard.KEY_B, "key.categories.ntmcp");
        circulatoryKey = new KeyBinding("key.ntmcp.circulatory", Keyboard.KEY_G, "key.categories.ntmcp");
        osKey = new KeyBinding("key.ntmcp.os_ability", Keyboard.KEY_V, "key.categories.ntmcp");
        ClientRegistry.registerKeyBinding(openImplants);
        ClientRegistry.registerKeyBinding(zoomKey);
        ClientRegistry.registerKeyBinding(osKey);
        ClientRegistry.registerKeyBinding(mantisKey);
        ClientRegistry.registerKeyBinding(circulatoryKey);
        FMLCommonHandler.instance().bus().register(new KeyInputHandler());

        // Клиентские события (зум, оверлей, приём данных): регистрируем на обеих шинах событий
        MinecraftForge.EVENT_BUS.register(clientEvents);
        FMLCommonHandler.instance().bus().register(clientEvents);
        MinecraftForge.EVENT_BUS.register(new MantisThirdPerson()); // клинки от третьего лица
        MinecraftForge.EVENT_BUS.register(sandevistanClient);
        FMLCommonHandler.instance().bus().register(sandevistanClient);
    }

    @Override
    public void handleSync(NBTTagCompound data) {
        clientEvents.receiveSync(data);
    }

    @Override
    public void handleSandevistan(int entityId, boolean active, int ticks) {
        sandevistanClient.receive(entityId, active, ticks);
    }

    @Override
    public void handleMantis(int entityId, boolean extended, int sides) {
        MantisClient.setState(entityId, extended, sides);
    }
}
