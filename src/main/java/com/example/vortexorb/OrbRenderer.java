package com.example.vortexorb;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import org.joml.Matrix4f;

/** Модель из кубиков: шар и три вращающихся кольца. Текстуры не нужны. */
public final class OrbRenderer {
    public static void render(PoseStack pose, MultiBufferSource buffers, float time, float size) {
        VertexConsumer out = buffers.getBuffer(RenderType.lightning());

        // пульсирующее ядро-шар: яркая середина и мягкая оболочка
        float pulse = 1 + 0.08F * (float) Math.sin(time * 0.6F);
        Matrix4f core = pose.last().pose();
        sphere(core, out, size * 0.35F * pulse, 210, 255, 225, 150);
        sphere(core, out, size * 0.55F * pulse, 120, 255, 170, 80);
        sphere(core, out, size * 0.70F * pulse, 60, 230, 140, 40);

        // кольца
        for (int ring = 0; ring < 3; ring++) {
            pose.pushPose();
            // вся дуга облетает шар, каждая со своей скоростью и направлением
            float speed = (ring == 1 ? -1 : 1) * (9 + ring * 3);
            pose.mulPose(Axis.YP.rotationDegrees(time * speed));
            pose.mulPose(Axis.XP.rotationDegrees(time * speed * 0.7F));
            pose.mulPose(Axis.ZP.rotationDegrees(ring * 60));
            pose.mulPose(Axis.XP.rotationDegrees(35 + ring * 25));
            pose.mulPose(Axis.YP.rotationDegrees(time * (22 + ring * 7)));
            for (int i = 0; i < 16; i++) {
                double a = i * Math.PI / 8;
                pose.pushPose();
                pose.translate(Math.cos(a) * size, 0, Math.sin(a) * size);
                cube(pose.last().pose(), out, size * 0.03F + size * 0.006F * i, 180, 110, 255, 200);
                pose.popPose();
            }
            pose.popPose();
        }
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
