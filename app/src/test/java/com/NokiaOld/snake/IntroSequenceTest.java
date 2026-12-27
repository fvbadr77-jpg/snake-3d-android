package com.NokiaOld.snake;

import org.junit.Test;
import static org.junit.Assert.*;

public class IntroSequenceTest {
    @Test public void introCollectsAppleWithoutChangingPlayerGame() {
        Game player = new Game();
        IntroSequence intro = new IntroSequence();
        boolean done = false;
        int steps = 0;
        while (!done && steps < 10) {
            done = intro.advance();
            steps++;
        }
        assertTrue(done);
        assertEquals(6, steps);
        assertEquals(10, intro.snapshot().score);
        assertEquals(0, player.score);
        assertEquals(Game.READY, player.phase);
    }
}
