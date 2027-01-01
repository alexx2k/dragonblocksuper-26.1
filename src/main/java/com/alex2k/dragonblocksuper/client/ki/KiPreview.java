package com.alex2k.dragonblocksuper.client.ki;

import com.alex2k.dragonblocksuper.client.pole.PoleArms;
import com.alex2k.dragonblocksuper.client.aura.AuraPainter;
import com.alex2k.dragonblocksuper.client.guard.GuardPose;
import com.alex2k.dragonblocksuper.move.MoveCast;
import com.alex2k.dragonblocksuper.move.MoveStyle;
import com.alex2k.dragonblocksuper.move.MoveTrim;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Moves shown in menus and on the HUD, drawn with the same flames and poses as in the world. */
public final class KiPreview {
    private static final float MODEL_SCALE = 0.9375F / 16;
    private static final int PAUSE = 16;
    private static final int NUMBERS = 84;

    private KiPreview() {
    }

    /** Lets flames be measured in blocks around a point on screen. */
    private static void paint(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, float x, float y, float scale,
                              Consumer<KiFlames> drawing) {
        AuraPainter.paint(g, x0, y0, x1, y1, sink -> drawing.accept(new KiFlames(
                (px, py, depth, argb) -> sink.vertex(x + px * scale, y + py * scale, 0, argb))));
    }

    /** A small sign for a kind of move, in its own colours. */
    public static void icon(GuiGraphicsExtractor g, int x, int y, int size, MoveStyle style, MoveTrim trim,
                            int color, int core, float alpha) {
        float time = AuraPainter.seconds();
        float middle = size / 2.0F;
        paint(g, x, y, x + size, y + size, x + middle, y + middle, size, flames -> {
            switch (style) {
                case BLAST -> flames.energy(trim, 0.12F, 0, 0.17F, color, core, alpha, time, 3, -1, 0, 0.9F, 0.6F);
                case BOMB -> flames.energy(trim, 0, 0, trim.form() == MoveTrim.Form.ROUND ? 0.31F : 0.24F, color, core,
                        alpha, time, 3, 0, -1, 0.2F, 0.3F);
                case BARRAGE -> {
                    flames.energy(trim, -0.16F, -0.24F, 0.09F, color, core, alpha, time, 3, -1, 0, 0.9F, 0.4F);
                    flames.energy(trim, 0.26F, 0, 0.09F, color, core, alpha, time, 4, -1, 0, 0.9F, 0.4F);
                    flames.energy(trim, 0.0F, 0.25F, 0.09F, color, core, alpha, time, 5, -1, 0, 0.9F, 0.4F);
                }
                case FLASH -> {
                    flames.shell(trim, 0.30F, color, core, alpha, 0.9F, 1, time, 3);
                    flames.glow(0, 0, 0.30F, core, alpha);
                }
                case DISC -> flames.blade(0, 0, 0.40F, 0.42F, color, core, alpha, time);
                case BURST -> flames.shell(trim, 0.36F, color, core, alpha, 0.35F, 1, time, 3);
                case WAVE -> {
                    // From the left edge to the ball at its head.
                    AuraPainter.paint(g, x, y, x + size, y + size, sink -> new KiFlames(
                            (px, py, depth, argb) -> sink.vertex(x + px * size, y + middle + py * size, 0, argb))
                            .beam(trim, 0.70F, 0.11F, color, core, alpha, time, 3));
                }
            }
        });
    }

    /**
     * The player performing a move from the side, over and over.
     *
     * @param size radius of the energy in blocks, so an upgrade shows
     * @param tick ticks since the preview opened
     */
    public static void show(GuiGraphicsExtractor g, LocalPlayer player, MoveStyle style, MoveTrim trim, int chargeTicks,
                            float size, int color, int core, float tick, int x0, int y0, int x1, int y1) {
        int charge = style == MoveStyle.BLAST ? 8 : Math.clamp(chargeTicks, 10, 40);
        int after = style.releaseTicks() + (style == MoveStyle.WAVE ? 6 : 14);
        float at = tick % (charge + after + PAUSE);
        boolean released = at >= charge;
        float since = released ? at - charge : at;
        float leaving = since - (style.releaseTicks() - (style == MoveStyle.BLAST ? 3 : 4));
        float amount = released ? 1 - Mth.clamp(leaving / 4, 0, 1) : Mth.clamp(at / 4, 0, 1);
        CastFrame frame = amount <= 0 ? null
                : new CastFrame(style, released, since, CastFrame.ease(amount), true, false);

        // Big moves are shown from further away.
        float scale = switch (style) {
            case BLAST, BARRAGE -> 30;
            case FLASH -> 24;
            case DISC -> 25;
            case WAVE -> 27;
            case BOMB -> 17;
            case BURST -> 15;
        };
        // The right side is left to the numbers.
        float footX = style == MoveStyle.BURST ? (x0 + x1 - NUMBERS) / 2.0F : x0 + 34;
        float footY = y1 - (style == MoveStyle.BURST ? 20 : 7);
        g.fill(x0, (int) footY, x1, (int) footY + 1, 0x60000000 | 0x5E86C4);

        var cast = new MoveCast(released ? MoveCast.Phase.RELEASED : MoveCast.Phase.CHARGING, 0, style, charge, size,
                color, core, trim);
        float full = Mth.clamp(at / charge, 0, 1);
        float time = AuraPainter.seconds();
        Runnable fighter = () -> fighter(g, player, frame, scale, footX, footY, x0, y0, x1, y1);
        if (frame != null && !released) {
            // The glow of a burst lies round the body, so it goes behind.
            if (style != MoveStyle.BURST) {
                fighter.run();
            }
            float radius = CastClientEvents.radius(cast, full);
            Vector3f hold = frame.energy(radius);
            paint(g, x0, y0, x1, y1, side(footX, hold, scale), up(footY, hold, scale), scale, flames ->
                    CastClientEvents.draw(flames, cast, frame, 0, 0, radius, full, Math.min(1, frame.amount() * 1.4F),
                            time, 3));
            if (style == MoveStyle.BURST) {
                fighter.run();
            }
            return;
        }
        if (released) {
            release(g, style, trim, frame, since, size, color, core, time, scale, footX, footY, x0, y0, x1, y1, fighter);
        } else {
            fighter.run();
        }
    }

    private static void release(GuiGraphicsExtractor g, MoveStyle style, MoveTrim trim, CastFrame frame, float since,
                                float size, int color, int core, float time, float scale, float footX, float footY,
                                int x0, int y0, int x1, int y1, Runnable fighter) {
        float handsY = footY - 1.35F * scale;
        float wall = x1 - NUMBERS - 14;
        switch (style) {
            case BLAST -> {
                fighter.run();
                float start = footX + 0.75F * scale;
                float flight = since * 1.5F * scale;
                float over = (start + flight - wall) / (1.5F * scale);
                if (over < 0) {
                    paint(g, x0, y0, x1, y1, start + flight, handsY, scale, flames ->
                            flames.energy(trim, 0, 0, size * 1.15F, color, core, 1, time, 3, -1, 0, 1.3F, size * 8 + 0.4F));
                } else {
                    shell(g, trim, wall, handsY, size * 4, over, 4, color, core, time, scale, x0, y0, x1, y1);
                }
            }
            case WAVE -> {
                fighter.run();
                float start = footX + 0.75F * scale;
                float fade = Mth.clamp((MoveStyle.WAVE.releaseTicks() - since) / 6, 0, 1);
                float length = Math.min(Math.max(1, (wall - start) / scale - size * 1.4F), since * 2.4F * 0.5F);
                if (fade > 0) {
                    paint(g, x0, y0, x1, y1, start, handsY, scale, flames ->
                            flames.beam(trim, length, size * (0.35F + 0.65F * fade), color, core, fade, time, 3));
                }
            }
            case BOMB -> {
                fighter.run();
                float startY = footY - (2.1F + size) * scale;
                float t = since / 12;
                float endY = footY - size * scale * 0.6F;
                if (t < 1) {
                    paint(g, x0, y0, x1, y1, Mth.lerp(t, footX, wall - 48), Mth.lerp(t, startY, endY), scale,
                            flames -> flames.energy(trim, 0, 0, size, color, core, 1, time, 3, -0.8F, -0.6F, 1.1F,
                                    size * 4));
                } else {
                    shell(g, trim, wall - 48, endY, size * 4, since - 12, 9, color, core, time, scale, x0, y0, x1, y1);
                }
            }
            case BARRAGE -> {
                fighter.run();
                float start = footX + 0.75F * scale;
                for (int bolt = 0; bolt < 10; bolt++) {
                    float age = since - 1 - bolt * 3;
                    if (age < 0) {
                        break;
                    }
                    int seed = bolt;
                    float at = start + age * 1.5F * scale;
                    float y = handsY + ((bolt * 7) % 5 - 2) * age * 0.02F * scale;
                    float over = (at - wall) / (1.5F * scale);
                    if (over < 0) {
                        paint(g, x0, y0, x1, y1, at, y, scale, flames -> flames.energy(trim, 0, 0, size * 1.15F, color,
                                core, 1, time, seed, -1, 0, 1.3F, size * 8 + 0.4F));
                    } else if (over < 9) {
                        shell(g, trim, wall, y, size * 3.5F, over, 4, color, core, time, scale, x0, y0, x1, y1);
                    }
                }
            }
            case FLASH -> {
                fighter.run();
                shell(g, trim, footX + 0.4F * scale, footY - 1.75F * scale, 2.4F * size, since, 9, color, core, time,
                        scale, x0, y0, x1, y1);
            }
            case DISC -> {
                fighter.run();
                float startY = footY - 2.35F * scale;
                float flight = since * 1.1F * scale;
                float t = Mth.clamp(flight / (wall - footX), 0, 1);
                float over = (flight - (wall - footX)) / (1.1F * scale);
                float y = Mth.lerp(CastFrame.ease(t), startY, handsY);
                if (over < 0) {
                    paint(g, x0, y0, x1, y1, footX + flight, y, scale, flames -> {
                        flames.energy(trim.with(MoveTrim.Form.ROUND), 0, 0, size * 0.3F, color, core, 0.55F, time, 3, -1, 0,
                                1.3F, size * 4.5F);
                        flames.blade(0, 0, size, 0.16F, color, core, 1, time);
                    });
                } else {
                    shell(g, trim, wall, handsY, size * 3, over, 5, color, core, time, scale, x0, y0, x1, y1);
                }
            }
            case BURST -> {
                shell(g, trim, footX, footY - 0.95F * scale, size, since, 9, color, core, time, scale, x0, y0, x1, y1);
                fighter.run();
            }
        }
    }

    private static void shell(GuiGraphicsExtractor g, MoveTrim trim, float x, float y, float radius, float age, int grow, int color,
                              int core, float time, float scale, int x0, int y0, int x1, int y1) {
        float left = 1 - Mth.clamp(age / grow, 0, 1);
        float over = Math.max(0, age - grow) / 7;
        if (over < 1) {
            paint(g, x0, y0, x1, y1, x, y, scale, flames -> flames.shell(trim,
                    Math.max(0.05F, radius * (1 - left * left + 0.08F * over)), color, core, 1 - over,
                    Mth.clamp(1 - age / (grow * 1.1F), 0, 1), 0.95F, time, 3));
        }
    }

    private static float side(float footX, Vector3f point, float scale) {
        return footX - point.z * MODEL_SCALE * scale;
    }

    private static float up(float footY, Vector3f point, float scale) {
        return footY - (24 - point.y) * MODEL_SCALE * scale;
    }

    /** Seen from their right, facing right across the screen, empty handed. */
    private static void fighter(GuiGraphicsExtractor g, LocalPlayer player, CastFrame frame, float scale,
                                float footX, float footY, int x0, int y0, int x1, int y1) {
        var state = Minecraft.getInstance().getEntityRenderDispatcher().extractEntity(player, 1.0F);
        if (!(state instanceof AvatarRenderState avatar)) {
            return;
        }
        avatar.shadowPieces.clear();
        avatar.outlineColor = 0;
        avatar.nameTag = null;
        avatar.bodyRot = 180;
        avatar.yRot = 0;
        avatar.xRot = 0;
        avatar.walkAnimationSpeed = 0;
        avatar.isCrouching = false;
        avatar.attackTime = 0;
        avatar.setRenderData(GuardPose.RAISE, null);
        PoleArms.drop(avatar);
        CastClientEvents.wear(avatar, frame);
        avatar.rightHandItemState.clear();
        avatar.leftHandItemState.clear();
        // A quarter turn, plus a little so the chest shows.
        var rotation = new Quaternionf().rotateZ(Mth.PI).rotateY(Mth.HALF_PI - 0.22F);
        // The figure is drawn about the middle of its box, so move it to where its feet should be.
        float offX = (footX - (x0 + x1) / 2.0F) / scale;
        float offY = (footY - (y0 + y1) / 2.0F) / scale;
        g.entity(avatar, scale, new Vector3f(offX, offY, 0), rotation, null, x0, y0, x1, y1);
    }
}
