package com.skatecraft.network;

import com.skatecraft.Skatecraft;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client -> server: "I just ate pavement at this speed, throw me off the board." */
public record BailPayload(float speed) implements CustomPacketPayload {
    public static final Type<BailPayload> TYPE = new Type<>(Skatecraft.id("bail"));
    public static final StreamCodec<RegistryFriendlyByteBuf, BailPayload> CODEC =
            StreamCodec.composite(ByteBufCodecs.FLOAT, BailPayload::speed, BailPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
