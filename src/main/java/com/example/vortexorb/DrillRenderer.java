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

        // Long tapered lance, extending forward from the fist.
        for (int layer = 0; layer < 3; layer++) {
            float radius = scale * (0.17F - layer * 0.035F);
            int alpha = 100 + layer * 65;
            int cr = Math.min(255, r + layer * 22);
            int cg = Math.min(255, g + layer * 22);
            int cb = Math.min(255, b + layer * 22);
            for (int i = 0; i < 28; i++) {
                float t0 = i / 28.0F, t1 = (i + 1) / 28.0F;
                float a0 = t0 * 18.0F + time * (3.5F + layer);
                float a1 = t1 * 18.0F + time * (3.5F + layer);
                float r0 = radius * (1.0F - t0) + 0.006F;
                float r1 = radius * (1.0F - t1) + 0.002F;
                float x0 = (float)Math.cos(a0) * r0, y0 = (float)Math.sin(a0) * r0;
                float x1 = (float)Math.cos(a1) * r1, y1 = (float)Math.sin(a1) * r1;
                vertex(out, m, x0, y0, -scale * 1.45F * t0, cr, cg, cb, alpha);
                vertex(out, m, x1, y1, -scale * 1.45F * t1, cr, cg, cb, alpha);
                vertex(out, m, -x1, -y1, -scale * 1.45F * t1, cr, cg, cb, alpha);
                vertex(out, m, -x0, -y0, -scale * 1.45F * t0, cr, cg, cb, alpha);
            }
        }

        // Jagged side sparks, animated independently around the drill.
        for (int i = 0; i < 9; i++) {
            float phase = i * 2.3999632F + time * (2.0F + (i % 3) * 0.7F);
            float z = -scale * (0.18F + (i % 4) * 0.30F);
            float radius = scale * (0.12F + (i % 3) * 0.018F);
            float x = (float)Math.cos(phase) * radius;
            float y = (float)Math.sin(phase) * radius;
            float length = scale * (0.12F + 0.06F * (float)Math.sin(time * 5 + i));
            vertex(out, m, x, y, z, 220, 245, 255, 235);
            vertex(out, m, x + (float)Math.cos(phase + 1.4F) * length,
                    y + (float)Math.sin(phase + 1.4F) * length, z - length * 0.35F, 220, 245, 255, 40);
        }
    }

    private static void vertex(VertexConsumer out, Matrix4f m, float x, float y, float z,
                               int r, int g, int b, int a) {
        out.addVertex(m, x, y, z).setColor(r, g, b, a);
    }
}
