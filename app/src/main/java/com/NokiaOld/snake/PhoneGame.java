package com.NokiaOld.snake;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Random;

/** A rectangular, pixel-grid game shared by the handset displays. */
final class PhoneGame {
    static final int WIDTH = 18, HEIGHT = 10;
    private static final int[] DX = {0, 1, 0, -1}, DY = {-1, 0, 1, 0};
    private final Random random;
    private final ArrayList<Integer> body = new ArrayList<>();
    private final ArrayDeque<Integer> turns = new ArrayDeque<>();
    int direction, food, score, phase;
    final BossHazard boss = new BossHazard(WIDTH, HEIGHT);

    PhoneGame() { this(new Random()); }
    PhoneGame(Random random) { this.random = random; reset(); }
    static int cell(int x, int y) { return y * WIDTH + x; }
    static int x(int c) { return c % WIDTH; }
    static int y(int c) { return c / WIDTH; }

    void reset() {
        boss.reset();
        body.clear();
        for (int i = 0; i < 4; i++) body.add(cell(5 - i, 5));
        turns.clear();
        direction = Game.RIGHT;
        food = cell(12, 3);
        score = 0;
        phase = Game.READY;
    }
    void toggle() {
        if (phase == Game.OVER || phase == Game.WON) reset();
        phase = phase == Game.RUNNING ? Game.PAUSED : Game.RUNNING;
    }
    boolean turn(int dir) {
        if (phase != Game.RUNNING || dir < 0 || dir > 3 || turns.size() >= 2) return false;
        int last = turns.isEmpty() ? direction : turns.peekLast();
        if (dir == last || (dir + 2) % 4 == last) return false;
        turns.addLast(dir);
        return true;
    }
    private int neighbor(int c, int dir) {
        int nx = x(c) + DX[dir], ny = y(c) + DY[dir];
        return nx < 0 || nx >= WIDTH || ny < 0 || ny >= HEIGHT ? -1 : cell(nx, ny);
    }
    private boolean blocked(int c) {
        if (c < 0) return true;
        int length = body.size() - (c == food ? 0 : 1);
        for (int i = 0; i < length; i++) if (body.get(i) == c) return true;
        return false;
    }
    void tick() {
        if (phase != Game.RUNNING) return;
        if (!turns.isEmpty()) direction = turns.removeFirst();
        int next = neighbor(body.get(0), direction);
        if (next == boss.cell() || blocked(next)) { phase = Game.OVER; return; }
        body.add(0, next);
        if (next != food) body.remove(body.size() - 1);
        else {
            score += 10;
            if (body.size() == WIDTH * HEIGHT - (boss.active() ? 1 : 0)) { food = -1; phase = Game.WON; return; }
            ArrayList<Integer> free = new ArrayList<>();
            for (int c = 0; c < WIDTH * HEIGHT; c++) if (!body.contains(c) && c != boss.cell()) free.add(c);
            food = free.get(random.nextInt(free.size()));
        }
        if (phase == Game.RUNNING) boss.advance(c -> c == food || body.contains(c));
    }

    /** Uses a shortest available route to the food for the unattended scene. */
    void autoTick() {
        if (phase != Game.RUNNING) { reset(); toggle(); return; }
        int start = body.get(0), count = WIDTH * HEIGHT;
        int[] first = new int[count], queue = new int[count];
        boolean[] seen = new boolean[count];
        int read = 0, write = 0, chosen = -1;
        queue[write++] = start;
        seen[start] = true;
        while (read < write && chosen < 0) {
            int at = queue[read++];
            for (int d = 0; d < 4; d++) {
                if (at == start && (d + 2) % 4 == direction) continue;
                int n = neighbor(at, d);
                if (n < 0 || seen[n] || blocked(n)) continue;
                seen[n] = true;
                first[n] = at == start ? d : first[at];
                if (n == food) { chosen = first[n]; break; }
                queue[write++] = n;
            }
        }
        if (chosen < 0) for (int d = 0; d < 4; d++) {
            if ((d + 2) % 4 != direction && !blocked(neighbor(start, d))) { chosen = d; break; }
        }
        if (chosen >= 0) turn(chosen);
        tick();
    }
    void enableBoss() { boss.enable(c -> c == food || body.contains(c)); }
    int interval() {
        int normal = Math.max(100, 200 - score / 10 * 5);
        return boss.active() ? Math.max(55, normal * 2 / 3) : normal;
    }
    int[] cells() {
        int[] result = new int[body.size()];
        for (int i = 0; i < result.length; i++) result[i] = body.get(i);
        return result;
    }
    void restore(int[] cells, int dir, int savedFood, int savedScore, int savedPhase) {
        if (cells == null || cells.length < 1 || cells.length > WIDTH * HEIGHT || dir < 0 || dir > 3) return;
        for (int c : cells) if (c < 0 || c >= WIDTH * HEIGHT) return;
        boss.reset();
        body.clear();
        for (int c : cells) body.add(c);
        turns.clear();
        direction = dir; food = savedFood; score = savedScore;
        phase = savedPhase == Game.RUNNING ? Game.PAUSED : savedPhase;
    }
}
