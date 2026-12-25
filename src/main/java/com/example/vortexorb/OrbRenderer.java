package com.example.vortexorb;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import org.joml.Matrix4f;

/** Модель из кубиков: ядро и три вращающихся кольца. Текстуры не нужны. */
public final class OrbRenderer {
    public static void render(PoseStack pose, MultiBufferSource buffers, float time, float size) {
        VertexConsumer out = buffers.getBuffer(RenderType.lightning());

        // пульсирующее ядро
        float pulse = 1 + 0.08F * (float) Math.sin(time * 0.6F);
        for (int i = 0; i < 3; i++) {
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(time * 17 + i * 30));
            pose.mulPose(Axis.XP.rotationDegrees(time * 11 + i * 30));
            cube(pose.last().pose(), out, size * 0.45F * pulse, 120, 255, 170, 90);
            pose.popPose();
        }

        // кольца
        for (int ring = 0; ring < 3; ring++) {
            pose.pushPose();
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
