package com.ar.slingshot.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class GameEngineTest {
    @Test
    void shotCanHitTargetAndIncreaseScore() {
        GameEngine engine = new GameEngine();
        shoot(engine, 0.5f, 0.55f);

        assertEquals(100, engine.getScore());
        assertEquals(1 << 1, engine.getDestroyedMask());
        assertTrue(engine.isProjectileVisible());
        assertEquals(5, engine.getAmmoRemaining());
    }

    @Test
    void multipleShotsCanClearEveryTargetAndWin() {
        GameEngine engine = new GameEngine();
        shoot(engine, 0.5f, 0.55f);
        shoot(engine, 0.286f, 0.52f);
        shoot(engine, 0.714f, 0.52f);

        assertEquals(300, engine.getScore());
        assertEquals(0b111, engine.getDestroyedMask());
        assertTrue(engine.hasWon());
        assertFalse(engine.isGameOver());
    }

    @Test
    void restartRestoresProjectileTargetsAndScore() {
        GameEngine engine = new GameEngine();
        shoot(engine, 0.5f, 0.55f);
        shoot(engine, 0.286f, 0.52f);
        shoot(engine, 0.714f, 0.52f);

        engine.restart();

        assertEquals(0, engine.getScore());
        assertEquals(0, engine.getDestroyedMask());
        assertEquals(6, engine.getAmmoRemaining());
        assertFalse(engine.hasWon());
        assertFalse(engine.isGameOver());
        assertTrue(engine.isProjectileVisible());
    }

    @Test
    void cancellingAimDoesNotResetTheRound() {
        GameEngine engine = new GameEngine();
        engine.pointerDown(0.5f, 0.5f);
        engine.pointerMove(0.5f, 0.6f);

        engine.cancelAim();

        assertFalse(engine.isAiming());
        assertTrue(engine.isProjectileVisible());
        assertEquals(0, engine.getScore());
    }

    @Test
    void missesAllowAnotherShotAndExhaustingAmmoEndsTheGame() {
        GameEngine engine = new GameEngine();

        for (int shot = 0; shot < 6; shot++) {
            engine.pointerDown(0.5f, 0.2f);
            engine.pointerUp(0.5f, 0.5f);
            for (int frame = 0; frame < 180 && !engine.isGameOver(); frame++) {
                engine.update(1f / 60f);
            }
        }

        assertTrue(engine.isGameOver());
        assertFalse(engine.hasWon());
        assertEquals(0, engine.getAmmoRemaining());
        assertEquals(0, engine.getScore());
    }

    private static void shoot(GameEngine engine, float releaseX, float releaseY) {
        engine.pointerDown(0.5f, 0.5f);
        engine.pointerUp(releaseX, releaseY);
        for (int frame = 0; frame < 180 && engine.getAmmoRemaining() > 0
                && engine.getStatus().equals("Shot in flight..."); frame++) {
            engine.update(1f / 60f);
        }
    }
}
