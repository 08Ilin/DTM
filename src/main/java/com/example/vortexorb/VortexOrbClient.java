package com.example.vortexorb;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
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
                if (Minecraft.getInstance().player != null) PacketDistributor.sendToServer(new Packets.Toggle());
            }
        });
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> VortexOrb.VISIBLE.clear());

        // вид от первого лица
        NeoForge.EVENT_BUS.addListener((RenderHandEvent e) -> {
            var player = Minecraft.getInstance().player;
            if (e.getHand() != InteractionHand.MAIN_HAND || !VortexOrb.VISIBLE.contains(player.getId())) return;
            float side = player.getMainArm() == HumanoidArm.RIGHT ? 1 : -1;
            PoseStack pose = e.getPoseStack();
            pose.pushPose();
            pose.translate(0.4F * side, -0.25F, -0.8F);
            OrbRenderer.render(pose, e.getMultiBufferSource(), player.tickCount + e.getPartialTick(), 0.13F);
            pose.popPose();
        });

        // вид от третьего лица и другие игроки
        NeoForge.EVENT_BUS.addListener((RenderPlayerEvent.Post e) -> {
            var player = e.getEntity();
            if (!VortexOrb.VISIBLE.contains(player.getId()) || player.isInvisible()) return;
            float side = player.getMainArm() == HumanoidArm.RIGHT ? -1 : 1;
            float yaw = Mth.rotLerp(e.getPartialTick(), player.yBodyRotO, player.yBodyRot);
            PoseStack pose = e.getPoseStack();
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(-yaw));
            pose.translate(0.45F * side, 0.75F, 0.3F);
            OrbRenderer.render(pose, e.getMultiBufferSource(), player.tickCount + e.getPartialTick(), 0.22F);
            pose.popPose();
        });
    }
}
