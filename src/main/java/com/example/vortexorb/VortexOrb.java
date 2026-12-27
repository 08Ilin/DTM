package com.example.vortexorb;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.commands.Commands;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.ModLoadingContext;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.minecraft.world.item.CreativeModeTabs;

@Mod(VortexOrb.ID)
public class VortexOrb {
    public static final String ID = "vortexorb";

    public static final float MAX_ENERGY = 100;
    public static final int COLORS = 19;
    public static final int CAST_TICKS = 24;
    public static final int DRILL_CAST_TICKS = 20;
    public static final int ORB_COOLDOWN_TICKS = 54; // 2.7 seconds
    public static final int DRILL_COOLDOWN_TICKS = 46; // 2.3 seconds
    public static final int ABILITY_ORB = 0;
    public static final int ABILITY_DRILL = 1;

    private static final Set<UUID> ACTIVE = new HashSet<>();
    private static final Map<UUID, Float> ENERGY = new HashMap<>();
    private static final Map<UUID, Integer> COLOR = new HashMap<>();
    private static final Map<UUID, Long> LAST_HIT = new HashMap<>();
    private static final Map<UUID, Long> ABILITY_COOLDOWN_UNTIL = new HashMap<>();
    private static final Map<UUID, Float> ACTIVATION_REFUND = new HashMap<>();
    private static final Map<UUID, Integer> CASTING = new HashMap<>();
    private static final Map<UUID, Integer> STUNNED = new HashMap<>();
    private static final Map<UUID, Integer> DRILL_DASH_TICKS = new HashMap<>();
    private static final Map<UUID, Vec3> DRILL_DASH_DIRECTION = new HashMap<>();
    private static final Map<UUID, Set<UUID>> DRILL_DASH_HITS = new HashMap<>();

    public static final Map<Integer, Integer> VISIBLE = new HashMap<>();
    public static final Map<Integer, Integer> VISIBLE_ABILITY = new HashMap<>();
    public static float clientEnergy = MAX_ENERGY;
    public static float clientMaxEnergy = MAX_ENERGY;
    public static int clientColor = 0;
    public static int clientAbility = ABILITY_ORB;

    public VortexOrb(IEventBus modBus) {
        ModLoadingContext.get().getActiveContainer().registerConfig(ModConfig.Type.SERVER, Config.SPEC);
        ModItems.ITEMS.register(modBus);
        modBus.addListener(this::registerPackets);
        modBus.addListener((BuildCreativeModeTabContentsEvent event) -> {
            if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
                event.accept(ModItems.COLOR_PALETTE);
                event.accept(ModItems.ETHEREAL_ETHER);
            }
        });

        NeoForge.EVENT_BUS.addListener(this::onHit);
        NeoForge.EVENT_BUS.addListener(this::onDeath);
        NeoForge.EVENT_BUS.addListener(this::registerCommands);
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedInEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer player
                    && !player.getPersistentData().getBoolean("vortexorb_ability_chosen")) {
                PacketDistributor.sendToPlayer(player, new Packets.OpenAbilityScreen());
            }
        });
        NeoForge.EVENT_BUS.addListener(this::onTick);
        NeoForge.EVENT_BUS.addListener((EntityTickEvent.Post e) -> {
            if (!(e.getEntity() instanceof LivingEntity entity)) return;
            Integer ticks = STUNNED.get(entity.getUUID());
            if (ticks == null) return;
            if (ticks <= 1 || !entity.isAlive()) {
                STUNNED.remove(entity.getUUID());
                return;
            }
            STUNNED.put(entity.getUUID(), ticks - 1);
            if (entity instanceof Mob mob) {
                mob.setTarget(null);
                mob.getNavigation().stop();
            }
            Vec3 velocity = entity.getDeltaMovement();
            entity.setDeltaMovement(0.0D, velocity.y * 0.2D, 0.0D);
            entity.hurtMarked = true;
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.StartTracking e) -> {
            if (e.getTarget() instanceof ServerPlayer target && ACTIVE.contains(target.getUUID())) {
                PacketDistributor.sendToPlayer((ServerPlayer) e.getEntity(),
                        new Packets.Sync(target.getId(), true, color(target), ability(target)));
            }
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> {
            UUID id = e.getEntity().getUUID();
            ACTIVE.remove(id);
            ENERGY.remove(id);
            COLOR.remove(id);
            LAST_HIT.remove(id);
            ABILITY_COOLDOWN_UNTIL.remove(id);
            ACTIVATION_REFUND.remove(id);
            CASTING.remove(id);
            STUNNED.remove(id);
            DRILL_DASH_TICKS.remove(id);
            DRILL_DASH_DIRECTION.remove(id);
            DRILL_DASH_HITS.remove(id);
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.Clone e) -> {
            if (e.isWasDeath()) {
                // Keep all mod progression and selections when the player entity is recreated after death.
                var originalData = e.getOriginal().getPersistentData();
                var newData = e.getEntity().getPersistentData();
                for (String key : originalData.getAllKeys()) {
                    var value = originalData.get(key);
                    if (value != null) {
                        newData.put(key, value.copy());
                    }
                }
            }
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerRespawnEvent e) -> {
            ENERGY.remove(e.getEntity().getUUID());
            LAST_HIT.remove(e.getEntity().getUUID());
            turnOff((ServerPlayer) e.getEntity());
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerChangedDimensionEvent e) -> turnOff((ServerPlayer) e.getEntity()));
    }

    private static int color(ServerPlayer player) {
        return COLOR.getOrDefault(player.getUUID(), player.getPersistentData().getInt("vortexorb_color"));
    }

    private static int ability(ServerPlayer player) {
        return Math.max(ABILITY_ORB, Math.min(ABILITY_DRILL,
                player.getPersistentData().getInt("vortexorb_ability")));
    }

    private static int castTicks(ServerPlayer player) {
        return ability(player) == ABILITY_DRILL ? DRILL_CAST_TICKS : CAST_TICKS;
    }

    private static float energy(ServerPlayer player) {
        return ENERGY.getOrDefault(player.getUUID(), MasteryData.maxEnergy(player));
    }

    private static void sendSync(ServerPlayer player) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player,
                new Packets.Sync(player.getId(), ACTIVE.contains(player.getUUID()), color(player), ability(player)));
    }

    private static void turnOff(ServerPlayer player) {
        ACTIVE.remove(player.getUUID());
        sendSync(player);
    }

    private void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !player.isAlive()) return;
        UUID playerId = player.getUUID();
        Integer dashTicks = DRILL_DASH_TICKS.get(playerId);
        if (dashTicks != null) {
            Vec3 dashDirection = DRILL_DASH_DIRECTION.getOrDefault(playerId, Vec3.ZERO);
            if (dashDirection.lengthSqr() > 1.0E-6D) {
                double dashSpeed = MasteryData.drillDash(player);
                Vec3 dashVelocity = new Vec3(dashDirection.x * dashSpeed,
                        dashDirection.y * dashSpeed * 0.5D, dashDirection.z * dashSpeed);
                player.setDeltaMovement(dashVelocity);
                player.fallDistance = 0.0F;
                player.setOnGround(false);
                player.hurtMarked = true;

                var sweptArea = player.getBoundingBox().expandTowards(dashVelocity).inflate(0.4D);
                Set<UUID> hitEntities = DRILL_DASH_HITS.computeIfAbsent(playerId, ignored -> new HashSet<>());
                var targets = player.serverLevel().getEntitiesOfClass(LivingEntity.class, sweptArea,
                        entity -> entity != player && !(entity instanceof Player)
                                && entity.isAlive() && !hitEntities.contains(entity.getUUID()));
                float dashDamage = Math.max(1.0F,
                        Config.DAMAGE.get().floatValue() * MasteryData.drillDamageMultiplier(player));
                for (LivingEntity target : targets) {
                    hitEntities.add(target.getUUID());
                    target.hurt(player.damageSources().playerAttack(player), dashDamage);
                }
            }
            if (dashTicks <= 1) {
                DRILL_DASH_TICKS.remove(playerId);
                DRILL_DASH_DIRECTION.remove(playerId);
                DRILL_DASH_HITS.remove(playerId);
            } else {
                DRILL_DASH_TICKS.put(playerId, dashTicks - 1);
            }
        }
        int castDuration = castTicks(player);
        Integer castLeft = CASTING.get(playerId);
        if (castLeft != null) {
            if (!player.getMainHandItem().isEmpty()) {
                CASTING.remove(playerId);
                float refund = ACTIVATION_REFUND.getOrDefault(playerId, 0.0F);
                ENERGY.put(playerId, Math.min(MasteryData.maxEnergy(player), energy(player) + refund));
                ACTIVATION_REFUND.remove(playerId);
                PacketDistributor.sendToPlayer(player, new Packets.CastStatus(0, CAST_TICKS));
            } else if (castLeft <= 1) {
                CASTING.remove(playerId);
                ACTIVE.add(playerId);
                PacketDistributor.sendToPlayer(player, new Packets.CastStatus(0, CAST_TICKS));
                sendSync(player);
                player.serverLevel().playSound(null, player.blockPosition(),
                        SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.8F, 1.7F);
            } else {
                CASTING.put(playerId, castLeft - 1);
                if (player.tickCount % 3 == 0) {
                    double angle = player.tickCount * 0.42D;
                    double radius = 0.65D;
                    double px = player.getX() + Math.cos(angle) * radius;
                    double pz = player.getZ() + Math.sin(angle) * radius;
                    player.serverLevel().sendParticles(ParticleTypes.END_ROD,
                            px, player.getY() + 1.0D + (castDuration - castLeft) * 0.012D, pz,
                            2, 0.025, 0.04, 0.025, 0.015);
                }
                if (player.tickCount % 2 == 0) {
                    PacketDistributor.sendToPlayer(player, new Packets.CastStatus(castLeft - 1, castDuration));
                }
            }
        }
        boolean active = ACTIVE.contains(playerId);
        boolean holdingMainHandItem = !player.getMainHandItem().isEmpty();
        if (active && holdingMainHandItem) {
            float refund = ACTIVATION_REFUND.getOrDefault(playerId, 0.0F);
            ENERGY.put(playerId, Math.min(MAX_ENERGY, energy(player) + refund));
            ACTIVATION_REFUND.remove(playerId);
            turnOff(player);
            active = false;
        }
        boolean casting = CASTING.containsKey(playerId);
        float energyChange = active
                ? -Config.DRAIN.get() * MasteryData.drain(player) / 20.0F
                : (casting ? 0.0F : MasteryData.regen(player) / 20.0F);
        float value = Math.max(0, Math.min(MasteryData.maxEnergy(player), energy(player) + energyChange));
        ENERGY.put(player.getUUID(), value);
        if (active && value <= 0) turnOff(player);
        if (active) {
            if (ability(player) == ABILITY_DRILL && player.tickCount % 2 == 0) {
                double angle = player.tickCount * 0.8D;
                double x = player.getX() + Math.cos(angle) * 0.45D;
                double z = player.getZ() + Math.sin(angle) * 0.45D;
                player.serverLevel().sendParticles(ParticleTypes.ELECTRIC_SPARK,
                        x, player.getY() + 1.0D, z, 5, 0.12D, 0.18D, 0.12D, 0.08D);
            }
            if (player.tickCount % 8 == 0) {
                player.serverLevel().sendParticles(ParticleTypes.END_ROD,
                        player.getX(), player.getY() + 1.0, player.getZ(), 2, 0.35, 0.4, 0.35, 0.01);
            }
            if (ability(player) == ABILITY_ORB && Config.PULL.get() && player.tickCount % 10 == 0) pullNearby(player);
        }
        if (player.tickCount % 4 == 0) {
            PacketDistributor.sendToPlayer(player, new Packets.Status(value, color(player), ability(player), MasteryData.maxEnergy(player)));
            long cooldownLeft = Math.max(0L, ABILITY_COOLDOWN_UNTIL.getOrDefault(playerId, 0L) - player.level().getGameTime());
            int cooldownTotal = ability(player) == ABILITY_DRILL ? DRILL_COOLDOWN_TICKS : ORB_COOLDOWN_TICKS;
            PacketDistributor.sendToPlayer(player, new Packets.CooldownStatus((int) cooldownLeft, cooldownTotal));
        }
    }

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
            mob.addDeltaMovement(new Vec3(dx / dist * strength, 0.02, dz / dist * strength));
            mob.hurtMarked = true;
        }
    }

    private static void startDrillDash(ServerPlayer player, Vec3 direction) {
        Vec3 dash = direction.lengthSqr() > 1.0E-6D ? direction.normalize() : player.getLookAngle().normalize();
        double speed = MasteryData.drillDash(player);
        player.setDeltaMovement(dash.x * speed, dash.y * speed * 0.5D, dash.z * speed);
        player.fallDistance = 0.0F;
        player.setOnGround(false);
        player.hurtMarked = true;
        UUID playerId = player.getUUID();
        DRILL_DASH_TICKS.put(playerId, 8);
        DRILL_DASH_DIRECTION.put(playerId, dash);
        DRILL_DASH_HITS.put(playerId, new HashSet<>());
    }

    private void onHit(LivingIncomingDamageEvent event) {
        if (event.getEntity() instanceof ServerPlayer damagedPlayer
                && DRILL_DASH_TICKS.getOrDefault(damagedPlayer.getUUID(), 0) > 0) {
            event.setAmount(event.getAmount() * 0.8F);
        }
        if (!event.getSource().is(DamageTypes.PLAYER_ATTACK)
                || !(event.getSource().getDirectEntity() instanceof ServerPlayer player)
                || !ACTIVE.contains(player.getUUID())) return;

        // Never allow an orb attack to trigger while the main hand holds an item.
        if (!player.getMainHandItem().isEmpty()) {
            ACTIVATION_REFUND.remove(player.getUUID());
            turnOff(player);
            return;
        }

        long now = player.level().getGameTime();
        long lastHit = LAST_HIT.getOrDefault(player.getUUID(), Long.MIN_VALUE);
        if (lastHit != Long.MIN_VALUE && now - lastHit < Config.COOLDOWN_TICKS.get()) {
            return;
        }
        LAST_HIT.put(player.getUUID(), now);

        // Start the selected ability's cooldown when its effect is successfully triggered.
        int cooldown = ability(player) == ABILITY_DRILL ? DRILL_COOLDOWN_TICKS : ORB_COOLDOWN_TICKS;
        ABILITY_COOLDOWN_UNTIL.put(player.getUUID(), now + cooldown);

        // The orb is consumed by the first successful hit; activation is not refunded.
        ACTIVATION_REFUND.remove(player.getUUID());
        turnOff(player);

        // A falling smash launches the attacker upward, similar to a mace smash.
        boolean fallingSmash = player.fallDistance > 1.5F && player.getDeltaMovement().y < 0.0D;
        if (fallingSmash) {
            double launch = 0.85D + Math.min(player.fallDistance * 0.04D, 0.75D);
            player.setDeltaMovement(player.getDeltaMovement().x, launch, player.getDeltaMovement().z);
            player.fallDistance = 0.0F;
            player.setOnGround(false);
            player.hurtMarked = true;
        }

        LivingEntity target = event.getEntity();
        if (fallingSmash) target.getPersistentData().putString("vortexorb_skyfall_owner", player.getUUID().toString());
        float damage = Config.DAMAGE.get().floatValue() + MasteryData.rank(player, 0) * 10.0F;
        float explosionDamage = Config.EXPLOSION_DAMAGE.get().floatValue();

        if (ability(player) == ABILITY_DRILL) {
            event.setAmount(Math.max(1.0F, damage * MasteryData.drillDamageMultiplier(player)));
            ACTIVATION_REFUND.remove(player.getUUID());
            turnOff(player);

            Vec3 dash = target.position().subtract(player.position()).normalize();
            startDrillDash(player, dash);
            DRILL_DASH_HITS.computeIfAbsent(player.getUUID(), ignored -> new HashSet<>()).add(target.getUUID());

            if (!(target instanceof Player)) {
                STUNNED.put(target.getUUID(), MasteryData.drillStun(player));
                target.setDeltaMovement(Vec3.ZERO);
                target.hurtMarked = true;
            }
            var level = player.serverLevel();
            double cx = target.getX();
            double cy = target.getY() + target.getBbHeight() * 0.5D;
            double cz = target.getZ();
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, cx, cy, cz, 55, 0.55D, 0.65D, 0.55D, 0.22D);
            level.sendParticles(ParticleTypes.END_ROD, cx, cy, cz, 22, 0.35D, 0.45D, 0.35D, 0.12D);
            level.playSound(null, target.blockPosition(), SoundEvents.TRIDENT_HIT, SoundSource.PLAYERS, 1.0F, 1.35F);
            return;
        }
        // The directly hit target receives the normal hit event exactly once.
        event.setAmount(damage);

        // The blast deals an additional hit to the directly struck target.
        if (explosionDamage > 0.0F) {
            target.hurt(player.damageSources().indirectMagic(player, player), explosionDamage);
        }

        double radius = Config.RADIUS.get() + MasteryData.rank(player, 1);
        var around = player.serverLevel().getEntitiesOfClass(LivingEntity.class,
                target.getBoundingBox().inflate(radius),
                e -> e != player && e != target && e.isAlive()
                        && e.distanceTo(target) <= radius);

        // Splash damage affects every living entity in range, including other players,
        // while explicitly excluding the player who triggered the orb.
        for (LivingEntity other : around) {
            other.hurt(player.damageSources().indirectMagic(player, player), explosionDamage);
            double dx = other.getX() - target.getX();
            double dz = other.getZ() - target.getZ();
            other.knockback(1.8, -dx, -dz);
            other.hurtMarked = true;
        }
        target.knockback(MasteryData.orbKnockback(player), player.getX() - target.getX(), player.getZ() - target.getZ());

        // A compact vortex burst: central flash, expanding dust ring and three
        // spiralling streams of energy around the impact point.
        double cx = target.getX();
        double cy = target.getY() + target.getBbHeight() * 0.5;
        double cz = target.getZ();
        var level = player.serverLevel();
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, cx, cy, cz, 1, 0, 0, 0, 0);
        level.sendParticles(ParticleTypes.CLOUD, cx, cy, cz, 90, 0.65, 0.45, 0.65, 0.22);
        level.sendParticles(ParticleTypes.CRIT, cx, cy, cz, 55, 0.8, 0.7, 0.8, 0.28);
        level.sendParticles(ParticleTypes.END_ROD, cx, cy, cz, 35, 0.55, 0.65, 0.55, 0.12);

        for (int arm = 0; arm < 3; arm++) {
            for (int step = 0; step < 18; step++) {
                double t = step / 17.0;
                double angle = t * Math.PI * 4.0 + arm * (Math.PI * 2.0 / 3.0);
                double ring = 0.35 + t * radius * 0.72;
                double px = cx + Math.cos(angle) * ring;
                double pz = cz + Math.sin(angle) * ring;
                double py = cy + Math.sin(angle * 1.5 + arm) * (0.25 + t * 0.65);
                level.sendParticles(ParticleTypes.END_ROD, px, py, pz, 1, 0.015, 0.025, 0.015, 0.015);
                if (step % 3 == 0) {
                    level.sendParticles(ParticleTypes.CLOUD, px, py, pz, 1, 0.04, 0.025, 0.04, 0.025);
                }
            }
        }

        level.playSound(null, target.blockPosition(),
                SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 1.25F, 0.75F);
        level.playSound(null, target.blockPosition(),
                SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 0.8F, 0.65F);
    }

    private void registerCommands(RegisterCommandsEvent event) {
        java.util.function.Predicate<net.minecraft.commands.CommandSourceStack> allowed = source ->
                source.hasPermission(2) || (source.getEntity() instanceof ServerPlayer p && p.getAbilities().instabuild);
        event.getDispatcher().register(Commands.literal("level").requires(allowed)
                .then(Commands.literal("add").then(Commands.argument("amount", IntegerArgumentType.integer(1, 100))
                        .executes(ctx -> {
                            ServerPlayer player = ctx.getSource().getPlayerOrException();
                            int before = MasteryData.level(player);
                            MasteryData.addLevels(player, IntegerArgumentType.getInteger(ctx, "amount"));
                            int after = MasteryData.level(player);
                            ctx.getSource().sendSuccess(() -> Component.literal("Уровень персонажа: " + before + " → " + after + "/5"), true);
                            return after - before;
                        }))));
        event.getDispatcher().register(Commands.literal("mastery").requires(allowed)
                .then(Commands.literal("add").then(Commands.argument("amount", IntegerArgumentType.integer(1, 100000))
                        .executes(ctx -> {
                            ServerPlayer player = ctx.getSource().getPlayerOrException();
                            int before = MasteryData.points(player);
                            MasteryData.addPoints(player, IntegerArgumentType.getInteger(ctx, "amount"));
                            int gained = MasteryData.points(player) - before;
                            ctx.getSource().sendSuccess(() -> Component.literal("Добавлено очков мастерства: " + gained
                                    + ". Всего: " + MasteryData.points(player)), true);
                            return gained;
                        }))));
    }

    private void onDeath(LivingDeathEvent event) {
        if (event.getEntity().getMaxHealth() >= 100.0F
                && event.getSource().getEntity() instanceof ServerPlayer bossKiller) {
            MasteryData.addPoints(bossKiller, 1);
            bossKiller.displayClientMessage(Component.literal("Победа над сильным противником! +1 очко мастерства"), false);
        }
        String owner = event.getEntity().getPersistentData().getString("vortexorb_skyfall_owner");
        if (!owner.isEmpty() && event.getEntity().level() instanceof net.minecraft.server.level.ServerLevel level) {
            try {
                ServerPlayer player = level.getServer().getPlayerList().getPlayer(UUID.fromString(owner));
                if (player != null) {
                    int progress = player.getPersistentData().getInt("vortexorb_skyfall_kills") + 1;
                    if (progress >= 10) {
                        MasteryData.addPoints(player, 1);
                        player.getPersistentData().putInt("vortexorb_skyfall_kills", 0);
                        player.displayClientMessage(Component.literal("Задание выполнено: 10 убийств с высоты! +1 очко мастерства"), false);
                    } else {
                        player.getPersistentData().putInt("vortexorb_skyfall_kills", progress);
                        player.displayClientMessage(Component.literal("Задание «Удар с высоты»: " + progress + "/10"), true);
                    }
                }
            } catch (IllegalArgumentException ignored) { }
        }
    }

    private void sendMastery(ServerPlayer player) {
        int[] ranks = new int[9];
        for (int i = 0; i < ranks.length; i++) ranks[i] = MasteryData.rank(player, i);
        PacketDistributor.sendToPlayer(player, new Packets.SyncMastery(
                MasteryData.level(player), MasteryData.points(player), ranks));
    }

    private void registerPackets(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("4");
        registrar.playToServer(Packets.RequestMastery.TYPE, Packets.RequestMastery.CODEC,
                (packet, context) -> sendMastery((ServerPlayer) context.player()));
        registrar.playToServer(Packets.BuyMastery.TYPE, Packets.BuyMastery.CODEC, (packet, context) -> {
            ServerPlayer player = (ServerPlayer) context.player();
            boolean bought = MasteryData.buy(player, packet.skill());
            player.displayClientMessage(Component.literal(bought ? "Навык открыт!" : "Недостаточно очков или уровня."), true);
            sendMastery(player);
        });
        registrar.playToClient(Packets.SyncMastery.TYPE, Packets.SyncMastery.CODEC,
                (packet, context) -> { if (FMLEnvironment.dist == Dist.CLIENT)
                    ClientScreenHelper.syncMastery(packet.level(), packet.points(), packet.ranks()); });
        registrar.playToClient(Packets.OpenAbilityScreen.TYPE, Packets.OpenAbilityScreen.CODEC,
                (packet, context) -> { if (FMLEnvironment.dist == Dist.CLIENT) ClientScreenHelper.openAbilityScreen(); });
        registrar.playToServer(Packets.SelectAbility.TYPE, Packets.SelectAbility.CODEC, (packet, context) -> {
            ServerPlayer player = (ServerPlayer) context.player();
            int selected = Math.max(ABILITY_ORB, Math.min(ABILITY_DRILL, packet.ability()));
            player.getPersistentData().putInt("vortexorb_ability", selected);
            player.getPersistentData().putBoolean("vortexorb_ability_chosen", true);
            turnOff(player);
            player.displayClientMessage(Component.translatable(selected == ABILITY_DRILL
                    ? "ability.vortexorb.bur" : "ability.vortexorb.orb"), true);
            sendSync(player);
            PacketDistributor.sendToPlayer(player, new Packets.Status(energy(player), color(player), selected, MasteryData.maxEnergy(player)));
        });
        registrar.playToClient(Packets.OpenColorScreen.TYPE, Packets.OpenColorScreen.CODEC,
                (packet, context) -> { if (FMLEnvironment.dist == Dist.CLIENT) ClientScreenHelper.openColorScreen(); });
        registrar.playToServer(Packets.DrillDash.TYPE, Packets.DrillDash.CODEC, (packet, context) -> {
            ServerPlayer player = (ServerPlayer) context.player();
            UUID id = player.getUUID();
            if (!ACTIVE.contains(id) || ability(player) != ABILITY_DRILL) return;
            long now = player.level().getGameTime();
            if (now < ABILITY_COOLDOWN_UNTIL.getOrDefault(id, 0L)) return;
            ACTIVATION_REFUND.remove(id);
            ABILITY_COOLDOWN_UNTIL.put(id, now + DRILL_COOLDOWN_TICKS);
            turnOff(player);
            startDrillDash(player, player.getLookAngle());
        });
        registrar.playToClient(Packets.CooldownStatus.TYPE, Packets.CooldownStatus.CODEC, (packet, context) -> {
            if (FMLEnvironment.dist == Dist.CLIENT) {
                VortexOrbClient.syncCooldownStatus(packet.ticksLeft(), packet.totalTicks());
            }
        });
        registrar.playToServer(Packets.ToggleOrb.TYPE, Packets.ToggleOrb.CODEC, (packet, context) -> {
            ServerPlayer player = (ServerPlayer) context.player();
            UUID id = player.getUUID();
            if (CASTING.containsKey(id)) {
                CASTING.remove(id);
                float refund = ACTIVATION_REFUND.getOrDefault(id, 0.0F);
                ENERGY.put(id, Math.min(MAX_ENERGY, energy(player) + refund));
                ACTIVATION_REFUND.remove(id);
                PacketDistributor.sendToPlayer(player, new Packets.CastStatus(0, CAST_TICKS));
                player.serverLevel().playSound(null, player.blockPosition(),
                        SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 0.5F, 1.3F);
            } else if (ACTIVE.remove(id)) {
                float refund = ACTIVATION_REFUND.getOrDefault(id, 0.0F);
                ENERGY.put(id, Math.min(MAX_ENERGY, energy(player) + refund));
                ACTIVATION_REFUND.remove(id);
                player.serverLevel().playSound(null, player.blockPosition(),
                        SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 0.5F, 1.3F);
            } else if (!player.getMainHandItem().isEmpty()) {
                player.displayClientMessage(Component.translatable("vortexorb.palette_hands"), true);
            } else if (player.level().getGameTime() < ABILITY_COOLDOWN_UNTIL.getOrDefault(id, 0L)) {
                long remaining = ABILITY_COOLDOWN_UNTIL.get(id) - player.level().getGameTime();
                player.displayClientMessage(Component.literal(String.format(java.util.Locale.ROOT,
                        "Способность перезаряжается: %.1f сек.", remaining / 20.0D)), true);
            } else if (energy(player) >= Config.HIT_COST.get()) {
                float activationCost = Config.HIT_COST.get().floatValue();
                ENERGY.put(id, Math.max(0.0F, energy(player) - activationCost));
                ACTIVATION_REFUND.put(id, activationCost);
                int duration = castTicks(player);
                CASTING.put(id, duration);
                PacketDistributor.sendToPlayer(player, new Packets.CastStatus(duration, duration));
                player.serverLevel().playSound(null, player.blockPosition(),
                        SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.5F, 1.3F);
            } else {
                player.displayClientMessage(Component.translatable("vortexorb.no_energy"), true);
            }
            sendSync(player);
        });
        registrar.playToServer(Packets.SelectColor.TYPE, Packets.SelectColor.CODEC, (packet, context) -> {
            ServerPlayer player = (ServerPlayer) context.player();
            int selected = Math.max(0, Math.min(COLORS - 1, packet.color()));
            COLOR.put(player.getUUID(), selected);
            player.getPersistentData().putInt("vortexorb_color", selected);
            player.displayClientMessage(Component.translatable("vortexorb.color." + selected), true);
            player.serverLevel().playSound(null, player.blockPosition(),
                    SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.5F, 1.5F);
            sendSync(player);
        });
        registrar.playToClient(Packets.Sync.TYPE, Packets.Sync.CODEC, (packet, context) -> {
            if (packet.on()) {
                VISIBLE.put(packet.entityId(), packet.color());
                VISIBLE_ABILITY.put(packet.entityId(), packet.ability());
            } else {
                VISIBLE.remove(packet.entityId());
                VISIBLE_ABILITY.remove(packet.entityId());
            }
        });
        registrar.playToClient(Packets.Status.TYPE, Packets.Status.CODEC, (packet, context) -> {
            clientEnergy = packet.energy();
            clientMaxEnergy = packet.maxEnergy();
            clientColor = packet.color();
            clientAbility = packet.ability();
        });
        registrar.playToClient(Packets.CastStatus.TYPE, Packets.CastStatus.CODEC, (packet, context) -> {
            if (FMLEnvironment.dist == Dist.CLIENT) {
                VortexOrbClient.syncCastStatus(packet.ticksLeft(), packet.totalTicks());
            }
        });
    }
}
