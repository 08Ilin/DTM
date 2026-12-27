package com.example.vortexorb;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;

/**
 * First-person, hand-formed energy drill. The palm/forearm remain full size
 * while the energy cone grows from the palm during casting.
 */
public final class DrillRenderer {
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(VortexOrb.ID, "textures/item/vortex_energy.png");

    private DrillRenderer() {}

    public static void render(PoseStack pose, MultiBufferSource buffers, float time, float growthProgress, int color, float modelScale, float modelYawDegrees) {
        int argb = OrbRenderer.argb(color);
        int red = (argb >>> 16) & 255;
        int green = (argb >>> 8) & 255;
        int blue = argb & 255;
        float grow = 0.25F + 0.75F * Math.min(1.0F, Math.max(0.0F, growthProgress / 0.62F));

        pose.pushPose();
        // Blockbench model points along +Z; turn it so the drill projects out
        // from the palm into the player's view (-Z), with the forearm behind it.
        pose.mulPose(Axis.YP.rotationDegrees(modelYawDegrees));
        VertexConsumer out = buffers.getBuffer(RenderType.entityTranslucent(TEXTURE));
        Matrix4f matrix = pose.last().pose();

        // Forearm, wrist and palm are fixed-size and sit directly over the vanilla arm.
        box(out, matrix, -3, -3, -12, 3, 3, 0, modelScale, 1.0F, 0.0F, red, green, blue, 220, time);
        box(out, matrix, -2.7F, -2.7F, -1, 2.7F, 2.7F, 3, modelScale, 1.0F, 0.0F, red, green, blue, 235, time);
        box(out, matrix, -3, -2.5F, 2, 3, 2.5F, 7, modelScale, 1.0F, 0.0F, red, green, blue, 245, time);
        box(out, matrix, -4, -2, 3, -2, 1, 6, modelScale, 1.0F, 0.0F, red, green, blue, 225, time);
        for (int finger = 0; finger < 4; finger++) {
            float x = -2.8F + finger * 1.5F;
            box(out, matrix, x, -1.8F, 6, x + 1.1F, 1.5F, 10.5F,
                    modelScale, 1.0F, 0.0F, red, green, blue, 225, time);
        }
        box(out, matrix, -1.7F, -1.7F, 6.5F, 1.7F, 1.7F, 9.5F,
                modelScale, 1.0F, 0.0F, red, green, blue, 255, time);

        // The conical core grows forward from the palm; its base never leaves the hand.
        box(out, matrix, -1.35F, -1.35F, 9, 1.35F, 1.35F, 14,
                modelScale, grow, 8.5F, red, green, blue, 255, time);
        box(out, matrix, -0.95F, -0.95F, 14, 0.95F, 0.95F, 19,
                modelScale, grow, 8.5F, red, green, blue, 250, time);
        box(out, matrix, -0.12F, -0.12F, 19, 0.12F, 0.12F, 23,
                modelScale, grow, 8.5F, 245, 252, 255, 255, time);

        // Two animated helical energy bands around the core.
        for (int strand = 0; strand < 2; strand++) {
            float phase = strand * (float)Math.PI;
            for (int i = 0; i < 18; i++) {
                float t0 = i / 18.0F;
                float t1 = (i + 1) / 18.0F;
                float a0 = time * 0.045F + t0 * (float)Math.PI * 4.0F + phase;
                float a1 = time * 0.045F + t1 * (float)Math.PI * 4.0F + phase;
                float z0 = 9.0F + 10.0F * t0;
                float z1 = 9.0F + 10.0F * t1;
                float radius0 = 1.75F * (1.0F - t0 * 0.82F);
                float radius1 = 1.75F * (1.0F - t1 * 0.82F);
                float x0 = (float)Math.cos(a0) * radius0;
                float y0 = (float)Math.sin(a0) * radius0;
                float x1 = (float)Math.cos(a1) * radius1;
                float y1 = (float)Math.sin(a1) * radius1;
                lineBox(out, matrix, x0, y0, z0, x1, y1, z1, 0.075F,
                        modelScale, grow, red, green, blue, time);
            }
        }

        // Short lightning branches around the outer edge.
        for (int i = 0; i < 8; i++) {
            float a = i * (float)Math.PI / 4.0F + time * 0.025F;
            float z = 10.0F + (i % 4) * 2.2F;
            float x = (float)Math.cos(a) * 2.0F;
            float y = (float)Math.sin(a) * 2.0F;
            lineBox(out, matrix, x, y, z, x * 1.45F, y * 1.45F + 0.25F, z + 0.8F,
                    0.055F, modelScale, grow, 230, 248, 255, time);
        }
        pose.popPose();
    }

    private static void lineBox(VertexConsumer out, Matrix4f m, float x0, float y0, float z0,
                                float x1, float y1, float z1, float width, float modelScale,
                                float grow, int r, int g, int b, float time) {
        float dx = x1 - x0, dy = y1 - y0;
        float len = (float)Math.sqrt(dx * dx + dy * dy);
        float angle = (float)Math.atan2(dy, dx);
        float cx = (x0 + x1) * 0.5F, cy = (y0 + y1) * 0.5F, cz = (z0 + z1) * 0.5F;
        float half = Math.max(width, len * 0.5F);
        box(out, m, -half, -width, -0.10F, half, width, 0.10F,
                modelScale, grow, 8.5F, r, g, b, 245, time,
                cx, cy, cz, angle);
    }

    private static void box(VertexConsumer out, Matrix4f m, float x0, float y0, float z0,
                            float x1, float y1, float z1, float modelScale, float grow,
                            float anchorZ, int r, int g, int b, int alpha, float time) {
        box(out, m, x0, y0, z0, x1, y1, z1, modelScale, grow, anchorZ,
                r, g, b, alpha, time, 0, 0, 0, 0);
    }

    private static void box(VertexConsumer out, Matrix4f m, float x0, float y0, float z0,
                            float x1, float y1, float z1, float modelScale, float grow,
                            float anchorZ, int r, int g, int b, int alpha, float time,
                            float offsetX, float offsetY, float offsetZ, float rotationZ) {
        float[][] p = {
                {x0,y0,z0},{x1,y0,z0},{x1,y1,z0},{x0,y1,z0},
                {x0,y0,z1},{x1,y0,z1},{x1,y1,z1},{x0,y1,z1}
        };
        int[][] faces = {{0,3,2,1},{4,5,6,7},{0,1,5,4},{3,7,6,2},{0,4,7,3},{1,2,6,5}};
        float shimmer = 0.94F + 0.06F * (float)Math.sin(time * 0.08F);
        for (int[] face : faces) {
            put(out,m,p[face[0]],modelScale,grow,anchorZ,r,g,b,alpha,0,1,offsetX,offsetY,offsetZ,rotationZ,shimmer);
            put(out,m,p[face[1]],modelScale,grow,anchorZ,r,g,b,alpha,1,1,offsetX,offsetY,offsetZ,rotationZ,shimmer);
            put(out,m,p[face[2]],modelScale,grow,anchorZ,r,g,b,alpha,1,0,offsetX,offsetY,offsetZ,rotationZ,shimmer);
            put(out,m,p[face[3]],modelScale,grow,anchorZ,r,g,b,alpha,0,0,offsetX,offsetY,offsetZ,rotationZ,shimmer);
        }
    }

    private static void put(VertexConsumer out, Matrix4f m, float[] p, float modelScale,
                            float grow, float anchorZ, int r, int g, int b, int alpha,
                            float u, float v, float ox, float oy, float oz,
                            float rotationZ, float shimmer) {
        float x = p[0], y = p[1], z = p[2];
        float c = (float)Math.cos(rotationZ), s = (float)Math.sin(rotationZ);
        float rx = x * c - y * s, ry = x * s + y * c;
        x = (rx + ox) * modelScale;
        y = (ry + oy) * modelScale;
        z = (anchorZ + (z + oz - anchorZ) * grow) * modelScale;
        out.addVertex(m, x / 16.0F, y / 16.0F, z / 16.0F)
                .setColor(r, g, b, Math.min(255, (int)(alpha * shimmer)))
                .setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0x00F000F0)
                .setNormal(0.0F, 0.0F, 1.0F);
    }
}
