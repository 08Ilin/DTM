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
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModConfig;
import net.neoforged.fml.ModLoadingContext;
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

    public static final float MAX_ENERGY = 100;
    public static final int COLORS = 6;

    // сервер
    private static final Set<UUID> ACTIVE = new HashSet<>();
    private static final Map<UUID, Float> ENERGY = new HashMap<>();
    private static final Map<UUID, Integer> COLOR = new HashMap<>();
    private static final Map<UUID, Long> LAST_HIT = new HashMap<>();
    // клиент: id игрока -> цвет его сферы, плюс своя энергия и цвет
    public static final Map<Integer, Integer> VISIBLE = new HashMap<>();
    public static float clientEnergy = MAX_ENERGY;
    public static int clientColor = 0;

    public VortexOrb(IEventBus modBus) {
        ModLoadingContext.get().getActiveContainer().registerConfig(ModConfig.Type.SERVER, Config.SPEC);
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
            UUID id = e.getEntity().getUUID();
            ACTIVE.remove(id);
            ENERGY.remove(id);
            COLOR.remove(id);
            LAST_HIT.remove(id);
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerRespawnEvent e) -> {
            ENERGY.remove(e.getEntity().getUUID());
            LAST_HIT.remove(e.getEntity().getUUID());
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
        float value = Math.max(0, Math.min(MAX_ENERGY, energy(player)
                + (active ? -Config.DRAIN.get() / 20.0F : Config.REGEN.get() / 20.0F)));
        ENERGY.put(player.getUUID(), value);
        if (active && value <= 0) turnOff(player);
        if (active) {
            // амбиент-частицы вокруг игрока со сферой
            if (player.tickCount % 8 == 0) {
                player.serverLevel().sendParticles(ParticleTypes.END_ROD,
                        player.getX(), player.getY() + 1.0, player.getZ(), 2, 0.35, 0.4, 0.35, 0.01);
            }
            if (Config.PULL.get() && player.tickCount % 10 == 0) pullNearby(player);
        }
        if (player.tickCount % 4 == 0) {
            PacketDistributor.sendToPlayer(player, new Packets.Status(value, color(player)));
        }
    }

    /** Вихрь слегка втягивает мобов к игроку. */
    private static void pullNearby(ServerPlayer player) {
        double radius = Config.RADIUS.get();
        double strength = Config.PULL_STRENGTH.get();
        var around = player.serverLevel().getEntitiesOfClass(LivingEntity.class,
                player.getBoundingBox().inflate(radius),
                e -> e != player && !(e instanceof Player)
                        && e.distanceTo(player) <= radius && e.distanceTo(player) > 1.2);
        for (LivingEntity mob : around) {
            double dx = player.getX() - mob.getX();
            double dz = player.getZ() - mob.getZ();
            double dist = Math.sqrt(dx * dx + dz * dz);
            if (dist < 0.1) continue;
            mob.addDeltaMovement(dx / dist * strength, 0.02, dz / dist * strength);
            mob.hurtMarked = true;
        }
    }

    private void onHit(LivingIncomingDamageEvent event) {
        if (!event.getSource().is(DamageTypes.PLAYER_ATTACK)
                || !(event.getSource().getDirectEntity() instanceof ServerPlayer player)
                || !ACTIVE.contains(player.getUUID())) return;

        long now = player.level().getGameTime();
        if (now - LAST_HIT.getOrDefault(player.getUUID(), Long.MIN_VALUE) < Config.COOLDOWN_TICKS.get()) {
            return; // перезарядка: обычный удар, сфера не тратится
        }
        LAST_HIT.put(player.getUUID(), now);

        int orbColor = color(player);
        // сначала выключаем сферу, чтобы удар не сработал дважды
        turnOff(player);
        ENERGY.put(player.getUUID(), Math.max(0, energy(player) - Config.HIT_COST.get()));
        float damage = Config.DAMAGE.get().floatValue();
        event.setAmount(damage);

        LivingEntity target = event.getEntity();
        double radius = Config.RADIUS.get();
        var around = player.serverLevel().getEntitiesOfClass(LivingEntity.class,
                target.getBoundingBox().inflate(radius),
                e -> e != target && !(e instanceof Player) && e.distanceTo(target) <= radius);
        for (LivingEntity other : around) {
            other.hurt(player.damageSources().indirectMagic(player, player), damage);
            other.knockback(2.0, target.getX() - other.getX(), target.getZ() - other.getZ());
        }
        target.knockback(2.5, player.getX() - target.getX(), player.getZ() - target.getZ());

        if (Config.COLOR_EFFECTS.get()) {
            applyColorEffect(target, orbColor, player);
        }

        double y = target.getY() + target.getBbHeight() / 2;
        player.serverLevel().sendParticles(ParticleTypes.EXPLOSION_EMITTER,
                target.getX(), y, target.getZ(), 1, 0, 0, 0, 0);
        player.serverLevel().sendParticles(ParticleTypes.CLOUD,
                target.getX(), y, target.getZ(), 150, 0.5, 0.5, 0.5, 0.6);
        player.serverLevel().playSound(null, target.blockPosition(),
                SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 1.0F, 1.2F);
    }

    /** Дополнительный эффект в зависимости от цвета сферы. */
    private static void applyColorEffect(LivingEntity target, int color, ServerPlayer player) {
        switch (color) {
            case 1 -> target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 100, 2)); // замедление
            case 2 -> { // подброс вверх
                target.addDeltaMovement(0, 0.9, 0);
                target.hurtMarked = true;
            }
            case 3 -> target.setRemainingFireTicks(160); // поджог 8 секунд
            case 4 -> target.addEffect(new MobEffectInstance(MobEffects.GLOWING, 200, 0)); // свечение
            case 5 -> target.knockback(1.5, // белый: дополнительный сильный отброс
                    player.getX() - target.getX(), player.getZ() - target.getZ());
            default -> { }
        }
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
                player.serverLevel().playSound(null, player.blockPosition(),
                        SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.5F, 1.5F);
            } else if (ACTIVE.remove(id)) {
                player.serverLevel().playSound(null, player.blockPosition(),
                        SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 0.5F, 1.3F);
            } else if (energy(player) >= Config.HIT_COST.get()) {
                ACTIVE.add(id);
                player.serverLevel().playSound(null, player.blockPosition(),
                        SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.5F, 1.3F);
            } else {
                player.displayClientMessage(Component.translatable("vortexorb.no_energy"), true);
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
