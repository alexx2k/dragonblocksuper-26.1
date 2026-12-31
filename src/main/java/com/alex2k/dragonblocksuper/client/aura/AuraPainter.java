package com.alex2k.dragonblocksuper.client.aura;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.Arrays;
import java.util.function.Consumer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import net.minecraft.util.Util;
import org.joml.Matrix3x2f;

/** Draws aura flames in 2D: behind the character creator preview, and faintly at the edges in first person. */
public final class AuraPainter {
    private AuraPainter() {
    }

    /** A character standing with their feet at (footX, footY), clipped to the given box. */
    public static void preview(GuiGraphicsExtractor g, int color, int footX, int footY, float pixelsPerBlock,
                               int x0, int y0, int x1, int y1) {
        float time = seconds();
        var canvas = new Canvas();
        AuraShape shape = AuraShape.at(AuraRenderer.BASE_REFINEMENT);
        new AuraMesh((x, y, depth, argb) -> canvas.vertex(footX + x * pixelsPerBlock, footY - y * pixelsPerBlock, argb))
                .draw(shape, color, 0.85F, time, 1);
        canvas.submit(g, x0, y0, x1, y1);
    }

    /** Draws anything made of the same flames, clipped to a box. The sink takes screen positions and ignores depth. */
    public static void paint(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, Consumer<AuraMesh.Sink> drawing) {
        var canvas = new Canvas();
        drawing.accept((x, y, depth, argb) -> canvas.vertex(x, y, argb));
        canvas.submit(g, x0, y0, x1, y1);
    }

    /**
     * Small flames licking up from the lower left and right edges, so your own aura is felt without covering the
     * view. Nothing is drawn near the middle of the screen.
     */
    static void edges(GuiGraphicsExtractor g, int color, float strength, float refinement, float surge, float time) {
        int width = g.guiWidth();
        int height = g.guiHeight();
        float raw = 1.0F - refinement;
        float reach = height * (0.22F + 0.18F * raw) * (1.0F + 0.30F * surge);
        float spread = width * (0.09F + 0.05F * raw);
        float alpha = strength * (0.34F + 0.14F * raw + 0.18F * surge);
        int strip = (int) Math.ceil(spread + width * 0.04F);
        for (int side = 0; side < 2; side++) {
            var canvas = new Canvas();
            for (int i = 0; i < 9; i++) {
                float position = i / 8.0F;
                float phase = i * 2.4F + side * 1.7F;
                float flicker = 0.75F + 0.25F * (float) Math.sin(time * (7.0F + i % 3) + phase);
                float inward = position * spread;
                float tall = reach * (1.0F - 0.7F * position) * (i % 2 == 0 ? 1.0F : 0.65F) * flicker;
                float half = width * 0.019F;
                float sway = (float) Math.sin(time * 4.0F + phase) * half * 0.6F;
                float x = side == 0 ? inward : width - inward;
                float tip = x + (side == 0 ? sway + half * 0.5F : sway - half * 0.5F);
                float fade = alpha * (1.0F - 0.4F * position);
                canvas.flame(x, height + 2, half, tip, height - tall, color, fade);
                // A pale core keeps the flame readable against grass and sky.
                canvas.flame(x, height + 2, half * 0.45F, tip, height - tall * 0.65F, AuraMesh.lighten(color, 0.6F),
                        fade);
            }
            canvas.submit(g, side == 0 ? 0 : width - strip, 0, side == 0 ? strip : width, height);
        }
    }

    public static float seconds() {
        return (Util.getMillis() % 3_600_000L) / 1000.0F;
    }

    /** Collects coloured quads and hands them to the GUI as one element. */
    private static final class Canvas {
        private float[] points = new float[3072];
        private int[] colors = new int[1536];
        private final float[] quadX = new float[4];
        private final float[] quadY = new float[4];
        private final int[] quadColor = new int[4];
        private int corner;
        private int count;

        private void vertex(float x, float y, int argb) {
            quadX[corner] = x;
            quadY[corner] = y;
            quadColor[corner] = argb;
            if (++corner == 4) {
                corner = 0;
                triangle(0, 1, 2);
                triangle(2, 3, 0);
            }
        }

        private void flame(float x, float base, float half, float tipX, float tipY, int color, float alpha) {
            int solid = (int) (Math.clamp(alpha, 0.0F, 1.0F) * 255) << 24 | color;
            vertex(x - half, base, solid);
            vertex(tipX, tipY, color);
            vertex(tipX, tipY, color);
            vertex(x + half, base, solid);
        }

        /** The GUI culls back faces, so every triangle is wound the way vanilla winds its rectangles. */
        private void triangle(int a, int b, int c) {
            float cross = (quadX[b] - quadX[a]) * (quadY[c] - quadY[a]) - (quadY[b] - quadY[a]) * (quadX[c] - quadX[a]);
            if (cross == 0.0F) {
                return;
            }
            add(a);
            add(cross < 0.0F ? b : c);
            add(cross < 0.0F ? c : b);
            add(cross < 0.0F ? c : b);
        }

        private void add(int index) {
            if (count == colors.length) {
                colors = Arrays.copyOf(colors, count * 2);
                points = Arrays.copyOf(points, count * 4);
            }
            points[count * 2] = quadX[index];
            points[count * 2 + 1] = quadY[index];
            colors[count++] = quadColor[index];
        }

        private void submit(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1) {
            if (count == 0) {
                return;
            }
            var pose = new Matrix3x2f(g.pose());
            var area = new ScreenRectangle(x0, y0, x1 - x0, y1 - y0).transformMaxBounds(pose);
            g.submitGuiElementRenderState(new Flames(pose, points, colors, count, area));
        }
    }

    private record Flames(Matrix3x2f pose, float[] points, int[] colors, int count, ScreenRectangle area)
            implements GuiElementRenderState {
        @Override
        public void buildVertices(VertexConsumer buffer) {
            for (int i = 0; i < count; i++) {
                buffer.addVertexWith2DPose(pose, points[i * 2], points[i * 2 + 1]).setColor(colors[i]);
            }
        }

        @Override
        public RenderPipeline pipeline() {
            return RenderPipelines.GUI;
        }

        @Override
        public TextureSetup textureSetup() {
            return TextureSetup.noTexture();
        }

        @Override
        public ScreenRectangle scissorArea() {
            return area;
        }

        @Override
        public ScreenRectangle bounds() {
            return area;
        }
    }
}
