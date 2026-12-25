package com.example.vortexorb;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import org.joml.Matrix4f;

/** Шар энергии и белые потоки воздуха вокруг него. Текстуры не нужны. */
public final class OrbRenderer {
    // голубой, тёмно-синий, фиолетовый, красный, жёлтый, белый
    private static final int[][] COLORS = {
        {60, 200, 255}, {10, 30, 210}, {160, 50, 255}, {255, 30, 30}, {255, 215, 20}, {235, 235, 235}
    };

    public static int argb(int color) {
        int[] c = COLORS[color];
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

        // потоки воздуха
        for (int i = 0; i < 7; i++) {
            pose.pushPose();
            float speed = (i % 2 == 0 ? 1 : -1) * (14 + i * 3);
            pose.mulPose(Axis.YP.rotationDegrees(i * 51 + time * speed * 0.4F));
            pose.mulPose(Axis.XP.rotationDegrees(i * 37 + time * 3));
            pose.mulPose(Axis.YP.rotationDegrees(time * speed));
            stream(pose.last().pose(), out, size * (0.8F + 0.06F * i), size * 0.09F);
            pose.popPose();
        }
    }

    /** Изогнутая лента: прозрачная на концах, плотнее в середине. */
    private static void stream(Matrix4f m, VertexConsumer out, float radius, float width) {
        int parts = 20;
        for (int i = 0; i < parts; i++) {
            float[] a = edge(radius, width, (float) i / parts);
            float[] b = edge(radius, width, (float) (i + 1) / parts);
            float[][] q = {
                {a[0], a[2], a[1], a[3]}, {a[0], -a[2], a[1], a[3]},
                {b[0], -b[2], b[1], b[3]}, {b[0], b[2], b[1], b[3]}
            };
            for (int k : new int[] {0, 1, 2, 3, 3, 2, 1, 0}) {
                out.addVertex(m, q[k][0], q[k][1], q[k][2]).setColor(255, 255, 255, (int) q[k][3]);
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

    private static void cube(Matrix4f m, VertexConsumer out, float h, int r, int g, int b, int a) {
        float[][] v = {
            {-h,-h,-h}, {h,-h,-h}, {h,h,-h}, {-h,h,-h},
            {-h,-h,h}, {h,-h,h}, {h,h,h}, {-h,h,h}
        };
        int[][] faces = {{0,3,2,1}, {4,5,6,7}, {0,1,5,4}, {3,7,6,2}, {0,4,7,3}, {1,2,6,5}};
        for (int[] face : faces) {
            for (int i : face) {
                out.addVertex(m, v[i][0], v[i][1], v[i][2]).setColor(r, g, b, a);
            }
        }
    }
}
