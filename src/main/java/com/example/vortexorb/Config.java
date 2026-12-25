package com.example.vortexorb;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Настройки баланса мода. Создаётся server-config файл в папке config/. */
public final class Config {
    public static final ModConfigSpec SPEC;

    public static final ModConfigSpec.IntValue DAMAGE;
    public static final ModConfigSpec.DoubleValue RADIUS;
    public static final ModConfigSpec.IntValue HIT_COST;
    public static final ModConfigSpec.IntValue DRAIN;
    public static final ModConfigSpec.IntValue REGEN;
    public static final ModConfigSpec.IntValue COOLDOWN_TICKS;
    public static final ModConfigSpec.BooleanValue PULL;
    public static final ModConfigSpec.DoubleValue PULL_STRENGTH;
    public static final ModConfigSpec.BooleanValue COLOR_EFFECTS;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();

        b.push("orb");
        DAMAGE = b.comment("Урон по основной цели")
                .defineInRange("damage", 200, 1, 1000000);
        RADIUS = b.comment("Радиус вихря (урон по площади и притяжение), блоков")
                .defineInRange("radius", 6.0D, 1.0D, 64.0D);
        HIT_COST = b.comment("Расход энергии на удар сферой")
                .defineInRange("hitCost", 30, 0, 100);
        DRAIN = b.comment("Расход энергии в секунду, пока сфера активна")
                .defineInRange("drainPerSecond", 5, 0, 100);
        REGEN = b.comment("Восстановление энергии в секунду")
                .defineInRange("regenPerSecond", 10, 0, 100);
        COOLDOWN_TICKS = b.comment("Перезарядка между ударами сферой в тиках (20 = 1 секунда).\n"
                        + "Пока идёт перезарядка, удар остаётся обычным ударом кулаком.")
                .defineInRange("cooldownTicks", 30, 0, 2400);
        PULL = b.comment("Вихрь втягивает мобов к игроку, пока сфера активна")
                .define("pull", true);
        PULL_STRENGTH = b.comment("Сила притяжения мобов (0.01 - слабо, 0.1 - сильно)")
                .defineInRange("pullStrength", 0.02D, 0.0D, 0.2D);
        COLOR_EFFECTS = b.comment("Цвет сферы даёт дополнительный эффект на цель:\n"
                        + "голубой - без эффекта, тёмно-синий - замедление, фиолетовый - подброс,\n"
                        + "красный - поджог, жёлтый - свечение, белый - сильный отброс")
                .define("colorEffects", true);
        b.pop();

        SPEC = b.build();
    }

    private Config() {}
}
