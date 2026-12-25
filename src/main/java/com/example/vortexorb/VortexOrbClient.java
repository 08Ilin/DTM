package com.example.vortexorb;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.KeyMapping;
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
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> {
            VortexOrb.VISIBLE.clear();
            VortexOrb.clientEnergy = VortexOrb.MAX_ENERGY;
            VortexOrb.clientColor = 0;
        });

        NeoForge.EVENT_BUS.addListener((RenderGuiEvent.Post e) -> {
            var mc = Minecraft.getInstance();
            if (mc.player == null || mc.options.hideGui) return;
            if (!VortexOrb.VISIBLE.containsKey(mc.player.getId())
                    && VortexOrb.clientEnergy >= VortexOrb.MAX_ENERGY) return;
            var gui = e.getGuiGraphics();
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
            if (player == null || e.getHand() != InteractionHand.MAIN_HAND
                    || !VortexOrb.VISIBLE.containsKey(player.getId())) return;
            float side = player.getMainArm() == HumanoidArm.RIGHT ? 1 : -1;
            PoseStack pose = e.getPoseStack();
            pose.pushPose();
            pose.translate(0.4F * side, -0.25F, -0.8F);
            OrbRenderer.render(pose, e.getMultiBufferSource(), player.tickCount + e.getPartialTick(), 0.13F,
                    VortexOrb.VISIBLE.get(player.getId()));
            pose.popPose();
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
