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

        // Energy sheath wraps from the upper arm, along the forearm, and beyond the fist.
        for (int layer = 0; layer < 3; layer++) {
            float layerRadius = scale * (0.205F - layer * 0.043F);
            int alpha = 95 + layer * 70;
            int cr = Math.min(255, r + layer * 22), cg = Math.min(255, g + layer * 22), cb = Math.min(255, b + layer * 22);
            for (int i = 0; i < 44; i++) {
                float t0 = i / 44.0F, t1 = (i + 1) / 44.0F;
                float a0 = t0 * 25.0F + time * (3.5F + layer), a1 = t1 * 25.0F + time * (3.5F + layer);
                float taper0 = t0 < 0.72F ? 0.78F + 0.22F * (float)Math.sin(t0 * Math.PI / 0.72F) : 1.0F - (t0 - 0.72F) / 0.28F;
                float taper1 = t1 < 0.72F ? 0.78F + 0.22F * (float)Math.sin(t1 * Math.PI / 0.72F) : 1.0F - (t1 - 0.72F) / 0.28F;
                float r0 = layerRadius * Math.max(0.025F, taper0), r1 = layerRadius * Math.max(0.012F, taper1);
                float x0 = (float)Math.cos(a0) * r0, y0 = (float)Math.sin(a0) * r0;
                float x1 = (float)Math.cos(a1) * r1, y1 = (float)Math.sin(a1) * r1;
                float z0 = scale * (0.92F - 2.82F * t0), z1 = scale * (0.92F - 2.82F * t1);
                vertex(out, m, x0, y0, z0, cr, cg, cb, alpha);
                vertex(out, m, x1, y1, z1, cr, cg, cb, alpha);
                vertex(out, m, -x1, -y1, z1, cr, cg, cb, alpha);
                vertex(out, m, -x0, -y0, z0, cr, cg, cb, alpha);
            }
        }
        // Bright helical filaments and forked sparks trace the full arm length.
        for (int i = 0; i < 14; i++) {
            float t = i / 13.0F;
            float phase = i * 2.3999632F + time * (2.0F + (i % 3) * 0.7F);
            float z = scale * (0.88F - 2.72F * t);
            float radius = scale * (0.17F + 0.025F * (float)Math.sin(t * Math.PI));
            float x = (float)Math.cos(phase) * radius, y = (float)Math.sin(phase) * radius;
            float length = scale * (0.13F + 0.07F * (float)Math.sin(time * 5 + i));
            vertex(out, m, x, y, z, 225, 248, 255, 245);
            vertex(out, m, x + (float)Math.cos(phase + 1.4F) * length,
                    y + (float)Math.sin(phase + 1.4F) * length, z - length * 0.35F, 225, 248, 255, 35);
        }
    }

    private static void vertex(VertexConsumer out, Matrix4f m, float x, float y, float z,
                               int r, int g, int b, int a) {
        out.addVertex(m, x, y, z).setColor(r, g, b, a);
    }
}
