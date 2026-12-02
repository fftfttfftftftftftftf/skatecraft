package com.skatecraft.network;

import com.skatecraft.Skatecraft;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Server -> client: "you just rammed this thing", so it shows up in the combo. */
public record RamPayload(String targetName) implements CustomPacketPayload {
    public static final Type<RamPayload> TYPE = new Type<>(Skatecraft.id("ram"));
    public static final StreamCodec<RegistryFriendlyByteBuf, RamPayload> CODEC =
            StreamCodec.composite(ByteBufCodecs.STRING_UTF8, RamPayload::targetName, RamPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
