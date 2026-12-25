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
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import org.lwjgl.glfw.GLFW;

@Mod(value = VortexOrb.ID, dist = Dist.CLIENT)
public class VortexOrbClient {
    private static final KeyMapping KEY = new KeyMapping("key.vortexorb.toggle",
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_R, "key.categories.vortexorb");

    public VortexOrbClient(IEventBus modBus) {
        modBus.addListener((RegisterKeyMappingsEvent e) -> e.register(KEY));
        modBus.addListener(this::registerClientPackets);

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
            int x = 10;
            int y = gui.guiHeight() - 20;
            int filled = Math.round(VortexOrb.clientEnergy / VortexOrb.MAX_ENERGY * 100.0F);
            gui.fill(x - 1, y - 1, x + 101, y + 9, 0xFF000000);
            gui.fill(x, y, x + 100, y + 8, 0xFF333333);
            gui.fill(x, y, x + filled, y + 8, OrbRenderer.argb(VortexOrb.clientColor));
            gui.drawString(mc.font, Component.translatable("vortexorb.energy", filled), x, y - 12, 0xFFFFFFFF);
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

    private void registerClientPackets(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("3");
        registrar.playToClient(Packets.OpenColorScreen.TYPE, Packets.OpenColorScreen.CODEC,
                (packet, context) -> Minecraft.getInstance().setScreen(new ColorSelectScreen()));
    }
}
