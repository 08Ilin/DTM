package com.example.vortexorb;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import org.joml.Matrix4f;

/**
 * Hand-formed magical drill: a bright tapered core wrapped in two rotating
 * energy ribbons and palette-tinted lightning. No physical/metal parts.
 */
public final class DrillRenderer {
    private DrillRenderer() {}

    public static void render(PoseStack pose, MultiBufferSource buffers, float time, float scale, int color) {
        int argb = OrbRenderer.argb(color);
        int r = (argb >> 16) & 255;
        int g = (argb >> 8) & 255;
        int b = argb & 255;
        VertexConsumer out = buffers.getBuffer(RenderType.lightning());
        Matrix4f m = pose.last().pose();

        final int sides = 20;
        final int sections = 42;

        // White-hot translucent core, broad where it emerges from the palm,
        // narrowing into a sharp forward-pointing energy tip.
        for (int side = 0; side < sides; side++) {
            float a0 = (float)(side * Math.PI * 2.0 / sides);
            float a1 = (float)((side + 1) * Math.PI * 2.0 / sides);
            for (int i = 0; i < sections; i++) {
                float t0 = i / (float)sections;
                float t1 = (i + 1) / (float)sections;
                float radius0 = scale * 0.205F * (1.0F - t0);
                float radius1 = scale * 0.205F * (1.0F - t1);
                float z0 = scale * (0.72F - 2.55F * t0);
                float z1 = scale * (0.72F - 2.55F * t1);
                int alpha0 = 105 + (int)(55.0F * (1.0F - t0));
                int alpha1 = 105 + (int)(55.0F * (1.0F - t1));
                vertex(out, m, (float)Math.cos(a0) * radius0, (float)Math.sin(a0) * radius0, z0, r, g, b, alpha0);
                vertex(out, m, (float)Math.cos(a1) * radius0, (float)Math.sin(a1) * radius0, z0, r, g, b, alpha0);
                vertex(out, m, (float)Math.cos(a1) * radius1, (float)Math.sin(a1) * radius1, z1, 225, 245, 255, alpha1);
                vertex(out, m, (float)Math.cos(a0) * radius1, (float)Math.sin(a0) * radius1, z1, r, g, b, alpha1);
            }
        }

        // Bright central filament makes the drill read as concentrated chakra.
        for (int i = 0; i < sections; i++) {
            float t0 = i / (float)sections;
            float t1 = (i + 1) / (float)sections;
            float radius0 = scale * 0.045F * (1.0F - t0);
            float radius1 = scale * 0.045F * (1.0F - t1);
            float z0 = scale * (0.72F - 2.55F * t0);
            float z1 = scale * (0.72F - 2.55F * t1);
            vertex(out, m, -radius0, 0, z0, 245, 252, 255, 235);
            vertex(out, m, radius0, 0, z0, 245, 252, 255, 235);
            vertex(out, m, radius1, 0, z1, 255, 255, 255, 245);
            vertex(out, m, -radius1, 0, z1, 255, 255, 255, 245);
        }

        // Two broad helical ribbons form the visible corkscrew. Their tint
        // comes from the selected palette color, not from a fixed blue.
        for (int ribbon = 0; ribbon < 2; ribbon++) {
            float phase = ribbon * (float)Math.PI;
            for (int i = 0; i < sections; i++) {
                float t0 = i / (float)sections;
                float t1 = (i + 1) / (float)sections;
                float a0 = time * 0.055F + t0 * (float)Math.PI * 4.6F + phase;
                float a1 = time * 0.055F + t1 * (float)Math.PI * 4.6F + phase;
                float radius0 = scale * (0.215F * (1.0F - t0) + 0.012F);
                float radius1 = scale * (0.215F * (1.0F - t1) + 0.012F);
                float half0 = 0.22F * (1.0F - t0 * 0.45F);
                float half1 = 0.22F * (1.0F - t1 * 0.45F);
                float z0 = scale * (0.70F - 2.48F * t0);
                float z1 = scale * (0.70F - 2.48F * t1);
                ribbonVertex(out, m, a0 - half0, radius0, z0, r, g, b, 225);
                ribbonVertex(out, m, a0 + half0, radius0, z0, 235, 250, 255, 245);
                ribbonVertex(out, m, a1 + half1, radius1, z1, 235, 250, 255, 225);
                ribbonVertex(out, m, a1 - half1, radius1, z1, r, g, b, 205);
            }
        }

        // Short branching lightning filaments orbit the outer edge and travel
        // along the drill; all colored branches inherit the active palette.
        for (int i = 0; i < 12; i++) {
            float travel = time * 0.42F + i * 0.173F;
            float t = travel - (float)Math.floor(travel);
            float angle = i * 2.3999632F + time * 0.035F;
            float radius = scale * (0.225F + 0.025F * (float)Math.sin(i * 1.7F));
            float z = scale * (0.62F - 2.35F * t);
            float x = (float)Math.cos(angle) * radius;
            float y = (float)Math.sin(angle) * radius;
            float kinkAngle = angle + 0.75F + 0.2F * (float)Math.sin(time + i);
            float kinkX = x + (float)Math.cos(kinkAngle) * scale * 0.085F;
            float kinkY = y + (float)Math.sin(kinkAngle) * scale * 0.085F;
            float endX = x * 0.70F;
            float endY = y * 0.70F;
            vertex(out, m, x, y, z, 245, 255, 255, 255);
            vertex(out, m, kinkX, kinkY, z - scale * 0.075F, 220, 245, 255, 235);
            vertex(out, m, endX, endY, z - scale * 0.15F, r, g, b, 45);
        }
    }

    private static void ribbonVertex(VertexConsumer out, Matrix4f m, float angle, float radius,
                                     float z, int r, int g, int b, int a) {
        vertex(out, m, (float)Math.cos(angle) * radius, (float)Math.sin(angle) * radius,
                z, r, g, b, a);
    }

    private static void vertex(VertexConsumer out, Matrix4f m, float x, float y, float z,
                               int r, int g, int b, int a) {
        out.addVertex(m, x, y, z).setColor(r, g, b, a);
    }
}