package com.example.vortexorb;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.model.PlayerModel;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

@Mod(value = VortexOrb.ID, dist = Dist.CLIENT)
public class VortexOrbClient {
    private static int castTicksLeft = 0;
    private static int castTotalTicks = VortexOrb.CAST_TICKS;
    private static final Map<Integer, float[]> PLAYER_ARM_POSES = new HashMap<>();

    public static void syncCastStatus(int left, int total) {
        castTicksLeft = Math.max(0, left);
        castTotalTicks = Math.max(1, total);
    }
    private static final KeyMapping KEY = new KeyMapping("key.vortexorb.toggle",
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_R, "key.categories.vortexorb");

    public VortexOrbClient(IEventBus modBus) {
        modBus.addListener((RegisterKeyMappingsEvent e) -> e.register(KEY));

        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> {
            while (KEY.consumeClick()) {
                if (Minecraft.getInstance().player != null) {
                    PacketDistributor.sendToServer(new Packets.ToggleOrb());
                }
            }
        });
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> {
            if (castTicksLeft > 0) castTicksLeft--;
        });
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> {
            castTicksLeft = 0;
            PLAYER_ARM_POSES.clear();
            VortexOrb.VISIBLE.clear();
            VortexOrb.clientEnergy = VortexOrb.MAX_ENERGY;
            VortexOrb.clientColor = 0;
        });

        NeoForge.EVENT_BUS.addListener((RenderGuiEvent.Post e) -> {
            var mc = Minecraft.getInstance();
            if (mc.player == null || mc.options.hideGui) return;
            if (!VortexOrb.VISIBLE.containsKey(mc.player.getId())
                    && VortexOrb.clientEnergy >= VortexOrb.MAX_ENERGY && castTicksLeft <= 0) return;
            var gui = e.getGuiGraphics();
            if (castTicksLeft > 0) {
                int barWidth = 132;
                int barX = (gui.guiWidth() - barWidth) / 2;
                int barY = gui.guiHeight() - 54;
                // Remaining time counts down from full to zero; the bar drains as the cast completes.
                float remaining = castTicksLeft / (float) Math.max(1, castTotalTicks);
                int filled = Math.round(barWidth * Mth.clamp(remaining, 0.0F, 1.0F));
                gui.fill(barX - 2, barY - 2, barX + barWidth + 2, barY + 15, 0xCC080D18);
                gui.drawCenteredString(mc.font, Component.translatable("vortexorb.casting",
                        String.format(java.util.Locale.ROOT, "%.1f", castTicksLeft / 20.0F)),
                        gui.guiWidth() / 2, barY - 13, 0xFFEAF6FF);
                gui.fill(barX, barY, barX + barWidth, barY + 5, 0xFF263548);
                gui.fill(barX, barY, barX + filled, barY + 5, OrbRenderer.argb(VortexOrb.clientColor));
                gui.fill(barX, barY, barX + filled, barY + 1, 0x99FFFFFF);
            }
            int x = 12;
            int panelY = gui.guiHeight() - 34;
            int panelWidth = 112;
            int panelHeight = 28;
            int energy = Mth.clamp(Math.round(VortexOrb.clientEnergy), 0, 100);
            int orbColor = OrbRenderer.argb(VortexOrb.clientColor);

            // Compact dark glass panel with a subtle frame.
            gui.fill(x - 1, panelY - 1, x + panelWidth + 1, panelY + panelHeight + 1, 0x99070D18);
            gui.fill(x, panelY, x + panelWidth, panelY + panelHeight, 0xCC111C2B);
            gui.fill(x + 4, panelY + 4, x + panelWidth - 4, panelY + 5, 0x553D536B);
            gui.drawString(mc.font, Component.literal("✦"), x + 5, panelY + 7, orbColor, false);
            gui.drawString(mc.font, Component.literal("ENERGY"), x + 17, panelY + 4, 0xFFE2EDF8, false);
            String value = energy + "/100";
            gui.drawString(mc.font, value, x + panelWidth - 5 - mc.font.width(value),
                    panelY + 4, 0xFFFFFFFF, false);

            // Five separate 20-point cells; each cell fills proportionally.
            int segmentY = panelY + 17;
            int segmentWidth = 19;
            int segmentGap = 2;
            int segmentHeight = 7;
            for (int i = 0; i < 5; i++) {
                int sx = x + 5 + i * (segmentWidth + segmentGap);
                int pointsInSegment = Mth.clamp(energy - i * 20, 0, 20);
                int fillWidth = Math.round(segmentWidth * pointsInSegment / 20.0F);
                gui.fill(sx, segmentY, sx + segmentWidth, segmentY + segmentHeight, 0xFF263548);
                if (fillWidth > 0) {
                    gui.fill(sx, segmentY, sx + fillWidth, segmentY + segmentHeight, orbColor);
                    gui.fill(sx, segmentY, sx + fillWidth, segmentY + 1, 0x99FFFFFF);
                }
                gui.fill(sx, segmentY + segmentHeight, sx + segmentWidth, segmentY + segmentHeight + 1,
                        0x553D536B);
            }
        });

        NeoForge.EVENT_BUS.addListener((RenderHandEvent e) -> {
            var player = Minecraft.getInstance().player;
            if (player == null) return;
            PoseStack pose = e.getPoseStack();
            if (castTicksLeft > 0) {
                float elapsed = 1.0F - castTicksLeft / (float) Math.max(1, castTotalTicks);
                float progress = elapsed * elapsed * (3.0F - 2.0F * elapsed);
                float side = e.getHand() == InteractionHand.MAIN_HAND
                        ? (player.getMainArm() == HumanoidArm.RIGHT ? 1 : -1)
                        : (player.getMainArm() == HumanoidArm.RIGHT ? -1 : 1);
                // Bring both hands forward into the camera view, then cross them without dropping them below the frame.
                pose.translate(-0.18F * side * progress, 0.08F * progress, -0.42F * progress);
                pose.mulPose(Axis.XP.rotationDegrees(-30.0F * progress));
                pose.mulPose(Axis.YP.rotationDegrees(-side * 14.0F * progress));
                pose.mulPose(Axis.ZP.rotationDegrees(-side * 38.0F * progress));
            }
            if (e.getHand() != InteractionHand.MAIN_HAND) return;
            float side = player.getMainArm() == HumanoidArm.RIGHT ? 1 : -1;
            if (castTicksLeft > 0) {
                float progress = 1.0F - castTicksLeft / (float) Math.max(1, castTotalTicks);
                pose.pushPose();
                pose.translate(0.4F * side, -0.25F, -0.8F);
                OrbRenderer.render(pose, e.getMultiBufferSource(),
                        player.tickCount + e.getPartialTick(), 0.025F + 0.105F * progress,
                        VortexOrb.clientColor);
                pose.popPose();
            } else if (VortexOrb.VISIBLE.containsKey(player.getId())) {
                pose.pushPose();
                pose.translate(0.4F * side, -0.25F, -0.8F);
                OrbRenderer.render(pose, e.getMultiBufferSource(), player.tickCount + e.getPartialTick(), 0.13F,
                        VortexOrb.VISIBLE.get(player.getId()));
                pose.popPose();
            }
        });

        NeoForge.EVENT_BUS.addListener((RenderPlayerEvent.Pre e) -> {
            var player = e.getEntity();
            if (Minecraft.getInstance().player != player || castTicksLeft <= 0) return;
            PlayerModel<?> model = e.getRenderer().getModel();
            PLAYER_ARM_POSES.put(player.getId(), new float[] {
                    model.rightArm.xRot, model.rightArm.yRot, model.rightArm.zRot,
                    model.leftArm.xRot, model.leftArm.yRot, model.leftArm.zRot
            });
            float elapsed = 1.0F - castTicksLeft / (float) Math.max(1, castTotalTicks);
            float progress = elapsed * elapsed * (3.0F - 2.0F * elapsed);
            // Raise both arms forward into a clearly visible crossed-forearm pose.
            model.rightArm.xRot += 1.25F * progress;
            model.rightArm.yRot -= 0.30F * progress;
            model.rightArm.zRot -= 0.55F * progress;
            model.leftArm.xRot += 1.25F * progress;
            model.leftArm.yRot += 0.30F * progress;
            model.leftArm.zRot += 0.55F * progress;
        });
        NeoForge.EVENT_BUS.addListener((RenderPlayerEvent.Post e) -> {
            float[] pose = PLAYER_ARM_POSES.remove(e.getEntity().getId());
            if (pose == null) return;
            PlayerModel<?> model = e.getRenderer().getModel();
            model.rightArm.xRot = pose[0];
            model.rightArm.yRot = pose[1];
            model.rightArm.zRot = pose[2];
            model.leftArm.xRot = pose[3];
            model.leftArm.yRot = pose[4];
            model.leftArm.zRot = pose[5];
        });

        NeoForge.EVENT_BUS.addListener((RenderPlayerEvent.Post e) -> {
            var player = e.getEntity();
            if (!VortexOrb.VISIBLE.containsKey(player.getId()) || player.isInvisible()) return;
            float side = player.getMainArm() == HumanoidArm.RIGHT ? -1 : 1;
            float yaw = Mth.rotLerp(e.getPartialTick(), player.yBodyRotO, player.yBodyRot);
            PoseStack pose = e.getPoseStack();
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(-yaw));
            pose.translate(0.45F * side, 0.75F, 0.3F);
            OrbRenderer.render(pose, e.getMultiBufferSource(), player.tickCount + e.getPartialTick(), 0.22F,
                    VortexOrb.VISIBLE.get(player.getId()));
            pose.popPose();
        });
    }

}
