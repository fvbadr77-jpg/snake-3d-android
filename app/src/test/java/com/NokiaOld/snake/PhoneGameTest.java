package com.NokiaOld.snake;

import java.util.Random;
import org.junit.Test;
import static org.junit.Assert.*;

public class PhoneGameTest {
    @Test public void playerCanCollectAndGrow() {
        PhoneGame g = new PhoneGame(new Random(3));
        g.toggle();
        for (int i = 0; i < 7; i++) g.tick();
        assertTrue(g.turn(Game.UP));
        g.tick(); g.tick();
        assertEquals(10, g.score);
        assertEquals(5, g.cells().length);
        assertEquals(Game.RUNNING, g.phase);
    }
    @Test public void rejectsReverseAndStopsAtWall() {
        PhoneGame g = new PhoneGame(new Random(3));
        g.toggle();
        assertFalse(g.turn(Game.LEFT));
        for (int i = 0; i < PhoneGame.WIDTH; i++) g.tick();
        assertEquals(Game.OVER, g.phase);
    }
    @Test public void demoActuallyCollectsFood() {
        PhoneGame g = new PhoneGame(new Random(4));
        g.toggle();
        for (int i = 0; i < 35 && g.score == 0; i++) g.autoTick();
        assertTrue(g.score >= 10);
    }
    @Test public void restoringRunningGamePausesIt() {
        PhoneGame g = new PhoneGame(new Random(3));
        g.toggle();
        PhoneGame restored = new PhoneGame();
        restored.restore(g.cells(), g.direction, g.food, g.score, g.phase);
        assertEquals(Game.PAUSED, restored.phase);
        assertArrayEquals(g.cells(), restored.cells());
    }
}
