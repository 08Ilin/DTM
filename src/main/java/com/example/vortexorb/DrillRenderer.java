package com.example.vortexorb;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import org.joml.Matrix4f;

/** A tapered, rotating energy drill with branching electrical sparks. */
public final class DrillRenderer {
    private DrillRenderer() {}

    public static void render(PoseStack pose, MultiBufferSource buffers, float time, float scale, int color) {
        int argb = OrbRenderer.argb(color);
        int r = (argb >> 16) & 255, g = (argb >> 8) & 255, b = argb & 255;
        VertexConsumer out = buffers.getBuffer(RenderType.lightning());
        Matrix4f m = pose.last().pose();

        // The core sits inside the arm volume. Its fixed, narrow ribs let the
        // player's skin remain visible while colored energy flows around it.
        for (int rail = 0; rail < 4; rail++) {
            float angle = rail * (float)(Math.PI / 2.0);
            for (int i = 0; i < 36; i++) {
                float t0 = i / 36.0F, t1 = (i + 1) / 36.0F;
                float taper0 = 0.78F + 0.22F * (float)Math.sin(t0 * Math.PI);
                float taper1 = 0.78F + 0.22F * (float)Math.sin(t1 * Math.PI);
                float radius0 = scale * 0.135F * taper0;
                float radius1 = scale * 0.135F * taper1;
                float z0 = scale * (0.92F - 2.30F * t0);
                float z1 = scale * (0.92F - 2.30F * t1);
                float x0 = (float)Math.cos(angle) * radius0;
                float y0 = (float)Math.sin(angle) * radius0;
                float x1 = (float)Math.cos(angle) * radius1;
                float y1 = (float)Math.sin(angle) * radius1;
                vertex(out, m, x0, y0, z0, r, g, b, 110);
                vertex(out, m, x1, y1, z1, r, g, b, 110);
                vertex(out, m, x1 * 0.72F, y1 * 0.72F, z1, 225, 245, 255, 85);
                vertex(out, m, x0 * 0.72F, y0 * 0.72F, z0, 225, 245, 255, 85);
            }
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
