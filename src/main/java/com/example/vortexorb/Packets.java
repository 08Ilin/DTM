package com.example.vortexorb;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public final class Packets {
    private static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> type(String name) {
        return new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(VortexOrb.ID, name));
    }

    public record Action(boolean changeColor) implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<Action> TYPE = Packets.type("action");
        public static final StreamCodec<RegistryFriendlyByteBuf, Action> CODEC = StreamCodec.composite(
                ByteBufCodecs.BOOL, Action::changeColor, Action::new);

        @Override
        public CustomPacketPayload.Type<Action> type() { return TYPE; }
    }

    public record Sync(int entityId, boolean on, int color) implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<Sync> TYPE = Packets.type("sync");
        public static final StreamCodec<RegistryFriendlyByteBuf, Sync> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Sync::entityId,
                ByteBufCodecs.BOOL, Sync::on,
                ByteBufCodecs.VAR_INT, Sync::color,
                Sync::new);

        @Override
        public CustomPacketPayload.Type<Sync> type() { return TYPE; }
    }

    public record Status(float energy, int color) implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<Status> TYPE = Packets.type("status");
        public static final StreamCodec<RegistryFriendlyByteBuf, Status> CODEC = StreamCodec.composite(
                ByteBufCodecs.FLOAT, Status::energy,
                ByteBufCodecs.VAR_INT, Status::color,
                Status::new);

        @Override
        public CustomPacketPayload.Type<Status> type() { return TYPE; }
    }
}
