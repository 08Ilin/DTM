package com.example.vortexorb;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.world.entity.HumanoidArm;

/**
 * Renders the orb as a held object inside the player's normal render-layer pass.
 * At this point the entity transform and the animated player model pose are both active.
 */
public final class OrbHandLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    public OrbHandLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int packedLight,
                       AbstractClientPlayer player, float limbSwing, float limbSwingAmount,
                       float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
        Integer color = VortexOrb.VISIBLE.get(player.getId());
        if (color == null || player.isInvisible()) return;

        pose.pushPose();
        // Same model hand anchor used by vanilla ItemInHandLayer, while the renderer's
        // entity transform and current animated arm pose are still on the stack.
        getParentModel().translateToHand(player.getMainArm(), pose);
        pose.mulPose(Axis.XP.rotationDegrees(-90.0F));
        pose.mulPose(Axis.YP.rotationDegrees(180.0F));
        boolean left = player.getMainArm() == HumanoidArm.LEFT;
        int ability = VortexOrb.VISIBLE_ABILITY.getOrDefault(player.getId(), VortexOrb.ABILITY_ORB);
        // The drill is embedded closer to the arm's centerline; the orb keeps
        // its original palm offset unchanged.
        if (ability == VortexOrb.ABILITY_DRILL) {
            pose.translate((left ? -1.0F : 1.0F) / 16.0F, -0.05F, -0.32F);
        } else {
            pose.translate((left ? -1.0F : 1.0F) / 16.0F, 0.125F, -0.625F);
        }
        if (ability == VortexOrb.ABILITY_DRILL) DrillRenderer.render(pose, buffers, ageInTicks, 0.62F, color, 0.80F, 180.0F);
        else OrbRenderer.render(pose, buffers, ageInTicks, 0.16F, color);
        pose.popPose();
    }
}
