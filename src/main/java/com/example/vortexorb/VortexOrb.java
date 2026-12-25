package com.example.vortexorb;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

@Mod(VortexOrb.ID)
public class VortexOrb {
    public static final String ID = "vortexorb";
    // у кого сфера включена (на сервере)
    private static final Set<UUID> ACTIVE = new HashSet<>();
    // id сущностей со сферой (на клиенте)
    public static final Set<Integer> VISIBLE = new HashSet<>();

    public VortexOrb(IEventBus modBus) {
        modBus.addListener(this::registerPackets);
        NeoForge.EVENT_BUS.addListener((PlayerEvent.StartTracking e) -> {
            if (e.getTarget() instanceof ServerPlayer target && ACTIVE.contains(target.getUUID())) {
                PacketDistributor.sendToPlayer((ServerPlayer) e.getEntity(), new Packets.Sync(target.getId(), true));
            }
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> ACTIVE.remove(e.getEntity().getUUID()));
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerRespawnEvent e) -> turnOff((ServerPlayer) e.getEntity()));
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerChangedDimensionEvent e) -> turnOff((ServerPlayer) e.getEntity()));
    }

    private static void turnOff(ServerPlayer player) {
        ACTIVE.remove(player.getUUID());
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, new Packets.Sync(player.getId(), false));
    }

    private void registerPackets(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");
        registrar.playToServer(Packets.Toggle.TYPE, Packets.Toggle.CODEC, (packet, context) -> {
            ServerPlayer player = (ServerPlayer) context.player();
            boolean on = ACTIVE.add(player.getUUID());
            if (!on) ACTIVE.remove(player.getUUID());
            PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, new Packets.Sync(player.getId(), on));
        });
        registrar.playToClient(Packets.Sync.TYPE, Packets.Sync.CODEC, (packet, context) -> {
            if (packet.on()) VISIBLE.add(packet.entityId());
            else VISIBLE.remove(packet.entityId());
        });
    }
}
