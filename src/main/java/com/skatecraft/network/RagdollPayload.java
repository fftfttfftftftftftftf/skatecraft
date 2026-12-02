package com.skatecraft.network;

import com.skatecraft.Skatecraft;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Server -> client: draw this entity as a ragdoll.
 * ticks = -1 means forever. settled = skip the tumble and show it already lying down.
 */
public record RagdollPayload(int entityId, int ticks, boolean settled) implements CustomPacketPayload {
    public static final Type<RagdollPayload> TYPE = new Type<>(Skatecraft.id("ragdoll"));
    public static final StreamCodec<RegistryFriendlyByteBuf, RagdollPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, RagdollPayload::entityId,
            ByteBufCodecs.INT, RagdollPayload::ticks,
            ByteBufCodecs.BOOL, RagdollPayload::settled,
            RagdollPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
