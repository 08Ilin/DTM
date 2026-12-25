package com.example.vortexorb;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import org.joml.Matrix4f;

/** Шар энергии и потоки воздуха вокруг него. Текстуры не нужны. */
public final class OrbRenderer {
    // 20 distinct palette colors.
    private static final int[][] COLORS = {
        {60, 200, 255}, {10, 30, 210}, {160, 50, 255}, {255, 30, 30},
        {255, 215, 20}, {235, 235, 235}, {40, 210, 75}, {255, 135, 25},
        {255, 105, 180}, {35, 220, 190}, {35, 35, 45},
        {120, 190, 255}, {90, 45, 145}, {145, 20, 55}, {165, 235, 55},
        {255, 220, 170}, {115, 75, 35}, {245, 245, 120}, {130, 130, 145},
        {255, 70, 210}
    };

    public static int argb(int color) {
        int[] c = COLORS[Math.max(0, Math.min(COLORS.length - 1, color))];
        return 0xFF000000 | c[0] << 16 | c[1] << 8 | c[2];
    }

    public static void render(PoseStack pose, MultiBufferSource buffers, float time, float size, int color) {
        VertexConsumer out = buffers.getBuffer(RenderType.lightning());
        int[] c = COLORS[color];

        float pulse = 1 + 0.08F * (float) Math.sin(time * 0.6F);
        Matrix4f core = pose.last().pose();
        int white = color == 1 ? 40 : 120; // тёмно-синему меньше белизны в центре
        sphere(core, out, size * 0.35F * pulse,
                Math.min(255, c[0] + white), Math.min(255, c[1] + white), Math.min(255, c[2] + white), 150);
        sphere(core, out, size * 0.55F * pulse, c[0], c[1], c[2], 110);
        sphere(core, out, size * 0.70F * pulse, c[0], c[1], c[2], 55);

        // потоки воздуха, слегка подкрашенные цветом сферы
        for (int i = 0; i < 7; i++) {
            pose.pushPose();
            float speed = (i % 2 == 0 ? 1 : -1) * (14 + i * 3);
            pose.mulPose(Axis.YP.rotationDegrees(i * 51 + time * speed * 0.4F));
            pose.mulPose(Axis.XP.rotationDegrees(i * 37 + time * 3));
            pose.mulPose(Axis.YP.rotationDegrees(time * speed));
            stream(pose.last().pose(), out, size * (0.8F + 0.06F * i), size * 0.09F, c);
            pose.popPose();
        }
    }

    /** Изогнутая лента: прозрачная на концах, плотнее в середине. */
    private static void stream(Matrix4f m, VertexConsumer out, float radius, float width, int[] tint) {
        // в основном белый цвет с лёгким оттенком цвета сферы
        int r = (3 * 255 + tint[0]) / 4;
        int g = (3 * 255 + tint[1]) / 4;
        int b = (3 * 255 + tint[2]) / 4;
        int parts = 20;
        for (int i = 0; i < parts; i++) {
            float[] a = edge(radius, width, (float) i / parts);
            float[] b2 = edge(radius, width, (float) (i + 1) / parts);
            float[][] q = {
                {a[0], a[2], a[1], a[3]}, {a[0], -a[2], a[1], a[3]},
                {b2[0], -b2[2], b2[1], b2[3]}, {b2[0], b2[2], b2[1], b2[3]}
            };
            for (int k : new int[] {0, 1, 2, 3, 3, 2, 1, 0}) {
                out.addVertex(m, q[k][0], q[k][1], q[k][2]).setColor(r, g, b, (int) q[k][3]);
            }
        }
    }

    // возвращает x, z, половину ширины и прозрачность в точке t
    private static float[] edge(float radius, float width, float t) {
        double angle = t * Math.PI * 1.3;
        float fade = (float) Math.sin(t * Math.PI);
        float r = radius * (0.85F + 0.25F * t);
        return new float[] {
            (float) (r * Math.cos(angle)), (float) (r * Math.sin(angle)), width * fade, 90 * fade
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
