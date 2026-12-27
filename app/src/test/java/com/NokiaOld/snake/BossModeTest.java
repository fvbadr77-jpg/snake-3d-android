package com.NokiaOld.snake;

import org.junit.Test;
import java.util.Random;
import static org.junit.Assert.*;

public class BossModeTest {
    @Test public void bossMovesAlongEdgeAndRespectsOccupiedCells() {
        BossHazard boss = new BossHazard(4, 3);
        boss.enable(c -> false);
        assertEquals(0, boss.cell());
        boss.advance(c -> false);
        assertEquals(0, boss.cell());
        boss.advance(c -> c == 1);
        assertEquals(0, boss.cell());
        boss.advance(c -> false);
        boss.advance(c -> false);
        assertEquals(1, boss.cell());
        boss.restore(7);
        assertEquals(7, boss.cell());
        boss.reset();
        assertFalse(boss.active());
    }

    @Test public void hardModeIsFasterAndCollisionEndsGame() {
        Game game = new Game(new Random(1));
        game.restore(new int[]{Game.cell(1, 0), Game.cell(2, 0)}, Game.LEFT,
                Game.cell(4, 4), 10, Game.PAUSED);
        int normal = game.intervalMillis();
        game.enableBoss();
        assertTrue(game.boss.active());
        assertTrue(game.intervalMillis() < normal);
        game.toggle();
        game.tick();
        assertEquals(Game.OVER, game.phase);
        game.toggle();
        assertFalse(game.boss.active());
    }

    @Test public void phoneBossIsFasterAndResets() {
        PhoneGame game = new PhoneGame(new Random(1));
        int normal = game.interval();
        game.enableBoss();
        assertTrue(game.boss.active());
        assertTrue(game.interval() < normal);
        game.reset();
        assertFalse(game.boss.active());
    }
}
