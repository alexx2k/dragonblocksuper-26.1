package com.alex2k.dragonblocksuper.client.gui;

import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Original 7 by 7 icons, drawn from rows so they need no texture and take any tint. */
public enum PixelIcon {
    STRENGTH(".#.#.#.", ".######", "#######", "#######", "#######", ".#####.", "..###.."),
    VITALITY(".##.##.", "#######", "#######", "#######", ".#####.", "..###..", "...#..."),
    SPIRIT("...#...", "..##...", "..###..", ".####.#", "###.###", "##...##", ".#####."),
    AGILITY("#..#...", ".#..#..", "..#..#.", "...#..#", "..#..#.", ".#..#..", "#..#..."),
    CONTROL("..###..", ".#...#.", "#..#..#", "#.###.#", "#..#..#", ".#...#.", "..###.."),
    WILLPOWER("...#...", "...#...", ".#####.", "##.#.##", ".#####.", "...#...", "...#..."),
    CAPSULE("...#...", "..###..", ".#####.", ".......", ".#####.", ".#####.", "..###.."),
    FLIGHT("...#...", "..###..", ".#.#.#.", "...#...", "..#.#..", ".......", "#.#.#.#"),
    DODGE("....##.", "##..##.", "...###.", ".#####.", "...##..", "##.#.#.", "..#...#"),
    BLOCK("##...##", "##...##", "###.###", "###.###", ".##.##.", ".##.##.", "..#.#.."),
    CHECK(".......", "......#", ".....##", "#...##.", "##.##..", ".###...", "..#...."),
    ARROW("...#...", "..###..", ".#####.", "#######", "..###..", "..###..", "..###.."),
    LOCK("..###..", ".#...#.", ".#...#.", "#######", "###.###", "###.###", "#######");

    public static final int SIZE = 7;
    private final String[] rows;

    PixelIcon(String... rows) {
        this.rows = rows;
    }

    public void draw(GuiGraphicsExtractor g, int x, int y, int color) {
        for (int row = 0; row < rows.length; row++) {
            String line = rows[row];
            int start = -1;
            for (int column = 0; column <= line.length(); column++) {
                boolean set = column < line.length() && line.charAt(column) == '#';
                if (set && start < 0) {
                    start = column;
                } else if (!set && start >= 0) {
                    g.fill(x + start, y + row, x + column, y + row + 1, color);
                    start = -1;
                }
            }
        }
    }
}
