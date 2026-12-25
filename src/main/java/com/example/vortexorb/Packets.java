package com.example.vortexorb;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public final class Packets {
    public record Toggle() implements CustomPacketPayload {
        public static final Type<Toggle> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(VortexOrb.ID, "toggle"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Toggle> CODEC = StreamCodec.unit(new Toggle());

        @Override
        public Type<Toggle> type() { return TYPE; }
    }

    public record Sync(int entityId, boolean on) implements CustomPacketPayload {
        public static final Type<Sync> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(VortexOrb.ID, "sync"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Sync> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Sync::entityId,
                ByteBufCodecs.BOOL, Sync::on,
                Sync::new);

        @Override
        public Type<Sync> type() { return TYPE; }
    }
}
