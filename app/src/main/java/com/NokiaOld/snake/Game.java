package com.NokiaOld.snake;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Random;

/** Game rules. All mutation is confined to the main thread. */
final class Game {
    static final int SIZE = 12;
    static final int UP = 0, RIGHT = 1, DOWN = 2, LEFT = 3;
    static final int READY = 0, RUNNING = 1, PAUSED = 2, OVER = 3, WON = 4;
    private static final int[] DX = {0, 1, 0, -1};
    private static final int[] DZ = {-1, 0, 1, 0};
    private final Random random;
    private final ArrayList<Integer> body = new ArrayList<>();
    private final ArrayDeque<Integer> turns = new ArrayDeque<>();
    int direction, food, score, phase;
    final BossHazard boss = new BossHazard(SIZE, SIZE);

    Game() { this(new Random()); }
    Game(Random random) {
        this.random = random;
        reset();
    }

    static int cell(int x, int z) { return z * SIZE + x; }
    static int x(int cell) { return cell % SIZE; }
    static int z(int cell) { return cell / SIZE; }

    void reset() {
        boss.reset();
        body.clear();
        for (int i = 0; i < 4; i++) body.add(cell(5 - i, 6));
        turns.clear();
        direction = RIGHT;
        food = cell(9, 4);
        score = 0;
        phase = READY;
    }

    void toggle() {
        if (phase == READY || phase == PAUSED) phase = RUNNING;
        else if (phase == RUNNING) phase = PAUSED;
        else { reset(); phase = RUNNING; }
    }

    boolean turn(int next) {
        if (phase != RUNNING && phase != READY) return false;
        if (next < 0 || next > 3 || turns.size() >= 2) return false;
        int previous = turns.isEmpty() ? direction : turns.peekLast();
        if (next != previous && (next + 2) % 4 != previous) {
            turns.addLast(next);
            return true;
        }
        return false;
    }

    void tick() {
        if (phase != RUNNING) return;
        if (!turns.isEmpty()) direction = turns.removeFirst();
        int head = body.get(0);
        int nx = x(head) + DX[direction], nz = z(head) + DZ[direction];
        if (nx < 0 || nx >= SIZE || nz < 0 || nz >= SIZE) {
            phase = OVER;
            return;
        }
        int next = cell(nx, nz);
        if (next == boss.cell()) { phase = OVER; return; }
        boolean grow = next == food;
        int occupied = body.size() - (grow ? 0 : 1);
        for (int i = 0; i < occupied; i++) {
            if (body.get(i) == next) { phase = OVER; return; }
        }
        body.add(0, next);
        if (!grow) body.remove(body.size() - 1);
        else {
            score += 10;
            if (body.size() == SIZE * SIZE - (boss.active() ? 1 : 0)) { food = -1; phase = WON; }
            else placeFood();
        }
        if (phase == RUNNING) boss.advance(c -> c == food || body.contains(c));
    }

    private void placeFood() {
        ArrayList<Integer> free = new ArrayList<>();
        for (int i = 0; i < SIZE * SIZE; i++) if (!body.contains(i) && i != boss.cell()) free.add(i);
        food = free.get(random.nextInt(free.size()));
    }

    void enableBoss() { boss.enable(c -> c == food || body.contains(c)); }
    int intervalMillis() {
        int normal = Math.max(90, 190 - (score / 10) * 6);
        return boss.active() ? Math.max(55, normal * 2 / 3) : normal;
    }

    Snapshot snapshot() {
        int[] cells = new int[body.size()];
        for (int i = 0; i < cells.length; i++) cells[i] = body.get(i);
        return new Snapshot(cells, direction, food, score, phase, boss.cell());
    }

    void restore(int[] cells, int dir, int savedFood, int savedScore, int savedPhase) {
        if (cells == null || cells.length < 1 || cells.length > SIZE * SIZE
                || dir < 0 || dir > 3) return;
        for (int c : cells) if (c < 0 || c >= SIZE * SIZE) return;
        body.clear();
        for (int c : cells) body.add(c);
        turns.clear();
        boss.reset();
        direction = dir;
        food = savedFood;
        score = savedScore;
        phase = savedPhase == RUNNING ? PAUSED : savedPhase;
    }

    static final class Snapshot {
        final int[] cells;
        final int direction, food, score, phase, bossCell;
        Snapshot(int[] cells, int direction, int food, int score, int phase, int bossCell) {
            this.bossCell = bossCell;
            this.cells = cells;
            this.direction = direction;
            this.food = food;
            this.score = score;
            this.phase = phase;
        }
    }
}
