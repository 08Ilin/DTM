package com.example.vortexorb;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.PlayerSkin;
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
    private static final KeyMapping MASTERY_KEY = new KeyMapping("key.vortexorb.mastery", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_K, "key.categories.vortexorb");
    private static final ResourceLocation CAST_ANIMATION_ID = ResourceLocation.fromNamespaceAndPath(VortexOrb.ID, "cast_cross_arms");
    private static final ResourceLocation DRILL_CAST_ANIMATION_ID = ResourceLocation.fromNamespaceAndPath(VortexOrb.ID, "drill_cast");

    public static void syncCastStatus(int left, int total) {
        int previous = castTicksLeft;
        castTicksLeft = Math.max(0, left);
        castTotalTicks = Math.max(1, total);
        if (previous <= 0 && castTicksLeft > 0) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null) {
                ResourceLocation animationId = VortexOrb.clientAbility == VortexOrb.ABILITY_DRILL
                        ? DRILL_CAST_ANIMATION_ID : CAST_ANIMATION_ID;
                Object layer = PlayerAnimationAccess.getPlayerAnimationLayer(mc.player, animationId);
                if (layer instanceof PlayerAnimationController controller) {
                    controller.triggerAnimation(animationId);
                }
            }
        }
    }
    private static PlayerAnimationController createCastController(net.minecraft.client.player.AbstractClientPlayer player) {
        PlayerAnimationController controller = new PlayerAnimationController(player, (animationController, state, setter) -> PlayState.STOP);
        controller.setFirstPersonMode(FirstPersonMode.THIRD_PERSON_MODEL);
        controller.setFirstPersonConfiguration(new FirstPersonConfiguration(true, true, true, true));
        controller.setFirstPersonTransitionLength(4);
        return controller;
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
        modBus.addListener((RegisterKeyMappingsEvent e) -> { e.register(KEY); e.register(MASTERY_KEY); });

        // Add a real player render layer so the orb is drawn with the entity transform
        // and the final animated hand pose, exactly like vanilla held items.
        modBus.addListener((EntityRenderersEvent.AddLayers e) -> {
            for (PlayerSkin.Model skin : e.getSkins()) {
                PlayerRenderer renderer = e.getSkin(skin);
                if (renderer != null) renderer.addLayer(new OrbHandLayer(renderer));
            }
        });

        // PAL requires animation factories to be registered on the client setup work queue on NeoForge.
        modBus.addListener((FMLClientSetupEvent event) -> event.enqueueWork(() ->
                {
                    PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(CAST_ANIMATION_ID, 1500, player -> createCastController(player));
                    PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(DRILL_CAST_ANIMATION_ID, 1501, player -> createCastController(player));
                }
        ));

        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> {
            while (MASTERY_KEY.consumeClick()) { if (Minecraft.getInstance().player != null) ClientScreenHelper.openMasteryScreen(); }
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
            VortexOrb.VISIBLE_ABILITY.clear();
            VortexOrb.clientEnergy = VortexOrb.MAX_ENERGY;
            VortexOrb.clientMaxEnergy = VortexOrb.MAX_ENERGY;
            VortexOrb.clientMaxEnergy = VortexOrb.MAX_ENERGY;
            VortexOrb.clientColor = 0;
            VortexOrb.clientAbility = VortexOrb.ABILITY_ORB;
        });

        NeoForge.EVENT_BUS.addListener((RenderGuiEvent.Post e) -> {
            var mc = Minecraft.getInstance();
            if (mc.player == null || mc.options.hideGui) return;
            if (!VortexOrb.VISIBLE.containsKey(mc.player.getId())
                    && VortexOrb.clientEnergy >= VortexOrb.clientMaxEnergy && castTicksLeft <= 0) return;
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
            int maxEnergy = Math.max(1, Math.round(VortexOrb.clientMaxEnergy));
            int energy = Mth.clamp(Math.round(VortexOrb.clientEnergy), 0, maxEnergy);
            int orbColor = OrbRenderer.argb(VortexOrb.clientColor);

            // Compact dark glass panel with a subtle frame.
            gui.fill(x - 1, panelY - 1, x + panelWidth + 1, panelY + panelHeight + 1, 0x99070D18);
            gui.fill(x, panelY, x + panelWidth, panelY + panelHeight, 0xCC111C2B);
            gui.fill(x + 4, panelY + 4, x + panelWidth - 4, panelY + 5, 0x553D536B);
            gui.drawString(mc.font, Component.literal("✦"), x + 5, panelY + 7, orbColor, false);
            gui.drawString(mc.font, Component.literal("ENERGY"), x + 17, panelY + 4, 0xFFE2EDF8, false);
            String value = energy + "/" + maxEnergy;
            gui.drawString(mc.font, value, x + panelWidth - 5 - mc.font.width(value),
                    panelY + 4, 0xFFFFFFFF, false);

            // Five separate 20-point cells; each cell fills proportionally.
            int segmentY = panelY + 17;
            int segmentWidth = 19;
            int segmentGap = 2;
            int segmentHeight = 7;
            for (int i = 0; i < 5; i++) {
                int sx = x + 5 + i * (segmentWidth + segmentGap);
                int pointsInSegment = Mth.clamp(Math.round((energy - i * (maxEnergy / 5.0F)) / (maxEnergy / 5.0F) * 20.0F), 0, 20);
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

            PoseStack pose = e.getPoseStack();
            pose.pushPose();
            // RenderArmEvent already receives the first-person arm pose from
            // ItemInHandRenderer; do not apply the model hand anchor a second time.
            applyHeldItemTransform(pose, e.getArm());
            int ability = VortexOrb.VISIBLE_ABILITY.getOrDefault(player.getId(), VortexOrb.clientAbility);
            // Keep the sphere's original first-person placement exactly unchanged.
            // Only the drill is shifted farther through the arm's depth.
            if (ability == VortexOrb.ABILITY_DRILL) {
                pose.translate(0.0F, -0.20F, -0.18F);
            } else {
                pose.translate(0.0F, 0.0F, -0.45F);
            }
            float progress = 1.0F - castTicksLeft / (float) Math.max(1, castTotalTicks);
            float scale = casting ? 0.055F + 0.265F * Mth.clamp(progress, 0.0F, 1.0F) : 0.32F;
            float time = net.minecraft.Util.getMillis() * 0.02F;
            if (ability == VortexOrb.ABILITY_DRILL) {
                float drillScale = casting ? 0.08F + 0.54F * Mth.clamp(progress, 0.0F, 1.0F) : 0.62F;
                DrillRenderer.render(pose, e.getMultiBufferSource(), time, drillScale, color);
            } else {
                OrbRenderer.render(pose, e.getMultiBufferSource(), time, scale, color);
            }
            pose.popPose();
        });


    }

}
