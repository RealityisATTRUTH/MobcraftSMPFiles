package com.reality.mobcraft.net;

import com.reality.mobcraft.MobCraft;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** A Spider's own game telling the server what its legs are holding on to. Only sent when it changes. */
public record SpiderHoldPayload(int how) implements CustomPacketPayload {

    public static final int NOTHING = 0;
    public static final int WALL = 1;
    public static final int CEILING = 2;

    public static final CustomPacketPayload.Type<SpiderHoldPayload> TYPE =
            new CustomPacketPayload.Type<>(MobCraft.id("spider_hold"));

    public static final StreamCodec<ByteBuf, SpiderHoldPayload> CODEC =
            StreamCodec.composite(ByteBufCodecs.VAR_INT, SpiderHoldPayload::how, SpiderHoldPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
