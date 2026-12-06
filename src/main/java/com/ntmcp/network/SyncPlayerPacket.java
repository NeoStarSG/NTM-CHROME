package com.ntmcp.network;

import com.ntmcp.CyberpunkNTM;
import com.ntmcp.core.CyberPlayerProperties;
import cpw.mods.fml.common.network.ByteBufUtils;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;
import net.minecraft.nbt.NBTTagCompound;

/**
 * Пакет "сервер -> клиент": "вот твои импланты и человечность".
 * Внутри те же данные, что сохраняются в файл мира (NBT).
 * Клиенту это нужно, чтобы эффекты (зум и т.д.) знали, что на игроке установлено.
 */
public class SyncPlayerPacket implements IMessage {

    private NBTTagCompound data;

    public SyncPlayerPacket() {}

    public SyncPlayerPacket(CyberPlayerProperties props) {
        this.data = new NBTTagCompound();
        props.saveNBTData(this.data);
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        this.data = ByteBufUtils.readTag(buf);
    }

    @Override
    public void toBytes(ByteBuf buf) {
        ByteBufUtils.writeTag(buf, this.data);
    }

    public static class Handler implements IMessageHandler<SyncPlayerPacket, IMessage> {
        @Override
        public IMessage onMessage(SyncPlayerPacket message, MessageContext ctx) {
            // Клиентский код вызываем через proxy, чтобы этот класс безопасно грузился и на сервере
            CyberpunkNTM.proxy.handleSync(message.data);
            return null;
        }
    }
}
