package com.ntmcp.handler;

import com.ntmcp.network.ActivateCirculatoryPacket;
import com.ntmcp.network.ActivateOsPacket;
import com.ntmcp.network.OpenImplantGuiPacket;
import com.ntmcp.network.ToggleMantisPacket;
import com.ntmcp.network.PacketHandler;
import com.ntmcp.proxy.ClientProxy;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.InputEvent;

public class KeyInputHandler {

    @SubscribeEvent
    public void onKeyInput(InputEvent.KeyInputEvent e) {
        // Нажали клавишу импланов (по умолчанию I) -> просим сервер открыть окно
        if (ClientProxy.openImplants.isPressed()) {
            PacketHandler.INSTANCE.sendToServer(new OpenImplantGuiPacket());
        }
        // Клавиша импланта ОС (по умолчанию V) -> сервер вызывает имплант из слота Операционной системы
        if (ClientProxy.osKey.isPressed()) {
            PacketHandler.INSTANCE.sendToServer(new ActivateOsPacket());
        }
        // Клавиша активных имплантов кровеносной системы (по умолчанию G): Кровяной насос
        if (ClientProxy.circulatoryKey.isPressed()) {
            PacketHandler.INSTANCE.sendToServer(new ActivateCirculatoryPacket());
        }
        // Клавиша клинков-богомола (по умолчанию B): выдвинуть / убрать
        if (ClientProxy.mantisKey.isPressed()) {
            PacketHandler.INSTANCE.sendToServer(new ToggleMantisPacket());
        }
    }
}
