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
        {255, 105, 180}, {35, 220, 190}, {35, 35, 45},
        {90, 45, 145}, {145, 20, 55}, {165, 235, 55},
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

        float pulse = 1 + 0.09F * (float) Math.sin(time * 0.75F);
        Matrix4f core = pose.last().pose();

        // Более крупное цветное ядро: насыщенный внешний слой и яркий градиент к центру.
        sphere(core, out, size * 0.82F * pulse, c[0], c[1], c[2], 105);
        sphere(core, out, size * 0.66F * pulse,
                Math.min(255, c[0] + 18), Math.min(255, c[1] + 18), Math.min(255, c[2] + 18), 155);
        sphere(core, out, size * 0.47F * pulse,
                (c[0] * 2 + 255) / 3, (c[1] * 2 + 255) / 3, (c[2] * 2 + 255) / 3, 205);
        sphere(core, out, size * 0.25F * pulse,
                (c[0] + 3 * 255) / 4, (c[1] + 3 * 255) / 4, (c[2] + 3 * 255) / 4, 245);

        // Резкие многослойные воздушные ленты, закрученные вокруг ядра.
        for (int i = 0; i < 11; i++) {
            pose.pushPose();
            float direction = (i % 2 == 0 ? 1 : -1);
            float speed = direction * (22 + i * 3.5F);
            pose.mulPose(Axis.YP.rotationDegrees(i * 32.7F + time * speed * 0.45F));
            pose.mulPose(Axis.XP.rotationDegrees(i * 47.0F + time * direction * 5.5F));
            pose.mulPose(Axis.YP.rotationDegrees(time * speed));
            float bandRadius = size * (0.86F + 0.055F * (i % 4));
            float bandWidth = size * (0.045F + 0.012F * (i % 3));
            stream(pose.last().pose(), out, bandRadius, bandWidth, c, i * 0.73F);
            pose.popPose();
        }
    }

    /** Изогнутая лента: прозрачная на концах, плотнее в середине. */
    private static void stream(Matrix4f m, VertexConsumer out, float radius, float width,
                                int[] tint, float phase) {
        int r = (3 * 255 + tint[0]) / 4;
        int g = (3 * 255 + tint[1]) / 4;
        int b = (3 * 255 + tint[2]) / 4;
        int parts = 28;
        for (int i = 0; i < parts; i++) {
            float t0 = (float) i / parts;
            float t1 = (float) (i + 1) / parts;
            float[] a = edge(radius, width, t0, phase);
            float[] b2 = edge(radius, width, t1, phase);
            float[][] q = {
                {a[0], a[2], a[1], a[3]}, {a[0], -a[2], a[1], a[3]},
                {b2[0], -b2[2], b2[1], b2[3]}, {b2[0], b2[2], b2[1], b2[3]}
            };
            for (int k : new int[] {0, 1, 2, 3, 3, 2, 1, 0}) {
                out.addVertex(m, q[k][0], q[k][1], q[k][2]).setColor(r, g, b, (int) q[k][3]);
            }
        }
    }
    // Волнистая лента с резкими сужениями и всплесками ширины по ходу потока.
    private static float[] edge(float radius, float width, float t, float phase) {
        double angle = t * Math.PI * 1.75 + Math.sin(t * Math.PI * 7 + phase) * 0.16;
        float envelope = (float) Math.sin(t * Math.PI);
        float jagged = 0.58F + 0.42F * (float) Math.abs(Math.sin(t * Math.PI * 5 + phase));
        float radial = radius * (0.88F + 0.20F * t
                + 0.045F * (float) Math.sin(t * Math.PI * 8 + phase));
        return new float[] {
            (float) (radial * Math.cos(angle)),
            (float) (radial * Math.sin(angle)),
            width * envelope * jagged,
            155 * envelope * (0.55F + 0.45F * jagged)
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
