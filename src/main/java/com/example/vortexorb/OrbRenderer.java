package com.example.vortexorb;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import org.joml.Matrix4f;

/** Шар энергии и потоки воздуха вокруг него. Текстуры не нужны. */
public final class OrbRenderer {
    // 19 distinct palette colors; the near-duplicate sky blue was removed.
    private static final int[][] COLORS = {
        {60, 200, 255}, {10, 30, 210}, {160, 50, 255}, {255, 30, 30},
        {255, 215, 20}, {235, 235, 235}, {40, 210, 75}, {255, 135, 25},
        {255, 105, 180}, {35, 220, 190}, {12, 14, 22},
        {90, 45, 145}, {145, 20, 55}, {165, 235, 55},
        {255, 220, 170}, {115, 75, 35}, {245, 245, 120}, {232, 240, 250},
        {255, 70, 210}
    };

    public static int argb(int color) {
        int[] c = COLORS[Math.max(0, Math.min(COLORS.length - 1, color))];
        return 0xFF000000 | c[0] << 16 | c[1] << 8 | c[2];
    }

    public static void render(PoseStack pose, MultiBufferSource buffers, float time, float size, int color) {
        if (FirstPerson.fromArmEvent()) return;
        draw(pose, buffers, time, size, color);
    }

    static void draw(PoseStack pose, MultiBufferSource buffers, float time, float size, int color) {
        VertexConsumer out = buffers.getBuffer(RenderType.lightning());
        int[] c = COLORS[color];

        float pulse = 1 + 0.025F * (float) Math.sin(time * 0.75F);
        Matrix4f core = pose.last().pose();

        // Более крупное цветное ядро: насыщенный внешний слой и яркий градиент к центру.
        sphere(core, out, size * 0.82F * pulse, c[0], c[1], c[2], 105);
        sphere(core, out, size * 0.66F * pulse,
                Math.min(255, c[0] + 18), Math.min(255, c[1] + 18), Math.min(255, c[2] + 18), 155);
        sphere(core, out, size * 0.47F * pulse,
                (c[0] * 2 + 255) / 3, (c[1] * 2 + 255) / 3, (c[2] * 2 + 255) / 3, 205);
        sphere(core, out, size * 0.13F * pulse,
                (c[0] + 3 * 255) / 4, (c[1] + 3 * 255) / 4, (c[2] + 3 * 255) / 4, 245);

        // Восемь плавных лент. У каждой свой период и фаза пульсации,
        // поэтому сжатие и расширение происходит независимо и не по очереди.
        for (int i = 0; i < 8; i++) {
            pose.pushPose();
            float direction = (i % 2 == 0 ? 1 : -1);
            float speed = direction * (18 + i * 2.7F);
            float phase = i * 2.3999632F;
            float breathing = 0.5F + 0.5F * (float) Math.sin(time * (0.72F + i * 0.083F) + phase);
            pose.mulPose(Axis.YP.rotationDegrees(i * 45.0F + time * speed * 0.45F));
            pose.mulPose(Axis.XP.rotationDegrees(i * 47.0F + time * direction * 4.2F));
            pose.mulPose(Axis.YP.rotationDegrees(time * speed));
            float bandRadius = size * (0.72F + 0.30F * breathing);
            float bandWidth = size * (0.025F + 0.060F * breathing);
            stream(pose.last().pose(), out, bandRadius, bandWidth, c, phase, time);
            pose.popPose();
        }
    }

    /** Изогнутая лента: прозрачная на концах, плотнее в середине. */
    private static void stream(Matrix4f m, VertexConsumer out, float radius, float width,
                                int[] tint, float phase, float time) {
        int r = (3 * 255 + tint[0]) / 4;
        int g = (3 * 255 + tint[1]) / 4;
        int b = (3 * 255 + tint[2]) / 4;
        int parts = 48;
        for (int i = 0; i < parts; i++) {
            float t0 = (float) i / parts;
            float t1 = (float) (i + 1) / parts;
            float[] a = edge(radius, width, t0, phase, time);
            float[] b2 = edge(radius, width, t1, phase, time);
            float[][] q = {
                {a[0], a[2], a[1], a[3]}, {a[0], -a[2], a[1], a[3]},
                {b2[0], -b2[2], b2[1], b2[3]}, {b2[0], b2[2], b2[1], b2[3]}
            };
            for (int k : new int[] {0, 1, 2, 3, 3, 2, 1, 0}) {
                out.addVertex(m, q[k][0], q[k][1], q[k][2]).setColor(r, g, b, (int) q[k][3]);
            }
        }
    }
    // Плавная синусоидальная траектория без резких изломов и скачков ширины.
    private static float[] edge(float radius, float width, float t, float phase, float time) {
        double wave = Math.sin(t * Math.PI * 2.0 + phase + time * 0.28F);
        double angle = t * Math.PI * 1.75 + Math.sin(t * Math.PI * 2.0 + phase) * 0.10;
        float envelope = (float) Math.sin(t * Math.PI);
        float smooth = 0.70F + 0.30F * (float) (0.5 + 0.5 * wave);
        float gust = (float) Math.sin(t * Math.PI * 2.0 + phase + time * 0.18F);
        float radial = radius * (0.91F + 0.075F * gust);
        return new float[] {
            (float) (radial * Math.cos(angle)),
            (float) (radial * Math.sin(angle)),
            width * envelope * smooth,
            205 * envelope * smooth
        };
    }

    private static void sphere(Matrix4f m, VertexConsumer out, float radius, int r, int g, int b, int a) {
        int rows = 12, cols = 18;
        for (int i = 0; i < rows; i++) {
            for (int j = 0; j < cols; j++) {
                float[][] q = {
                    point(radius, i, j, rows, cols), point(radius, i + 1, j, rows, cols),
                    point(radius, i + 1, j + 1, rows, cols), point(radius, i, j + 1, rows, cols)
                };
                // обе стороны грани, чтобы шар был виден при любом порядке вершин
                for (int k : new int[] {0, 1, 2, 3, 3, 2, 1, 0}) {
                    out.addVertex(m, q[k][0], q[k][1], q[k][2]).setColor(r, g, b, a);
                }
            }
        }
    }

    private static float[] point(float radius, int i, int j, int rows, int cols) {
        double lat = Math.PI * i / rows;
        double lon = 2 * Math.PI * j / cols;
        return new float[] {
            (float) (radius * Math.sin(lat) * Math.cos(lon)),
            (float) (radius * Math.cos(lat)),
            (float) (radius * Math.sin(lat) * Math.sin(lon))
        };
    }
}
