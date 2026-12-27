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

    public record RequestMastery() implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<RequestMastery> TYPE = Packets.type("request_mastery");
        public static final StreamCodec<RegistryFriendlyByteBuf, RequestMastery> CODEC = StreamCodec.unit(new RequestMastery());
        @Override public CustomPacketPayload.Type<RequestMastery> type() { return TYPE; }
    }

    public record BuyMastery(int skill) implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<BuyMastery> TYPE = Packets.type("buy_mastery");
        public static final StreamCodec<RegistryFriendlyByteBuf, BuyMastery> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, BuyMastery::skill, BuyMastery::new);
        @Override public CustomPacketPayload.Type<BuyMastery> type() { return TYPE; }
    }

    public record SyncMastery(int level, int points, int[] ranks) implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<SyncMastery> TYPE = Packets.type("sync_mastery");
        public static final StreamCodec<RegistryFriendlyByteBuf, SyncMastery> CODEC = StreamCodec.of(
                (buf, packet) -> {
                    buf.writeVarInt(packet.level()); buf.writeVarInt(packet.points());
                    for (int i = 0; i < 9; i++) buf.writeVarInt(i < packet.ranks().length ? packet.ranks()[i] : 0);
                },
                buf -> {
                    int level = buf.readVarInt(), points = buf.readVarInt();
                    int[] ranks = new int[9];
                    for (int i = 0; i < 9; i++) ranks[i] = buf.readVarInt();
                    return new SyncMastery(level, points, ranks);
                });
        @Override public CustomPacketPayload.Type<SyncMastery> type() { return TYPE; }
    }

    public record ToggleOrb() implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<ToggleOrb> TYPE = Packets.type("toggle_orb");
        public static final StreamCodec<RegistryFriendlyByteBuf, ToggleOrb> CODEC =
                StreamCodec.unit(new ToggleOrb());

        @Override
        public CustomPacketPayload.Type<ToggleOrb> type() { return TYPE; }
    }

    public record OpenAbilityScreen() implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<OpenAbilityScreen> TYPE = Packets.type("open_ability_screen");
        public static final StreamCodec<RegistryFriendlyByteBuf, OpenAbilityScreen> CODEC =
                StreamCodec.unit(new OpenAbilityScreen());
        @Override
        public CustomPacketPayload.Type<OpenAbilityScreen> type() { return TYPE; }
    }

    public record SelectAbility(int ability) implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<SelectAbility> TYPE = Packets.type("select_ability");
        public static final StreamCodec<RegistryFriendlyByteBuf, SelectAbility> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, SelectAbility::ability, SelectAbility::new);
        @Override
        public CustomPacketPayload.Type<SelectAbility> type() { return TYPE; }
    }

    public record SelectColor(int color) implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<SelectColor> TYPE = Packets.type("select_color");
        public static final StreamCodec<RegistryFriendlyByteBuf, SelectColor> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, SelectColor::color, SelectColor::new);

        @Override
        public CustomPacketPayload.Type<SelectColor> type() { return TYPE; }
    }

    public record OpenColorScreen() implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<OpenColorScreen> TYPE = Packets.type("open_color_screen");
        public static final StreamCodec<RegistryFriendlyByteBuf, OpenColorScreen> CODEC =
                StreamCodec.unit(new OpenColorScreen());

        @Override
        public CustomPacketPayload.Type<OpenColorScreen> type() { return TYPE; }
    }

    public record Sync(int entityId, boolean on, int color, int ability) implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<Sync> TYPE = Packets.type("sync");
        public static final StreamCodec<RegistryFriendlyByteBuf, Sync> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Sync::entityId,
                ByteBufCodecs.BOOL, Sync::on,
                ByteBufCodecs.VAR_INT, Sync::color,
                ByteBufCodecs.VAR_INT, Sync::ability,
                Sync::new);

        @Override
        public CustomPacketPayload.Type<Sync> type() { return TYPE; }
    }

    public record DrillDash() implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<DrillDash> TYPE = Packets.type("drill_dash");
        public static final StreamCodec<RegistryFriendlyByteBuf, DrillDash> CODEC =
                StreamCodec.unit(new DrillDash());
        @Override public CustomPacketPayload.Type<DrillDash> type() { return TYPE; }
    }

    public record CooldownStatus(int ticksLeft, int totalTicks) implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<CooldownStatus> TYPE = Packets.type("cooldown_status");
        public static final StreamCodec<RegistryFriendlyByteBuf, CooldownStatus> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, CooldownStatus::ticksLeft,
                ByteBufCodecs.VAR_INT, CooldownStatus::totalTicks,
                CooldownStatus::new);
        @Override public CustomPacketPayload.Type<CooldownStatus> type() { return TYPE; }
    }

    public record CastStatus(int ticksLeft, int totalTicks) implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<CastStatus> TYPE = Packets.type("cast_status");
        public static final StreamCodec<RegistryFriendlyByteBuf, CastStatus> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, CastStatus::ticksLeft,
                ByteBufCodecs.VAR_INT, CastStatus::totalTicks,
                CastStatus::new);

        @Override
        public CustomPacketPayload.Type<CastStatus> type() { return TYPE; }
    }

    public record Status(float energy, int color, int ability, float maxEnergy) implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<Status> TYPE = Packets.type("status");
        public static final StreamCodec<RegistryFriendlyByteBuf, Status> CODEC = StreamCodec.composite(
                ByteBufCodecs.FLOAT, Status::energy,
                ByteBufCodecs.VAR_INT, Status::color,
                ByteBufCodecs.VAR_INT, Status::ability,
                ByteBufCodecs.FLOAT, Status::maxEnergy,
                Status::new);

        @Override
        public CustomPacketPayload.Type<Status> type() { return TYPE; }
    }
}
