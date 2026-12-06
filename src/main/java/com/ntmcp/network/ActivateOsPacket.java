package com.ntmcp.network;

import com.ntmcp.core.CyberPlayerProperties;
import com.ntmcp.implant.ImplantType;
import com.ntmcp.implant.ItemImplant;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;

/**
 * Пакет "клиент -> сервер": игрок нажал клавишу импланта Операционной системы.
 * Сервер смотрит, что стоит в слоте ОС, и вызывает у этого импланта onOsKey().
 * Поэтому будущие кибердеки и квикхаки подключаются без изменений в сети.
 */
public class ActivateOsPacket implements IMessage {

    public ActivateOsPacket() {}

    @Override
    public void fromBytes(ByteBuf buf) {}

    @Override
    public void toBytes(ByteBuf buf) {}

    public static class Handler implements IMessageHandler<ActivateOsPacket, IMessage> {
        @Override
        public IMessage onMessage(ActivateOsPacket message, MessageContext ctx) {
            EntityPlayerMP player = ctx.getServerHandler().playerEntity;
            CyberPlayerProperties props = CyberPlayerProperties.get(player);
            if (props == null) return null;
            ItemStack stack = props.getImplant(ImplantType.OPERATING_SYSTEM.getFirstSlot());
            if (stack != null && stack.getItem() instanceof ItemImplant) {
                ((ItemImplant) stack.getItem()).onOsKey(player, stack);
            }
            return null;
        }
    }
}
