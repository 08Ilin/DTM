package com.example.vortexorb;

import net.minecraft.client.Minecraft;

/** Client-only entry point used by the common payload registration. */
public final class ClientScreenHelper {
    private ClientScreenHelper() {}

    public static void openAbilityScreen() {
        Minecraft.getInstance().setScreen(new AbilitySelectScreen());
    }

    public static void openMasteryScreen() { Minecraft.getInstance().setScreen(new MasteryScreen()); }
    public static void syncMastery(int level, int points, int[] ranks) {
        if (Minecraft.getInstance().screen instanceof MasteryScreen screen) screen.setData(level, points, ranks);
    }
    public static void openColorScreen() {
        Minecraft.getInstance().setScreen(new ColorSelectScreen());
    }
}
