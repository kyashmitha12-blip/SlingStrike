package com.ar.slingshot.web;

import org.teavm.jso.JSBody;
import org.teavm.jso.JSObject;

final class BrowserBridge {
    private BrowserBridge() {}

    @JSBody(script = "return document.getElementById('game-canvas');")
    static native JSObject getCanvas();

    @JSBody(script = "return window.SlingStrikeRenderer.initialize();")
    static native boolean initializeRenderer();

    @JSBody(params = {"canvas", "callbacks"}, script = """
            const point = event => {
              const rect = canvas.getBoundingClientRect();
              return [(event.clientX - rect.left) / rect.width,
                (event.clientY - rect.top) / rect.height];
            };
            const send = (phase, event) => {
              const p = point(event);
              callbacks.onPointer(phase, p[0], p[1]);
            };
            canvas.addEventListener('pointerdown', event => {
              if (!window.SlingStrikeRenderer.is3DActive()) return;
              event.preventDefault();
              canvas.setPointerCapture(event.pointerId);
              send('down', event);
            });
            canvas.addEventListener('pointermove', event => {
              if (window.SlingStrikeRenderer.is3DActive() && event.buttons !== 0) {
                event.preventDefault();
                send('move', event);
              }
            });
            canvas.addEventListener('pointerup', event => {
              if (!window.SlingStrikeRenderer.is3DActive()) return;
              event.preventDefault();
              send('up', event);
            });
            canvas.addEventListener('pointercancel', event => {
              if (window.SlingStrikeRenderer.is3DActive()) send('cancel', event);
            });
            document.getElementById('mode-3d').addEventListener('click', () => callbacks.onStart3D());
            document.getElementById('mode-ar').addEventListener('click', () => {
              window.SlingStrikeXR.start(callbacks);
            });
            document.getElementById('back-to-menu').addEventListener('click', () => {
              callbacks.onBackToMenu();
            });
            document.getElementById('exit-ar').addEventListener('click', () => {
              window.SlingStrikeXR.exitTo3D();
            });
            document.getElementById('restart-game').addEventListener('click', () => callbacks.onRestart());
            document.getElementById('reset-ar-placement').addEventListener('click', () => {
              window.SlingStrikeXR.resetPlacement();
            });
            document.getElementById('ar-restart').addEventListener('click', () => callbacks.onRestart());
            document.getElementById('ar-back-to-menu').addEventListener('click', () => {
              window.SlingStrikeXR.backToMenu();
            });
            window.SlingStrikeXR.initialize();
            """)
    static native void bindInput(JSObject canvas, BrowserCallbacks callbacks);

    @JSBody(params = {"callback"}, script = """
            window.SlingStrikeRenderer.enter3D();
            const tick = timestamp => {
              if (!window.SlingStrikeRenderer.is3DActive()) return;
              callback.onFrame(timestamp);
              window.SlingStrikeRenderer.render3D();
              requestAnimationFrame(tick);
            };
            requestAnimationFrame(tick);
            """)
    static native void start3D(AnimationFrameCallback callback);

    @JSBody(params = {"x", "y", "z", "visible", "aiming", "destroyedMask", "score", "status",
            "ammo", "won", "gameOver", "targetX0", "targetY0", "targetZ0",
            "targetX1", "targetY1", "targetZ1", "targetX2", "targetY2", "targetZ2"},
            script = """
            window.SlingStrikeRenderer.setGameState(
              x, y, z, visible, aiming, destroyedMask, score, status, ammo, won, gameOver,
              [targetX0, targetY0, targetZ0],
              [targetX1, targetY1, targetZ1],
              [targetX2, targetY2, targetZ2]);
            """)
    static native void setGameState(float x, float y, float z, boolean visible, boolean aiming,
            int destroyedMask, int score, String status, int ammo, boolean won, boolean gameOver,
            float targetX0, float targetY0, float targetZ0,
            float targetX1, float targetY1, float targetZ1,
            float targetX2, float targetY2, float targetZ2);

    @JSBody(script = "window.SlingStrikeRenderer.showMenu();")
    static native void showMenu();

    @JSBody(params = {"message"}, script = """
            document.getElementById('browser-status').textContent = message;
            document.getElementById('game-status').textContent = message;
            document.getElementById('ar-game-status').textContent = message;
            document.getElementById('mode-3d').disabled = true;
            document.getElementById('mode-ar').disabled = true;
            """)
    static native void setStatus(String message);
}
