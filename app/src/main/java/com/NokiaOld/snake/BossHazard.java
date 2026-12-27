package com.NokiaOld.snake;

import java.util.function.IntPredicate;

/** A moving obstacle that follows the edge of the board. */
final class BossHazard {
    private final int[] perimeter;
    private int index = -1, ticks;

    BossHazard(int width, int height) {
        perimeter = new int[2 * width + 2 * height - 4];
        int i = 0;
        for (int x = 0; x < width; x++) perimeter[i++] = x;
        for (int y = 1; y < height; y++) perimeter[i++] = y * width + width - 1;
        for (int x = width - 2; x >= 0; x--) perimeter[i++] = (height - 1) * width + x;
        for (int y = height - 2; y > 0; y--) perimeter[i++] = y * width;
    }

    void reset() { index = -1; ticks = 0; }
    int cell() { return index < 0 ? -1 : perimeter[index]; }
    boolean active() { return index >= 0; }
    void enable(IntPredicate unavailable) {
        for (int i = 0; i < perimeter.length; i++) {
            if (!unavailable.test(perimeter[i])) { index = i; ticks = 0; return; }
        }
    }
    void restore(int cell) {
        reset();
        for (int i = 0; i < perimeter.length; i++)
            if (perimeter[i] == cell) { index = i; return; }
    }
    void advance(IntPredicate unavailable) {
        if (!active() || ++ticks % 2 != 0) return;
        int next = (index + 1) % perimeter.length;
        if (!unavailable.test(perimeter[next])) index = next;
    }
}
