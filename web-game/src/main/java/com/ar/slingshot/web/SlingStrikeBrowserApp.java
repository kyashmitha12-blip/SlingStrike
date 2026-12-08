package com.ar.slingshot.web;

import org.teavm.jso.JSObject;

public final class SlingStrikeBrowserApp implements BrowserCallbacks, AnimationFrameCallback {
    private final GameEngine engine = new GameEngine();
    private double previousFrame = -1;

    private SlingStrikeBrowserApp() {}

    public static void main(String[] args) {
        if (!BrowserBridge.initializeRenderer()) {
            BrowserBridge.setStatus("WebGL is unavailable in this browser.");
            return;
        }

        JSObject canvas = BrowserBridge.getCanvas();
        SlingStrikeBrowserApp app = new SlingStrikeBrowserApp();
        BrowserBridge.bindInput(canvas, app);
        app.render();
        BrowserBridge.showMenu();
    }

    @Override
    public void onPointer(String phase, double x, double y) {
        float pointerX = (float) x;
        float pointerY = (float) y;
        if ("down".equals(phase)) {
            engine.pointerDown(pointerX, pointerY);
        } else if ("move".equals(phase)) {
            engine.pointerMove(pointerX, pointerY);
        } else if ("up".equals(phase)) {
            engine.pointerUp(pointerX, pointerY);
        } else if ("cancel".equals(phase)) {
            engine.cancelAim();
        }
        render();
    }

    @Override
    public void onRestart() {
        engine.restart();
        render();
    }

    @Override
    public void onStart3D() {
        engine.restart();
        previousFrame = -1;
        BrowserBridge.start3D(this);
    }

    @Override
    public void onStartAR() {
        engine.restart();
        previousFrame = -1;
        render();
    }

    @Override
    public void onBackToMenu() {
        engine.restart();
        previousFrame = -1;
        BrowserBridge.showMenu();
    }

    @Override
    public void onFrame(double timestamp) {
        float delta = previousFrame < 0
                ? 0f
                : (float) Math.min((timestamp - previousFrame) / 1000.0, 0.05);
        previousFrame = timestamp;
        engine.update(delta);
        render();
    }

    private void render() {
        BrowserBridge.setGameState(
                engine.getProjectileX(), engine.getProjectileY(), engine.getProjectileZ(),
                engine.isProjectileVisible(), engine.isAiming(), engine.getDestroyedMask(),
                engine.getScore(), engine.getStatus(), engine.getAmmoRemaining(),
                engine.hasWon(), engine.isGameOver(),
                engine.getTargetX(0), engine.getTargetY(0), engine.getTargetZ(0),
                engine.getTargetX(1), engine.getTargetY(1), engine.getTargetZ(1),
                engine.getTargetX(2), engine.getTargetY(2), engine.getTargetZ(2));
    }
}
