package com.ntmcp.network;

import com.ntmcp.CyberpunkNTM;
import com.ntmcp.gui.GuiHandler;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayerMP;

/**
 * Пакет "клиент -> сервер": "я нажал I, открой мне окно имплантов".
 * Окна с предметами в Майнкрафте обязаны открываться через сервер, поэтому нужен пакет.
 * Данных внутри нет — сам факт пакета и есть команда.
 */
public class OpenImplantGuiPacket implements IMessage {

    public OpenImplantGuiPacket() {}

    @Override
    public void fromBytes(ByteBuf buf) {}

    @Override
    public void toBytes(ByteBuf buf) {}

    public static class Handler implements IMessageHandler<OpenImplantGuiPacket, IMessage> {
        @Override
        public IMessage onMessage(OpenImplantGuiPacket message, MessageContext ctx) {
            EntityPlayerMP player = ctx.getServerHandler().playerEntity;
            player.openGui(CyberpunkNTM.instance, GuiHandler.GUI_IMPLANTS, player.worldObj,
                    (int) player.posX, (int) player.posY, (int) player.posZ);
            return null;
        }
    }
}
