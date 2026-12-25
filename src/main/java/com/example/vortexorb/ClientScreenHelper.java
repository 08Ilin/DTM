package com.example.vortexorb;

import net.minecraft.client.Minecraft;

/** Client-only entry point used by the common payload registration. */
public final class ClientScreenHelper {
    private ClientScreenHelper() {}

    public static void openColorScreen() {
        Minecraft.getInstance().setScreen(new ColorSelectScreen());
    }
}
