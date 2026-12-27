package com.NokiaOld.snake;

import org.junit.Test;
import java.util.Random;
import static org.junit.Assert.*;

public class SnakeAiTest {
    @Test public void codesMatchTheirTiers() {
        assertEquals(SnakeAi.PRO, SnakeEntitlements.codeTier(" Plan1212FR "));
        assertEquals(SnakeAi.PREMIUM, SnakeEntitlements.codeTier("plan7832AS"));
        assertEquals(SnakeAi.ULTRA, SnakeEntitlements.codeTier("plan1122HG"));
        assertEquals(0, SnakeEntitlements.codeTier("invalid"));
    }
    @Test public void ultraPlaysLongGames() {
        for (int seed = 0; seed < 8; seed++) {
            Game game = new Game(new Random(seed));
            game.toggle();
            for (int tick = 0; tick < 12000 && game.phase == Game.RUNNING; tick++) {
                game.turn(SnakeAi.choose(game.snapshot(), SnakeAi.ULTRA));
                game.tick();
            }
            assertTrue("seed " + seed + " score " + game.score, game.score >= 500);
        }
    }
    @Test public void allTiersCollectApples() {
        for (int tier = 1; tier <= 3; tier++) {
            Game game = new Game(new Random(17));
            game.toggle();
            for (int tick = 0; tick < 100 && game.phase == Game.RUNNING; tick++) {
                game.turn(SnakeAi.choose(game.snapshot(), tier));
                game.tick();
            }
            assertTrue(game.score >= 10);
        }
    }
}
