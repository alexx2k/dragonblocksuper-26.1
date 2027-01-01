package com.alex2k.dragonblocksuper.move;

import java.util.function.Consumer;

/** The mod's own kinds of attack. */
public final class MoveShapes {
    public static final MoveShape BLAST = of(MoveStyle.BLAST, KiAttacks::blast);
    public static final MoveShape WAVE = of(MoveStyle.WAVE, KiAttacks::wave);
    public static final MoveShape BOMB = of(MoveStyle.BOMB, KiAttacks::bomb);
    public static final MoveShape BURST = of(MoveStyle.BURST, KiAttacks::burst);

    public static final MoveShape FLASH = of(MoveStyle.FLASH, KiAttacks::flash);
    public static final MoveShape DISC = of(MoveStyle.DISC, KiAttacks::disc);
    /** A bolt every few ticks, from each hand in turn. */
    public static final MoveShape BARRAGE = new MoveShape() {
        @Override
        public MoveStyle style() {
            return MoveStyle.BARRAGE;
        }

        @Override
        public void release(MoveRelease release) {
        }

        @Override
        public void tick(MoveRelease release, int since) {
            if (since % KiAttacks.BARRAGE_GAP == 1 && since / KiAttacks.BARRAGE_GAP < KiAttacks.BARRAGE_BOLTS) {
                KiAttacks.barrageBolt(release, since / KiAttacks.BARRAGE_GAP);
            }
        }
    };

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
