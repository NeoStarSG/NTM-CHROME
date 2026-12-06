package com.ntmcp.network;

import com.ntmcp.CyberpunkNTM;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;

/**
 * Пакет "сервер -> клиент": у такого-то игрока Сандевистан включился/выключился.
 * ticks: если включён — сколько тиков осталось работать, если выключен — сколько тиков перезарядки.
 */
public class SandevistanPacket implements IMessage {

    private int entityId;
    private boolean active;
    private int ticks;

    public SandevistanPacket() {}

    public SandevistanPacket(int entityId, boolean active, int ticks) {
        this.entityId = entityId;
        this.active = active;
        this.ticks = ticks;
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        entityId = buf.readInt();
        active = buf.readBoolean();
        ticks = buf.readInt();
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeInt(entityId);
        buf.writeBoolean(active);
        buf.writeInt(ticks);
    }

    public static class Handler implements IMessageHandler<SandevistanPacket, IMessage> {
        @Override
        public IMessage onMessage(SandevistanPacket message, MessageContext ctx) {
            CyberpunkNTM.proxy.handleSandevistan(message.entityId, message.active, message.ticks);
            return null;
        }
    }
}
