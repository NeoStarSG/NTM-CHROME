package com.ntmcp.network;

import com.ntmcp.mantis.MantisManager;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;

/** Пакет "клиент -> сервер": игрок нажал клавишу клинков-богомола. */
public class ToggleMantisPacket implements IMessage {

    public ToggleMantisPacket() {}

    @Override
    public void fromBytes(ByteBuf buf) {}

    @Override
    public void toBytes(ByteBuf buf) {}

    public static class Handler implements IMessageHandler<ToggleMantisPacket, IMessage> {
        @Override
        public IMessage onMessage(ToggleMantisPacket message, MessageContext ctx) {
            MantisManager.toggle(ctx.getServerHandler().playerEntity);
            return null;
        }
    }
}
