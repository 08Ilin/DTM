package com.example.vortexorb;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderHandEvent;

/** Uses the hand-render pass for the first-person ability model. */
@EventBusSubscriber(modid = VortexOrb.ID, value = Dist.CLIENT)
public final class FirstPerson {
    private FirstPerson() {}

    static boolean fromArmEvent() {
        return StackWalker.getInstance().walk(frames ->
                frames.limit(5).anyMatch(frame ->
                        frame.getClassName().endsWith(".VortexOrbClient")));
    }

    @SubscribeEvent
    public static void onHand(RenderHandEvent event) {
        var player = Minecraft.getInstance().player;
        if (player == null || player.isInvisible()
                || event.getHand() != InteractionHand.MAIN_HAND) return;

        Integer color = VortexOrb.VISIBLE.get(player.getId());
        int castTicksLeft = VortexOrbClient.getCastTicksLeft();
        boolean casting = castTicksLeft > 0;
        if (color == null && !casting) return;
        if (color == null) color = VortexOrb.clientColor;

        float progress = 1.0F - castTicksLeft
                / (float) Math.max(1, VortexOrbClient.getCastTotalTicks());
        progress = Math.max(0.0F, Math.min(1.0F, progress));
        float time = (System.currentTimeMillis() % 1_000_000L) * 0.02F;
        int armSign = player.getMainArm() == HumanoidArm.RIGHT ? 1 : -1;
        int ability = VortexOrb.VISIBLE_ABILITY.getOrDefault(
                player.getId(), VortexOrb.clientAbility);

        PoseStack pose = event.getPoseStack();
        pose.pushPose();
        if (ability == VortexOrb.ABILITY_DRILL) {
            // Keep the drill beside the visible main hand, with its tip aimed forward.
            pose.translate(0.48F * armSign, -0.12F, -0.52F);
            float growth = casting ? 0.08F + 0.54F * progress : 1.0F;
            DrillRenderer.render(pose, event.getMultiBufferSource(), time,
                    growth, color, 0.82F, 180.0F);
        } else {
            // Place the orb just above and in front of the main-hand palm,
            // rather than floating at the lower center of the view.
            pose.translate(0.58F * armSign, -0.10F, -0.48F);
            float size = casting ? 0.05F + 0.15F * progress : 0.20F;
            OrbRenderer.render(pose, event.getMultiBufferSource(), time, size, color);
        }
        pose.popPose();
    }
}
