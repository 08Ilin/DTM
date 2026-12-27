package com.example.vortexorb;

import net.minecraft.server.level.ServerPlayer;

public final class MasteryData {
    public static final int MAX_LEVEL = 5;
    public static final int MAX_RANK = 5;
    public static final String LEVEL = "vortexorb_level";
    public static final String POINTS = "vortexorb_mastery_points";
    private static final String RANKS = "vortexorb_mastery_";

    private MasteryData() {}

    public static int level(ServerPlayer player) {
        int value = player.getPersistentData().getInt(LEVEL);
        if (value <= 0) {
            player.getPersistentData().putInt(LEVEL, 1);
            return 1;
        }
        return Math.min(MAX_LEVEL, value);
    }

    public static int points(ServerPlayer player) {
        return Math.max(0, player.getPersistentData().getInt(POINTS));
    }

    public static int rank(ServerPlayer player, int skill) {
        if (skill < 0 || skill >= 9) return 0;
        return Math.max(0, Math.min(MAX_RANK, player.getPersistentData().getInt(RANKS + skill)));
    }

    public static boolean buy(ServerPlayer player, int skill) {
        if (skill < 0 || skill >= 9 || rank(player, skill) >= MAX_RANK || points(player) < 1) return false;
        int nextRank = rank(player, skill) + 1;
        if (level(player) < nextRank) return false;
        player.getPersistentData().putInt(POINTS, points(player) - 1);
        player.getPersistentData().putInt(RANKS + skill, nextRank);
        return true;
    }

    public static void addPoints(ServerPlayer player, int amount) {
        if (amount > 0) player.getPersistentData().putInt(POINTS,
                Math.min(1000000, points(player) + amount));
    }

    public static void addLevels(ServerPlayer player, int amount) {
        if (amount > 0) player.getPersistentData().putInt(LEVEL,
                Math.min(MAX_LEVEL, level(player) + amount));
    }

    public static float orbDamage(ServerPlayer p) { return 70.0F + rank(p, 0) * 10.0F; }
    public static double orbRadius(ServerPlayer p) { return 6.0D + rank(p, 1); }
    public static double orbKnockback(ServerPlayer p) { return 2.0D + rank(p, 2) * 0.5D; }
    public static float drillDamageMultiplier(ServerPlayer p) { return 0.65F + rank(p, 3) * 0.10F; }
    public static int drillStun(ServerPlayer p) { return 40 + rank(p, 4) * 10; }
    public static double drillDash(ServerPlayer p) { return 2.35D + rank(p, 5) * 0.3D; }
    public static float maxEnergy(ServerPlayer p) { return 100.0F + rank(p, 6) * 20.0F; }
    public static float regen(ServerPlayer p) { return 10.0F + rank(p, 7) * 2.0F; }
    public static float drain(ServerPlayer p) { return Math.max(0.1F, 1.0F - rank(p, 8) * 0.1F); }
}
