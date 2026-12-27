package com.NokiaOld.snake;

/** A separate game instance keeps the opening demonstration out of the player's score. */
final class IntroSequence {
    static final int STEP_MS = 300;
    private final Game demo = new Game();
    private int steps;

    IntroSequence() {
        demo.toggle();
    }

    Game.Snapshot snapshot() { return demo.snapshot(); }

    boolean advance() {
        if (steps == 4) demo.turn(Game.UP);
        demo.tick();
        steps++;
        return demo.score >= 10 || demo.phase != Game.RUNNING || steps >= 10;
    }
}
