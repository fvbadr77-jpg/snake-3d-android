package com.NokiaOld.snake;

import org.junit.Test;
import java.util.Random;
import static org.junit.Assert.*;

public class GameTest {
    private Game game() { return new Game(new Random(7)); }

    @Test public void startsAndRejectsReverse() {
        Game g = game();
        g.toggle();
        g.turn(Game.LEFT);
        g.tick();
        assertEquals(Game.RIGHT, g.direction);
        assertEquals(Game.cell(6, 6), g.snapshot().cells[0]);
    }

    @Test public void queuedTurnsAreAppliedOnePerTick() {
        Game g = game();
        g.toggle();
        g.turn(Game.UP);
        g.turn(Game.LEFT);
        g.tick();
        assertEquals(Game.cell(5, 5), g.snapshot().cells[0]);
        g.tick();
        assertEquals(Game.cell(4, 5), g.snapshot().cells[0]);
    }

    @Test public void foodGrowsSnakeAndAwardsPoints() {
        Game g = game();
        int[] cells = g.snapshot().cells;
        g.restore(cells, Game.RIGHT, Game.cell(6, 6), 0, Game.RUNNING);
        g.toggle();
        g.tick();
        assertEquals(10, g.score);
        assertEquals(5, g.snapshot().cells.length);
        for (int c : g.snapshot().cells) assertNotEquals(c, g.food);
    }

    @Test public void wallEndsGameAndReplayResets() {
        Game g = game();
        g.restore(new int[]{Game.cell(11, 2), Game.cell(10, 2)},
                Game.RIGHT, Game.cell(3, 3), 20, Game.RUNNING);
        g.toggle();
        g.tick();
        assertEquals(Game.OVER, g.phase);
        g.toggle();
        assertEquals(Game.RUNNING, g.phase);
        assertEquals(0, g.score);
    }

    @Test public void movingIntoVacatedTailIsAllowed() {
        Game g = game();
        g.restore(new int[]{Game.cell(1, 1), Game.cell(1, 2), Game.cell(0, 2), Game.cell(0, 1)},
                Game.UP, Game.cell(4, 4), 0, Game.RUNNING);
        g.toggle();
        g.turn(Game.LEFT);
        g.tick();
        assertEquals(Game.RUNNING, g.phase);
        assertEquals(Game.cell(0, 1), g.snapshot().cells[0]);
    }

    @Test public void hittingBodyEndsGame() {
        Game g = game();
        g.restore(new int[]{Game.cell(1, 1), Game.cell(1, 2), Game.cell(2, 2),
                Game.cell(2, 1), Game.cell(2, 0)}, Game.UP, Game.cell(4, 4), 0, Game.RUNNING);
        g.toggle();
        g.turn(Game.RIGHT);
        g.tick();
        assertEquals(Game.OVER, g.phase);
    }

    @Test public void restoredRunningGameIsPaused() {
        Game g = game();
        g.restore(g.snapshot().cells, Game.RIGHT, g.food, 10, Game.RUNNING);
        assertEquals(Game.PAUSED, g.phase);
    }
}
