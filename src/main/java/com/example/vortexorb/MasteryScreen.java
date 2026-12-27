package com.example.vortexorb;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

public class MasteryScreen extends Screen {
    private static final int[] ORB_SKILLS = {0, 1, 2, 6, 7, 8};
    private static final int[] DRILL_SKILLS = {3, 4, 5, 6, 7, 8};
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

    private int level = 1;
    private int points;
    private final int[] ranks = new int[9];
    private final Button[] skillButtons = new Button[6];
    private final int ability = VortexOrb.clientAbility;

    public MasteryScreen() {
        super(Component.literal("Мастерство"));
    }

    public void setData(int playerLevel, int masteryPoints, int[] values) {
        level = playerLevel;
        points = masteryPoints;
        System.arraycopy(values, 0, ranks, 0, Math.min(values.length, ranks.length));
        for (int i = 0; i < skillButtons.length; i++) {
            if (skillButtons[i] != null) {
                int skill = visibleSkills()[i];
                skillButtons[i].setMessage(Component.literal(buttonLabel(skill)));
                skillButtons[i].active = ranks[skill] < MasteryData.MAX_RANK
                        && level >= ranks[skill] + 1 && points > 0;
            }
        }
    }

    private int[] visibleSkills() {
        return ability == VortexOrb.ABILITY_DRILL ? DRILL_SKILLS : ORB_SKILLS;
    }

    @Override
    protected void init() {
        PacketDistributor.sendToServer(new Packets.RequestMastery());
        int panelWidth = 356;
        int left = (width - panelWidth) / 2;
        int top = Math.max(38, (height - 220) / 2);
        for (int i = 0; i < 6; i++) {
            final int slot = i;
            int skill = visibleSkills()[i];
            int col = i % 2;
            int row = i / 2;
            int x = left + 14 + col * 170;
            int y = top + 66 + row * 48;
            Button button = Button.builder(Component.literal(buttonLabel(skill)), b ->
                    PacketDistributor.sendToServer(new Packets.BuyMastery(visibleSkills()[slot])))
                    .bounds(x, y, 158, 38).build();
            button.active = ranks[skill] < MasteryData.MAX_RANK
                    && level >= ranks[skill] + 1 && points > 0;
            skillButtons[i] = addRenderableWidget(button);
        }
    }

    private String buttonLabel(int skill) {
        return NAMES[skill] + "  " + ranks[skill] + "/5";
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        // Draw a clean, opaque backdrop instead of Minecraft's blurred screen background.
        g.fill(0, 0, width, height, 0xE6000000);
        int panelWidth = 356;
        int panelHeight = 220;
        int left = (width - panelWidth) / 2;
        int top = Math.max(38, (height - panelHeight) / 2);
        int accent = OrbRenderer.argb(VortexOrb.clientColor);

        g.fill(left - 2, top - 2, left + panelWidth + 2, top + panelHeight + 2, 0x99070D18);
        g.fill(left, top, left + panelWidth, top + panelHeight, 0xFF111C2B);
        g.fill(left + 8, top + 8, left + panelWidth - 8, top + 9, 0x553D536B);
        g.fill(left + 12, top + 12, left + 15, top + 40, accent);
        g.drawString(font, "✦ МАСТЕРСТВО", left + 23, top + 15, 0xFFE2EDF8, false);

        String abilityName = ability == VortexOrb.ABILITY_DRILL ? "ЭНЕРГОБУР" : "ВИХРЕВАЯ СФЕРА";
        g.drawString(font, abilityName, left + 14, top + 43, 0xFF75D9F2, false);
        String status = "УРОВЕНЬ " + level + "/5     ОЧКИ " + points;
        g.drawString(font, status, left + panelWidth - 14 - font.width(status), top + 15, 0xFFE6C86E, false);

        for (int i = 0; i < 6; i++) {
            int skill = visibleSkills()[i];
            int col = i % 2;
            int row = i / 2;
            int x = left + 14 + col * 170;
            int y = top + 66 + row * 48;
            g.drawString(font, DETAILS[skill], x + 3, y + 39, 0xFFB7C5D6, false);
            int barX = x + 110;
            int barY = y + 42;
            for (int segment = 0; segment < MasteryData.MAX_RANK; segment++) {
                int sx = barX + segment * 9;
                g.fill(sx, barY, sx + 7, barY + 3, segment < ranks[skill] ? accent : 0xFF263548);
            }
        }
        super.render(g, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
