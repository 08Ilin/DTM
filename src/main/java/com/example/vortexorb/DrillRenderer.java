package com.example.vortexorb;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import org.joml.Matrix4f;

/** A compact, elongated conical energy drill with traveling electrical sparks. */
public final class DrillRenderer {
    private DrillRenderer() {}

    public static void render(PoseStack pose, MultiBufferSource buffers, float time, float scale, int color) {
        int argb = OrbRenderer.argb(color);
        int r = (argb >> 16) & 255, g = (argb >> 8) & 255, b = argb & 255;
        VertexConsumer out = buffers.getBuffer(RenderType.lightning());
        Matrix4f m = pose.last().pose();

        // A compact, elongated cone. Its full length and maximum width stay
        // within the previous model's bounds; only the silhouette changes.
        // The broad end is near the shoulder, narrowing continuously to the tip.
        final int sides = 16;
        final int sections = 36;
        for (int side = 0; side < sides; side++) {
            float a0 = (float)(side * Math.PI * 2.0 / sides);
            float a1 = (float)((side + 1) * Math.PI * 2.0 / sides);
            for (int i = 0; i < sections; i++) {
                float t0 = i / (float)sections;
                float t1 = (i + 1) / (float)sections;
                float radius0 = scale * 0.135F * (1.0F - t0);
                float radius1 = scale * 0.135F * (1.0F - t1);
                float z0 = scale * (0.92F - 2.30F * t0);
                float z1 = scale * (0.92F - 2.30F * t1);
                float x00 = (float)Math.cos(a0) * radius0;
                float y00 = (float)Math.sin(a0) * radius0;
                float x01 = (float)Math.cos(a1) * radius0;
                float y01 = (float)Math.sin(a1) * radius0;
                float x10 = (float)Math.cos(a0) * radius1;
                float y10 = (float)Math.sin(a0) * radius1;
                float x11 = (float)Math.cos(a1) * radius1;
                float y11 = (float)Math.sin(a1) * radius1;
                int alpha0 = 105 + (int)(35.0F * (1.0F - t0));
                int alpha1 = 105 + (int)(35.0F * (1.0F - t1));
                vertex(out, m, x00, y00, z0, r, g, b, alpha0);
                vertex(out, m, x01, y01, z0, r, g, b, alpha0);
                vertex(out, m, x11, y11, z1, 225, 245, 255, alpha1);
                vertex(out, m, x10, y10, z1, r, g, b, alpha1);
            }
        }

        // A thin luminous spine emphasizes the cone's pointed silhouette.
        for (int i = 0; i < sections; i++) {
            float t0 = i / (float)sections;
            float t1 = (i + 1) / (float)sections;
            float radius0 = scale * 0.035F * (1.0F - t0);
            float radius1 = scale * 0.035F * (1.0F - t1);
            float z0 = scale * (0.92F - 2.30F * t0);
            float z1 = scale * (0.92F - 2.30F * t1);
            vertex(out, m, -radius0, 0.0F, z0, 235, 250, 255, 180);
            vertex(out, m, radius0, 0.0F, z0, 235, 250, 255, 180);
            vertex(out, m, radius1, 0.0F, z1, 255, 255, 255, 220);
            vertex(out, m, -radius1, 0.0F, z1, 255, 255, 255, 220);
        }
        // Electrical sparks travel from the drill tip (t=1) toward the shoulder (t=0).
        // Each streak is a short, jagged bolt with a bright head and fading tail.
        for (int i = 0; i < 9; i++) {
            float travel = time * 0.72F + i * 0.113F;
            float t = 1.0F - (travel - (float)Math.floor(travel));
            float angle = i * 2.3999632F;
            float radius = scale * (0.145F + 0.018F * (float)Math.sin(i * 1.7F));
            float x = (float)Math.cos(angle) * radius;
            float y = (float)Math.sin(angle) * radius;
            float z = scale * (0.92F - 2.30F * t);
            float tailT = Math.max(0.0F, t - 0.075F);
            float tailZ = scale * (0.92F - 2.30F * tailT);
            float kinkX = x + (float)Math.cos(angle + 1.2F) * scale * 0.055F;
            float kinkY = y + (float)Math.sin(angle + 1.2F) * scale * 0.055F;
            vertex(out, m, x, y, z, 245, 255, 255, 255);
            vertex(out, m, kinkX, kinkY, (z + tailZ) * 0.5F, 210, 245, 255, 210);
            vertex(out, m, x * 0.72F, y * 0.72F, tailZ, r, g, b, 30);
        }
    }

    private static void vertex(VertexConsumer out, Matrix4f m, float x, float y, float z,
                               int r, int g, int b, int a) {
        out.addVertex(m, x, y, z).setColor(r, g, b, a);
    }
}
