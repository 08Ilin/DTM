package com.example.vortexorb;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import org.joml.Matrix4f;

/**
 * Smooth energy drill renderer matching the 1.3.1 visual design:
 * layered tapered core, rotating spirals, rings and small energy sparks.
 */
public final class DrillRenderer {
    private static final float TAU = (float) (Math.PI * 2.0);

    private DrillRenderer() {}

    public static void render(PoseStack pose, MultiBufferSource buffers, float time,
                              float growthProgress, int color, float modelScale,
                              float modelYawDegrees) {
        // RenderHandEvent draws the first-person model in its own transform.
        // Suppress the RenderArmEvent copy to avoid drawing it twice.
        if (FirstPerson.fromArmEvent()) return;

        int argb = OrbRenderer.argb(color);
        int red = (argb >>> 16) & 255;
        int green = (argb >>> 8) & 255;
        int blue = argb & 255;
        if (Math.max(red, Math.max(green, blue)) < 70) {
            red += 55;
            green += 35;
            blue += 80;
        }
        int[] base = {red, green, blue};
        int[] light = {(red + 510) / 3, (green + 510) / 3, (blue + 510) / 3};
        float grow = 0.25F + 0.75F * Math.max(0.0F,
                Math.min(1.0F, growthProgress / 0.62F));

        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(modelYawDegrees));
        Pen pen = new Pen(buffers.getBuffer(RenderType.lightning()),
                pose.last().pose(), modelScale, grow);

        float pulse = 1.0F + 0.07F * (float) Math.sin(time * 0.45F);
        // Opaque central body: the former low-alpha layers left only the
        // rotating spirals visible in first person.
        cone(pen, time * 0.22F, 1.75F * pulse, 22.0F, light, 250);
        cone(pen, -time * 0.7F, 1.35F * pulse, 20.5F, base, 205);
        cone(pen, time * 0.5F, 2.25F * pulse, 17.5F, base, 70);

        for (int i = 0; i < 4; i++) {
            float phase = i * TAU / 4.0F + time * 0.42F;
            spiral(pen, phase, 2.9F, 5.0F, 23.5F, 1.35F, 0.42F,
                    (i % 2 == 0) ? light : base, 165);
        }
        for (int i = 0; i < 5; i++) {
            float phase = i * TAU / 5.0F - time * 0.23F;
            spiral(pen, phase, 3.7F, -11.0F, 9.0F, 0.8F, 0.55F, base, 60);
        }
        for (int i = 0; i < 3; i++) {
            float t = (time * 0.035F + i / 3.0F) % 1.0F;
            float z = 8.0F + 13.0F * t;
            float radius = 3.4F * (1.0F - t) + 0.5F;
            int alpha = (int) (130.0F * Math.sin(t * (float) Math.PI));
            ring(pen, z, radius, 0.22F, light, alpha);
        }

        for (int i = 0; i < 14; i++) {
            float t = (time * 0.028F + i * 0.618F) % 1.0F;
            float angle = i * 2.4F + time * 0.18F;
            float radius = 3.6F - 2.4F * t;
            float x = radius * cos(angle);
            float y = radius * sin(angle);
            float z = 4.0F + 19.0F * t;
            int alpha = (int) (220.0F * Math.sin(t * (float) Math.PI));
            pen.quad(x - 0.18F, y, z, x, y - 0.18F, z,
                    x + 0.18F, y, z, x, y + 0.18F, z, light, alpha, alpha);
            pen.quad(x, y, z - 0.6F, x - 0.12F, y, z,
                    x, y, z + 0.6F, x + 0.12F, y, z, light, alpha, alpha);
        }
        pose.popPose();
    }

    private static void cone(Pen pen, float phase, float radius, float length,
                             int[] color, int alpha) {
        final int sides = 20;
        final int sections = 10;
        for (int section = 0; section < sections; section++) {
            float t0 = (float) section / sections;
            float t1 = (float) (section + 1) / sections;
            float z0 = 5.0F + (length - 5.0F) * t0;
            float z1 = 5.0F + (length - 5.0F) * t1;
            for (int side = 0; side < sides; side++) {
                float a0 = TAU * side / sides;
                float a1 = TAU * (side + 1) / sides;
                float r00 = width(radius, t0, a0, phase);
                float r01 = width(radius, t0, a1, phase);
                float r10 = width(radius, t1, a0, phase);
                float r11 = width(radius, t1, a1, phase);
                pen.quad(cos(a0) * r00, sin(a0) * r00, z0,
                        cos(a1) * r01, sin(a1) * r01, z0,
                        cos(a1) * r11, sin(a1) * r11, z1,
                        cos(a0) * r10, sin(a0) * r10, z1,
                        color, alpha, alpha);
            }
        }
    }

    private static float width(float radius, float t, float angle, float phase) {
        float taper = (1.0F - t) * sin(Math.min(1.0F, t * 3.5F) * (float) Math.PI / 2.0F);
        return radius * 1.25F * taper
                * (1.0F + 0.16F * sin(phase * 3.0F + t * 14.0F - angle * 0.55F));
    }

    private static void spiral(Pen pen, float phase, float radius, float startZ,
                               float endZ, float turns, float thickness,
                               int[] color, int alpha) {
        final int segments = 36;
        for (int i = 0; i < segments; i++) {
            float t0 = (float) i / segments;
            float t1 = (float) (i + 1) / segments;
            float a0 = phase + turns * TAU * t0;
            float a1 = phase + turns * TAU * t1;
            float r0 = radius * (1.0F - 0.92F * t0);
            float r1 = radius * (1.0F - 0.92F * t1);
            float z0 = startZ + (endZ - startZ) * t0;
            float z1 = startZ + (endZ - startZ) * t1;
            float w0 = thickness * sin(t0 * TAU / 2.0F);
            float w1 = thickness * sin(t1 * TAU / 2.0F);
            pen.quad(cos(a0) * r0, sin(a0) * r0, z0 - w0,
                    cos(a0) * r0, sin(a0) * r0, z0 + w0,
                    cos(a1) * r1, sin(a1) * r1, z1 + w1,
                    cos(a1) * r1, sin(a1) * r1, z1 - w1,
                    color, alpha, alpha);
        }
    }

    private static void ring(Pen pen, float z, float radius, float thickness,
                             int[] color, int alpha) {
        final int segments = 28;
        float inner = radius - thickness;
        float outer = radius + thickness;
        for (int i = 0; i < segments; i++) {
            float a0 = TAU * i / segments;
            float a1 = TAU * (i + 1) / segments;
            pen.quad(cos(a0) * inner, sin(a0) * inner, z,
                    cos(a0) * outer, sin(a0) * outer, z,
                    cos(a1) * outer, sin(a1) * outer, z,
                    cos(a1) * inner, sin(a1) * inner, z,
                    color, alpha, alpha);
        }
    }

    private static float sin(float value) { return (float) Math.sin(value); }
    private static float cos(float value) { return (float) Math.cos(value); }

    private record Pen(VertexConsumer out, Matrix4f matrix, float scale, float grow) {
        void quad(float x0, float y0, float z0, float x1, float y1, float z1,
                  float x2, float y2, float z2, float x3, float y3, float z3,
                  int[] color, int alphaStart, int alphaEnd) {
            float[][] points = {
                    {x0, y0, z0}, {x1, y1, z1}, {x2, y2, z2}, {x3, y3, z3}
            };
            int[] order = {0, 1, 2, 3, 3, 2, 1, 0};
            for (int i = 0; i < order.length; i++) {
                float[] point = points[order[i]];
                float z = 8.5F + (point[2] - 8.5F) * grow;
                int alphaCutoff = z0 == z1 ? 4 : 2;
                out.addVertex(matrix, point[0] * scale / 16.0F,
                                point[1] * scale / 16.0F, z * scale / 16.0F)
                        .setColor(color[0], color[1], color[2],
                                order[i] < alphaCutoff ? alphaStart : alphaEnd);
            }
        }
    }
}
