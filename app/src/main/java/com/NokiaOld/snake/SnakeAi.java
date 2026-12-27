package com.NokiaOld.snake;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Local, deterministic Snake planners. No network or training data is required. */
final class SnakeAi {
    static final int PRO = 1, PREMIUM = 2, ULTRA = 3;
    private static final int N = Game.SIZE * Game.SIZE;
    private static final int[] DX = {0, 1, 0, -1}, DZ = {-1, 0, 1, 0};
    private static final int[] CYCLE = new int[N];
    static {
        int index = 0;
        for (int x = 0; x < Game.SIZE; x++) CYCLE[Game.cell(x, 0)] = index++;
        for (int z = 1; z < Game.SIZE; z++) {
            if ((z & 1) == 1) {
                for (int x = Game.SIZE - 1; x >= 1; x--) CYCLE[Game.cell(x, z)] = index++;
            } else {
                for (int x = 1; x < Game.SIZE; x++) CYCLE[Game.cell(x, z)] = index++;
            }
        }
        for (int z = Game.SIZE - 1; z >= 1; z--) CYCLE[Game.cell(0, z)] = index++;
    }

    private static int neighbor(int cell, int dir) {
        int x = Game.x(cell) + DX[dir], z = Game.z(cell) + DZ[dir];
        return x < 0 || x >= Game.SIZE || z < 0 || z >= Game.SIZE ? -1 : Game.cell(x, z);
    }
    private static int distance(int from, int to) { return (CYCLE[to] - CYCLE[from] + N) % N; }
    private static boolean legal(Game.Snapshot s, int cell) {
        if (cell < 0 || cell == s.bossCell) return false;
        int limit = s.cells.length - (cell == s.food ? 0 : 1);
        for (int i = 0; i < limit; i++) if (s.cells[i] == cell) return false;
        return true;
    }
    private static boolean ordered(int[] body) {
        int total = 0;
        for (int i = body.length - 1; i > 0; i--) {
            int d = distance(body[i], body[i - 1]);
            if (d == 0 || (total += d) >= N) return false;
        }
        return true;
    }
    private static int cycleMove(Game.Snapshot s) {
        if (!ordered(s.cells) || s.food < 0) return -1;
        int head = s.cells[0], tail = s.cells[s.cells.length - 1];
        int gap = distance(head, tail), foodDistance = distance(head, s.food);
        int best = -1, progress = 0;
        for (int d = 0; d < 4; d++) {
            if ((d + 2) % 4 == s.direction) continue;
            int next = neighbor(head, d);
            if (!legal(s, next)) continue;
            int advance = distance(head, next);
            boolean fits = advance < gap || (next == tail && next != s.food);
            if (fits && advance <= foodDistance && advance > progress) {
                best = d; progress = advance;
            }
        }
        return best;
    }

    /** Shortest path with the present body treated as occupied, allowing the tail to move. */
    private static List<Integer> path(Game.Snapshot s, int first) {
        int[] parent = new int[N];
        Arrays.fill(parent, -1);
        for (int i = 0; i < s.cells.length - 1; i++) parent[s.cells[i]] = -2;
        if (s.bossCell >= 0) parent[s.bossCell] = -2;
        int[] queue = new int[N];
        int read = 0, write = 0;
        queue[write++] = first;
        parent[first] = first;
        while (read < write && parent[s.food] == -1) {
            int at = queue[read++];
            for (int d = 0; d < 4; d++) {
                int next = neighbor(at, d);
                if (next >= 0 && parent[next] == -1) {
                    parent[next] = at; queue[write++] = next;
                }
            }
        }
        if (parent[s.food] == -1 || parent[s.food] == -2) return null;
        ArrayList<Integer> result = new ArrayList<>();
        for (int at = s.food; ; at = parent[at]) {
            result.add(at);
            if (at == first) break;
        }
        java.util.Collections.reverse(result);
        return result;
    }

    /** Evaluates free space and tail access after following a proposed route. */
    private static int spaceAfter(Game.Snapshot s, List<Integer> route) {
        ArrayDeque<Integer> body = new ArrayDeque<>();
        for (int c : s.cells) body.addLast(c);
        for (int c : route) {
            boolean grow = c == s.food;
            if (!grow) body.removeLast();
            if (body.contains(c)) return -1;
            body.addFirst(c);
        }
        boolean[] blocked = new boolean[N], seen = new boolean[N];
        int head = body.getFirst(), tail = body.getLast();
        for (int c : body) blocked[c] = true;
        blocked[tail] = false;
        if (s.bossCell >= 0) blocked[s.bossCell] = true;
        int[] queue = new int[N];
        int read = 0, write = 0;
        queue[write++] = head; seen[head] = true;
        while (read < write) {
            int at = queue[read++];
            for (int d = 0; d < 4; d++) {
                int next = neighbor(at, d);
                if (next >= 0 && !blocked[next] && !seen[next]) {
                    seen[next] = true; queue[write++] = next;
                }
            }
        }
        return seen[tail] ? write : -1;
    }

    static int choose(Game.Snapshot s, int tier) {
        if (tier < PRO || s.food < 0 || s.cells.length == 0) return s.direction;
        if (tier == ULTRA) {
            int cycle = cycleMove(s);
            if (cycle >= 0) return cycle;
        }
        int best = -1, fallback = -1, shortest = Integer.MAX_VALUE, bestSpace = -2;
        for (int d = 0; d < 4; d++) {
            if ((d + 2) % 4 == s.direction) continue;
            int next = neighbor(s.cells[0], d);
            if (!legal(s, next)) continue;
            int area = spaceAfter(s, java.util.Collections.singletonList(next));
            if (area > bestSpace) { bestSpace = area; fallback = d; }
            List<Integer> route = path(s, next);
            if (route == null) continue;
            if (tier >= PREMIUM && spaceAfter(s, route) < 0 && route.size() < N - s.cells.length) continue;
            if (route.size() < shortest) { shortest = route.size(); best = d; }
        }
        return best >= 0 ? best : fallback >= 0 ? fallback : s.direction;
    }
}
