package com.ntmcp.network;

import com.ntmcp.circulatory.CirculatoryManager;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;

/** Пакет "клиент -> сервер": нажата клавиша активных имплантов кровеносной системы (Кровяной насос и т.д.). */
public class ActivateCirculatoryPacket implements IMessage {

    public ActivateCirculatoryPacket() {}

    @Override
    public void fromBytes(ByteBuf buf) {}

    @Override
    public void toBytes(ByteBuf buf) {}

    public static class Handler implements IMessageHandler<ActivateCirculatoryPacket, IMessage> {
        @Override
        public IMessage onMessage(ActivateCirculatoryPacket message, MessageContext ctx) {
            CirculatoryManager.activate(ctx.getServerHandler().playerEntity);
            return null;
        }
    }
}
