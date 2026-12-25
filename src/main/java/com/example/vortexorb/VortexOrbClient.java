package com.example.vortexorb;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;
import net.minecraft.resources.ResourceLocation;
import com.zigythebird.playeranim.api.PlayerAnimationAccess;
import com.zigythebird.playeranim.animation.PlayerAnimationController;
import com.zigythebird.playeranim.api.PlayerAnimationFactory;
import com.zigythebird.playeranimcore.api.firstPerson.FirstPersonMode;
import com.zigythebird.playeranimcore.api.firstPerson.FirstPersonConfiguration;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import com.zigythebird.playeranimcore.enums.PlayState;

@Mod(value = VortexOrb.ID, dist = Dist.CLIENT)
public class VortexOrbClient {
    private static int castTicksLeft = 0;
    private static int castTotalTicks = VortexOrb.CAST_TICKS;
    private static final ResourceLocation CAST_ANIMATION_ID = ResourceLocation.fromNamespaceAndPath(VortexOrb.ID, "cast_cross_arms");

    public static void syncCastStatus(int left, int total) {
        int previous = castTicksLeft;
        castTicksLeft = Math.max(0, left);
        castTotalTicks = Math.max(1, total);
        if (previous <= 0 && castTicksLeft > 0) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null) {
                Object layer = PlayerAnimationAccess.getPlayerAnimationLayer(mc.player, CAST_ANIMATION_ID);
                if (layer instanceof PlayerAnimationController controller) {
                    controller.triggerAnimation(CAST_ANIMATION_ID);
                }
            }
        }
    }
    private static final KeyMapping KEY = new KeyMapping("key.vortexorb.toggle",
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_R, "key.categories.vortexorb");

    /**
     * Matches ItemInHandLayer's vanilla held-item transform for 1.21.1:
     * rotate the hand-held item, then place its origin in the palm.
     */
    private static void applyHeldItemTransform(PoseStack pose, HumanoidArm arm) {
        pose.mulPose(Axis.XP.rotationDegrees(-90.0F));
        pose.mulPose(Axis.YP.rotationDegrees(180.0F));
        boolean left = arm == HumanoidArm.LEFT;
        pose.translate((left ? -1.0F : 1.0F) / 16.0F, 0.125F, -0.625F);
    }

    public VortexOrbClient(IEventBus modBus) {
        modBus.addListener((RegisterKeyMappingsEvent e) -> e.register(KEY));

        // PAL requires animation factories to be registered on the client setup work queue on NeoForge.
        modBus.addListener((FMLClientSetupEvent event) -> event.enqueueWork(() ->
                PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(
                        CAST_ANIMATION_ID, 1500,
                        player -> {
                            PlayerAnimationController controller = new PlayerAnimationController(
                                    player, (animationController, state, setter) -> PlayState.STOP);
                            controller.setFirstPersonMode(FirstPersonMode.THIRD_PERSON_MODEL);
                            // PAL hides both arms by default in first person; explicitly enable them.
                            controller.setFirstPersonConfiguration(new FirstPersonConfiguration(true, true, true, true));
                            controller.setFirstPersonTransitionLength(4);
                            return controller;
                        }
                )
        ));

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
                int barY = gui.guiHeight() - 70;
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

        // First person: RenderArmEvent's pose is already transformed to the active arm.
        // Apply the same local transform vanilla uses for a held item (block/item-in-hand pose).
        NeoForge.EVENT_BUS.addListener((RenderArmEvent e) -> {
            var player = e.getPlayer();
            if (player != Minecraft.getInstance().player || e.getArm() != player.getMainArm()) return;

            Integer color = VortexOrb.VISIBLE.get(player.getId());
            boolean casting = castTicksLeft > 0;
            if (color == null && !casting) return;
            if (color == null) color = VortexOrb.clientColor;

            var entityRenderer = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(player);
            if (!(entityRenderer instanceof PlayerRenderer playerRenderer)) return;

            PoseStack pose = e.getPoseStack();
            pose.pushPose();
            // RenderArmEvent is fired before the arm model is drawn. Apply the actual
            // model arm transform first, then the same held-item transform vanilla uses.
            playerRenderer.getModel().translateToHand(e.getArm(), pose);
            applyHeldItemTransform(pose, e.getArm());
            float progress = 1.0F - castTicksLeft / (float) Math.max(1, castTotalTicks);
            float scale = casting ? 0.035F + 0.125F * Mth.clamp(progress, 0.0F, 1.0F) : 0.16F;
            OrbRenderer.render(pose, e.getMultiBufferSource(),
                    player.tickCount, scale, color);
            pose.popPose();
        });

        // Third person: anchor to the model's main arm and use vanilla's exact held-item
        // transform. No camera/world-space offsets: the orb rotates with the wrist.
        NeoForge.EVENT_BUS.addListener((RenderPlayerEvent.Post e) -> {
            var player = e.getEntity();
            Integer color = VortexOrb.VISIBLE.get(player.getId());
            if (color == null || player.isInvisible()) return;

            var model = e.getRenderer().getModel();
            PoseStack pose = e.getPoseStack();
            pose.pushPose();
            // Use ArmedModel's vanilla hand anchor; direct ModelPart transforms omit
            // the model's hand offset and can leave the orb around the torso.
            model.translateToHand(player.getMainArm(), pose);
            applyHeldItemTransform(pose, player.getMainArm());
            OrbRenderer.render(pose, e.getMultiBufferSource(),
                    player.tickCount + e.getPartialTick(), 0.12F, color);
            pose.popPose();
        });
    }

}
