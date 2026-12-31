package com.alex2k.dragonblocksuper.move;

import java.util.function.Consumer;

/** The mod's own four kinds of attack. */
public final class MoveShapes {
    public static final MoveShape BLAST = of(MoveStyle.BLAST, KiAttacks::blast);
    public static final MoveShape WAVE = of(MoveStyle.WAVE, KiAttacks::wave);
    public static final MoveShape BOMB = of(MoveStyle.BOMB, KiAttacks::bomb);
    public static final MoveShape BURST = of(MoveStyle.BURST, KiAttacks::burst);

    private MoveShapes() {
    }

    public static MoveShape of(MoveStyle style, Consumer<MoveRelease> action) {
        return new MoveShape() {
            @Override
            public MoveStyle style() {
                return style;
            }

            @Override
            public void release(MoveRelease release) {
                action.accept(release);
            }
        };
    }
}
