package com.ntmcp.network;

import com.ntmcp.CyberpunkNTM;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;

/**
 * Пакет "сервер -> клиент": у игрока с таким id клинки выдвинуты или убраны.
 * sides: на каких руках стоят клинки (бит 1 = правая, бит 2 = левая), нужно, чтобы клиенты знали,
 * какие клинки рисовать (чужие импланты клиент не видит).
 */
public class MantisStatePacket implements IMessage {

    private int entityId;
    private boolean extended;
    private int sides;

    public MantisStatePacket() {}

    public MantisStatePacket(int entityId, boolean extended, int sides) {
        this.entityId = entityId;
        this.extended = extended;
        this.sides = sides;
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        entityId = buf.readInt();
        extended = buf.readBoolean();
        sides = buf.readInt();
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeInt(entityId);
        buf.writeBoolean(extended);
        buf.writeInt(sides);
    }

    public static class Handler implements IMessageHandler<MantisStatePacket, IMessage> {
        @Override
        public IMessage onMessage(MantisStatePacket message, MessageContext ctx) {
            CyberpunkNTM.proxy.handleMantis(message.entityId, message.extended, message.sides);
            return null;
        }
    }
}
