package com.alex2k.dragonblocksuper.item.storage;

/** The capsule tiers. The order is sent to clients when a capsule opens. */
public enum CapsuleSize {
    SMALL(3, 3),
    MEDIUM(9, 2),
    LARGE(9, 3);

    private final int columns;
    private final int rows;

    CapsuleSize(int columns, int rows) {
        this.columns = columns;
        this.rows = rows;
    }

    public int columns() {
        return columns;
    }

    public int rows() {
        return rows;
    }

    public int slots() {
        return columns * rows;
    }
}
