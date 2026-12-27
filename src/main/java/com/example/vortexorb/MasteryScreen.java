package com.example.vortexorb;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

public class MasteryScreen extends Screen {
    private int level = 1;
    private int points = 0;
    private final int[] ranks = new int[9];
    private static final String[] NAMES = {
            "Сила сферы", "Радиус вихря", "Отталкивание",
            "Урон бура", "Длительность оглушения", "Сила рывка",
            "Максимум энергии", "Регенерация", "Экономия энергии"
    };
    private static final String[] DETAILS = {
            "+10 урона", "+1 блок радиуса", "+0.5 силы",
            "+10% урона", "+10 тиков", "+0.3 к рывку",
            "+20 энергии", "+2 энергии/сек", "−10% расхода"
    };

    public MasteryScreen() {
        super(Component.literal("Дерево мастерства"));
    }

    public void setData(int playerLevel, int masteryPoints, int[] values) {
        level = playerLevel;
        points = masteryPoints;
        System.arraycopy(values, 0, ranks, 0, Math.min(values.length, ranks.length));
    }

    @Override
    protected void init() {
        PacketDistributor.sendToServer(new Packets.RequestMastery());
        int left = width / 2 - 190;
        int top = height / 2 - 72;
        int colWidth = 122;
        for (int i = 0; i < 9; i++) {
            final int skill = i;
            int col = i / 3;
            int row = i % 3;
            int x = left + col * (colWidth + 8);
            int y = top + row * 47;
            addRenderableWidget(Button.builder(Component.literal(buttonLabel(i)), b ->
                    PacketDistributor.sendToServer(new Packets.BuyMastery(skill)))
                    .bounds(x, y, colWidth, 36).build());
        }
    }

    private String buttonLabel(int i) {
        if (ranks[i] > 0) return NAMES[i] + " ✓";
        if (level < i % 3 + 1) return NAMES[i] + " (ур. " + (i % 3 + 1) + ")";
        return NAMES[i] + " — 1 очко";
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g, mouseX, mouseY, partialTick);
        g.drawCenteredString(font, title, width / 2, height / 2 - 105, 0xFFFFFF);
        g.drawCenteredString(font, "Уровень " + level + "/" + MasteryData.MAX_LEVEL
                + "     Свободные очки: " + points, width / 2, height / 2 - 89, 0xFFE6C86E);
        int left = width / 2 - 190;
        int top = height / 2 - 24;
        for (int col = 0; col < 3; col++) {
            String heading = col == 0 ? "Вихревая сфера" : col == 1 ? "Энергобур" : "Энергия";
            g.drawCenteredString(font, heading, left + col * 130 + 61, top - 10, 0xFF75D9F2);
            for (int row = 0; row < 3; row++) {
                int i = col * 3 + row;
                g.drawCenteredString(font, DETAILS[i], left + col * 130 + 61, top + row * 47 + 29, 0xFFB7C5D6);
            }
        }
        super.render(g, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
