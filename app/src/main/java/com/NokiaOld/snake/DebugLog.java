package com.NokiaOld.snake;

import java.text.SimpleDateFormat;
import java.util.ArrayDeque;
import java.util.Date;
import java.util.Locale;

/** Bounded, in-memory session log. Player profile details are never recorded. */
final class DebugLog {
    private final ArrayDeque<String> lines = new ArrayDeque<>();
    private final SimpleDateFormat clock = new SimpleDateFormat("HH:mm:ss", Locale.ROOT);
    boolean verbose;

    void event(String message) {
        if (lines.size() == 150) lines.removeFirst();
        lines.addLast(clock.format(new Date()) + "  " + message);
    }

    void detail(String message) { if (verbose) event(message); }
    void clear() { lines.clear(); }

    String contents() {
        if (lines.isEmpty()) return "Console is empty.";
        StringBuilder out = new StringBuilder();
        for (String line : lines) out.append(line).append('\n');
        return out.toString();
    }
}
