package com.example.vortexorb;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

@Mod(VortexOrb.ID)
public class VortexOrb {
    public static final String ID = "vortexorb";

    // настройки: можно менять числа
    private static final float DAMAGE = 200;        // 20 = 10 сердец
    private static final double RADIUS = 6;         // радиус урона в блоках
    private static final float MAX_ENERGY = 100;
    private static final float DRAIN = 0.25F;       // расход за тик (5 в секунду)
    private static final float REGEN = 0.5F;        // восстановление за тик (10 в секунду)
    private static final float HIT_COST = 30;       // расход на удар
    public static final int COLORS = 6;

    // сервер
    private static final Set<UUID> ACTIVE = new HashSet<>();
    private static final Map<UUID, Float> ENERGY = new HashMap<>();
    private static final Map<UUID, Integer> COLOR = new HashMap<>();
    // клиент: id игрока -> цвет его сферы, плюс своя энергия и цвет
    public static final Map<Integer, Integer> VISIBLE = new HashMap<>();
    public static float clientEnergy = MAX_ENERGY;
    public static int clientColor = 0;

    public VortexOrb(IEventBus modBus) {
        modBus.addListener(this::registerPackets);
        NeoForge.EVENT_BUS.addListener(this::onHit);
        NeoForge.EVENT_BUS.addListener(this::onTick);
        NeoForge.EVENT_BUS.addListener((PlayerEvent.StartTracking e) -> {
            if (e.getTarget() instanceof ServerPlayer target && ACTIVE.contains(target.getUUID())) {
                PacketDistributor.sendToPlayer((ServerPlayer) e.getEntity(),
                        new Packets.Sync(target.getId(), true, color(target)));
            }
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> {
            ACTIVE.remove(e.getEntity().getUUID());
            ENERGY.remove(e.getEntity().getUUID());
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerRespawnEvent e) -> {
            ENERGY.remove(e.getEntity().getUUID());
            turnOff((ServerPlayer) e.getEntity());
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerChangedDimensionEvent e) -> turnOff((ServerPlayer) e.getEntity()));
    }

    private static int color(ServerPlayer player) {
        return COLOR.getOrDefault(player.getUUID(), 0);
    }

    private static float energy(ServerPlayer player) {
        return ENERGY.getOrDefault(player.getUUID(), MAX_ENERGY);
    }

    private static void sendSync(ServerPlayer player) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player,
                new Packets.Sync(player.getId(), ACTIVE.contains(player.getUUID()), color(player)));
    }

    private static void turnOff(ServerPlayer player) {
        ACTIVE.remove(player.getUUID());
        sendSync(player);
    }

    private void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !player.isAlive()) return;
        boolean active = ACTIVE.contains(player.getUUID());
        float value = Math.max(0, Math.min(MAX_ENERGY, energy(player) + (active ? -DRAIN : REGEN)));
        ENERGY.put(player.getUUID(), value);
        if (active && value <= 0) turnOff(player);
        if (player.tickCount % 4 == 0) {
            PacketDistributor.sendToPlayer(player, new Packets.Status(value, color(player)));
        }
    }

    private void onHit(LivingIncomingDamageEvent event) {
        if (!event.getSource().is(DamageTypes.PLAYER_ATTACK)
                || !(event.getSource().getDirectEntity() instanceof ServerPlayer player)
                || !ACTIVE.contains(player.getUUID())) return;

        // сначала выключаем сферу, чтобы удар не сработал дважды
        turnOff(player);
        ENERGY.put(player.getUUID(), Math.max(0, energy(player) - HIT_COST));
        event.setAmount(DAMAGE);

        LivingEntity target = event.getEntity();
        var around = player.serverLevel().getEntitiesOfClass(LivingEntity.class,
                target.getBoundingBox().inflate(RADIUS),
                e -> e != target && !(e instanceof Player) && e.distanceTo(target) <= RADIUS);
        for (LivingEntity other : around) {
            other.hurt(player.damageSources().indirectMagic(player, player), DAMAGE);
            other.knockback(2.0, target.getX() - other.getX(), target.getZ() - other.getZ());
        }
        target.knockback(2.5, player.getX() - target.getX(), player.getZ() - target.getZ());

        double y = target.getY() + target.getBbHeight() / 2;
        player.serverLevel().sendParticles(ParticleTypes.EXPLOSION_EMITTER,
                target.getX(), y, target.getZ(), 1, 0, 0, 0, 0);
        player.serverLevel().sendParticles(ParticleTypes.CLOUD,
                target.getX(), y, target.getZ(), 150, 0.5, 0.5, 0.5, 0.6);
        player.serverLevel().playSound(null, target.blockPosition(),
                SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 1.0F, 1.2F);
    }

    private void registerPackets(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("2");
        registrar.playToServer(Packets.Action.TYPE, Packets.Action.CODEC, (packet, context) -> {
            ServerPlayer player = (ServerPlayer) context.player();
            UUID id = player.getUUID();
            if (packet.changeColor()) {
                int next = (color(player) + 1) % COLORS;
                COLOR.put(id, next);
                player.displayClientMessage(Component.translatable("vortexorb.color." + next), true);
            } else if (!ACTIVE.remove(id)) {
                if (energy(player) >= HIT_COST) {
                    ACTIVE.add(id);
                } else {
                    player.displayClientMessage(Component.translatable("vortexorb.no_energy"), true);
                }
            }
            sendSync(player);
        });
        registrar.playToClient(Packets.Sync.TYPE, Packets.Sync.CODEC, (packet, context) -> {
            if (packet.on()) VISIBLE.put(packet.entityId(), packet.color());
            else VISIBLE.remove(packet.entityId());
        });
        registrar.playToClient(Packets.Status.TYPE, Packets.Status.CODEC, (packet, context) -> {
            clientEnergy = packet.energy();
            clientColor = packet.color();
        });
    }
}
