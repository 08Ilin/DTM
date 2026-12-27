package com.example.vortexorb;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

public class AbilitySelectScreen extends Screen {
    public AbilitySelectScreen() {
        super(Component.translatable("screen.vortexorb.abilities.title"));
    }

    @Override
    protected void init() {
        super.init();
        int left = width / 2 - 105;
        int top = height / 2 - 30;
        addRenderableWidget(Button.builder(Component.translatable("ability.vortexorb.orb"), b -> select(0))
                .bounds(left, top, 210, 24).build());
        addRenderableWidget(Button.builder(Component.translatable("ability.vortexorb.bur"), b -> select(1))
                .bounds(left, top + 32, 210, 24).build());
    }

    private void select(int ability) {
        PacketDistributor.sendToServer(new Packets.SelectAbility(ability));
        Minecraft.getInstance().setScreen(null);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(font, title, width / 2, height / 2 - 58, 0xFFFFFF);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
