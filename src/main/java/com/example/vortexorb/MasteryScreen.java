package com.example.vortexorb;

import net.minecraft.client.gui.GuiGraphics;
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

    private static final int PANEL_WIDTH = 430;
    private static final int PANEL_HEIGHT = 226;
    private static final int TILE_WIDTH = 190;
    private static final int TILE_HEIGHT = 42;
    private static final int TILE_GAP_X = 12;
    private static final int TILE_GAP_Y = 8;

    private int level = 1;
    private int points;
    private final int[] ranks = new int[9];
    private final int ability = VortexOrb.clientAbility;

    public MasteryScreen() {
        super(Component.literal("Мастерство"));
    }

    private int[] visibleSkills() {
        return ability == VortexOrb.ABILITY_DRILL ? DRILL_SKILLS : ORB_SKILLS;
    }

    public void setData(int playerLevel, int masteryPoints, int[] values) {
        level = playerLevel;
        points = masteryPoints;
        System.arraycopy(values, 0, ranks, 0, Math.min(values.length, ranks.length));
    }

    // Explicitly disable every vanilla screen-background path. The mastery UI
    // draws its own opaque background in render(), so no blur pass is needed.
    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        // Intentionally empty.
    }

    @Override
    protected void renderBlurredBackground(float partialTick) {
        // Intentionally empty.
    }

    @Override
    public void renderTransparentBackground(GuiGraphics g) {
        // Intentionally empty.
    }

    @Override
    protected void init() {
        // Request the latest server-side mastery state. The screen itself is drawn
        // without Minecraft's blurred background or the default gray button widgets.
        PacketDistributor.sendToServer(new Packets.RequestMastery());
    }

    private int panelLeft() {
        return (width - PANEL_WIDTH) / 2;
    }

    private int panelTop() {
        return (height - PANEL_HEIGHT) / 2;
    }

    private int tileX(int slot) {
        return panelLeft() + 12 + (slot % 2) * (TILE_WIDTH + TILE_GAP_X);
    }

    private int tileY(int slot) {
        return panelTop() + 66 + (slot / 2) * (TILE_HEIGHT + TILE_GAP_Y);
    }

    private int plusX(int slot) {
        return tileX(slot) + TILE_WIDTH - 24;
    }

    private int plusY(int slot) {
        return tileY(slot) + 12;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            for (int slot = 0; slot < 6; slot++) {
                int x = plusX(slot);
                int y = plusY(slot);
                if (mouseX >= x && mouseX < x + 22 && mouseY >= y && mouseY < y + 22) {
                    int skill = visibleSkills()[slot];
                    if (ranks[skill] < MasteryData.MAX_RANK
                            && level >= ranks[skill] + 1 && points > 0) {
                        PacketDistributor.sendToServer(new Packets.BuyMastery(skill));
                    }
                    return true;
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private String fitText(String value, int maxWidth) {
        String result = value;
        while (!result.isEmpty() && font.width(result) > maxWidth) {
            result = result.substring(0, result.length() - 1);
        }
        return result;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        // Fully opaque black backdrop: do not call renderBackground(), which enables blur.
        g.fill(0, 0, width, height, 0xFF000000);

        int left = panelLeft();
        int top = panelTop();
        int accent = OrbRenderer.argb(VortexOrb.clientColor);
        int gold = 0xFFFFD84A;
        int muted = 0xFF8FA6A8;

        // Compact dark teal attribute panel, inspired by the reference UI.
        g.fill(left - 2, top - 2, left + PANEL_WIDTH + 2, top + PANEL_HEIGHT + 2, 0xFF050B10);
        g.fill(left, top, left + PANEL_WIDTH, top + PANEL_HEIGHT, 0xFF10262A);
        g.fill(left, top, left + 3, top + PANEL_HEIGHT, gold);
        g.fill(left + 3, top + 30, left + PANEL_WIDTH, top + 31, 0xFF52666A);

        g.drawString(font, "МАСТЕРСТВО // CORE", left + 12, top + 10, 0xFFFFE58A, false);
        String status = "УР. " + level + "/5   ОЧКИ " + points;
        g.drawString(font, status, left + PANEL_WIDTH - 12 - font.width(status),
                top + 10, gold, false);

        String abilityName = ability == VortexOrb.ABILITY_DRILL ? "ЭНЕРГОБУР" : "ВИХРЕВАЯ СФЕРА";
        g.fill(left + 10, top + 43, left + 13, top + 62, accent);
        g.drawString(font, abilityName, left + 20, top + 48, accent, false);

        for (int slot = 0; slot < 6; slot++) {
            int skill = visibleSkills()[slot];
            int x = tileX(slot);
            int y = tileY(slot);
            int rank = ranks[skill];
            boolean canBuy = rank < MasteryData.MAX_RANK && level >= rank + 1 && points > 0;
            boolean hovered = mouseX >= x && mouseX < x + TILE_WIDTH
                    && mouseY >= y && mouseY < y + TILE_HEIGHT;

            g.fill(x, y, x + TILE_WIDTH, y + TILE_HEIGHT, hovered ? 0xFF1B3B3E : 0xFF142F33);
            g.fill(x, y, x + TILE_WIDTH, y + 1, 0xFF52666A);
            g.fill(x, y + TILE_HEIGHT - 1, x + TILE_WIDTH, y + TILE_HEIGHT, 0xFF07171B);

            String rankText = rank + "/5";
            g.drawString(font, fitText(NAMES[skill], 112), x + 8, y + 5, 0xFFE5EEEE, false);
            g.drawString(font, rankText, x + TILE_WIDTH - 36 - font.width(rankText),
                    y + 7, gold, false);
            g.drawString(font, DETAILS[skill], x + 8, y + 23, muted, false);

            int px = plusX(slot);
            int py = plusY(slot);
            int border = canBuy ? gold : 0xFF59696A;
            int textColor = canBuy ? gold : 0xFF718080;
            g.fill(px, py, px + 22, py + 22, border);
            g.fill(px + 2, py + 2, px + 20, py + 20, 0xFF10262A);
            g.drawCenteredString(font, "+", px + 11, py + 6, textColor);

            // Five small rank pips show progress at a glance.
            for (int pip = 0; pip < MasteryData.MAX_RANK; pip++) {
                int pipX = x + 8 + pip * 8;
                int pipY = y + TILE_HEIGHT - 4;
                g.fill(pipX, pipY, pipX + 5, pipY + 2,
                        pip < rank ? accent : 0xFF405254);
            }
        }

        // Do not call Screen.render(): it redraws the background and applies vanilla blur.
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
