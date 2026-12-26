package com.example.vortexorb;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

public class ColorSelectScreen extends Screen {
    public ColorSelectScreen() {
        super(Component.translatable(VortexOrb.clientAbility == VortexOrb.ABILITY_DRILL
                ? "screen.vortexorb.palette.drill" : "screen.vortexorb.palette.orb"));
    }

    @Override
    protected void init() {
        super.init();
        int left = this.width / 2 - 195;
        int top = this.height / 2 - 84;

        for (int i = 0; i < VortexOrb.COLORS; i++) {
            final int color = i;
            int column = i % 3;
            int row = i / 3;
            Component label = Component.literal("● ").withStyle(style -> style.withColor(OrbRenderer.argb(color)))
                    .append(Component.translatable("vortexorb.color." + i));
            if (i == VortexOrb.clientColor) {
                label = Component.literal("✓ ").append(label);
            }
            this.addRenderableWidget(Button.builder(label, button -> {
                PacketDistributor.sendToServer(new Packets.SelectColor(color));
                Minecraft.getInstance().setScreen(null);
            }).bounds(left + column * 130, top + row * 24, 124, 20).build());
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(this.font, this.title, this.width / 2, this.height / 2 - 88, 0xFFFFFF);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
