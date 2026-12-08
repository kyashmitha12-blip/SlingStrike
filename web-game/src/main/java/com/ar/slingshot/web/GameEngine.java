package com.ar.slingshot.web;

public final class GameEngine {
    private static final float START_X = 0f;
    private static final float START_Y = 1.45f;
    private static final float START_Z = 1.3f;
    private static final float PROJECTILE_RADIUS = 0.16f;
    private static final float TARGET_RADIUS = 0.66f;
    private static final float GRAVITY = 9.81f;
    private static final int TARGET_COUNT = 3;
    private static final float[] TARGET_X = {-2.25f, 0f, 2.25f};
    private static final float[] TARGET_Y = {1.8f, 1.95f, 1.8f};
    private static final float[] TARGET_Z = {-4.1f, -4.1f, -4.1f};
    private static final int INITIAL_AMMO = 6;
    private static final int STATE_READY = 0;
    private static final int STATE_IN_FLIGHT = 1;
    private static final int STATE_WON = 2;
    private static final int STATE_GAME_OVER = 3;

    private final boolean[] targetsDestroyed = new boolean[TARGET_COUNT];

    private int score;
    private int destroyedMask;
    private int ammoRemaining = INITIAL_AMMO;
    private int gameState = STATE_READY;
    private boolean aiming;
    private boolean projectileActive;
    private float dragStartX;
    private float dragStartY;
    private float pullX;
    private float pullY;
    private float projectileX = START_X;
    private float projectileY = START_Y;
    private float projectileZ = START_Z;
    private float velocityX;
    private float velocityY;
    private float velocityZ;
    private float projectileAge;
    private String status = "Drag from the slingshot area and release to shoot.";

    public void pointerDown(float x, float y) {
        if (gameState != STATE_READY || projectileActive) {
            return;
        }
        aiming = true;
        dragStartX = x;
        dragStartY = y;
        updatePull(x, y);
        status = "Aiming — release to fire.";
    }

    public void pointerMove(float x, float y) {
        if (aiming) {
            updatePull(x, y);
        }
    }

    public void pointerUp(float x, float y) {
        if (!aiming) {
            return;
        }
        updatePull(x, y);
        aiming = false;
        if (pullX * pullX + pullY * pullY < 0.0016f) {
            status = "Pull back a little farther to shoot.";
            resetPull();
            return;
        }

        projectileX = START_X - pullX;
        projectileY = START_Y - pullY * 1.2f;
        projectileZ = START_Z + 0.08f;
        velocityX = pullX * 14f;
        velocityY = 4.9f + pullY * 5f;
        velocityZ = -7.2f;
        projectileAge = 0f;
        projectileActive = true;
        ammoRemaining--;
        gameState = STATE_IN_FLIGHT;
        status = "Shot in flight...";
        resetPull();
    }

    public void cancelAim() {
        if (!aiming) {
            return;
        }
        aiming = false;
        resetPull();
        status = "Aim cancelled. Drag again when ready.";
    }

    public void update(float deltaSeconds) {
        if (!projectileActive || deltaSeconds <= 0f) {
            return;
        }

        float delta = Math.min(deltaSeconds, 0.05f);
        float nextX = projectileX + velocityX * delta;
        float nextY = projectileY + velocityY * delta - 0.5f * GRAVITY * delta * delta;
        float nextZ = projectileZ + velocityZ * delta;
        velocityY -= GRAVITY * delta;
        projectileAge += delta;

        for (int i = 0; i < TARGET_COUNT; i++) {
            if (!targetsDestroyed[i]
                    && distanceToSegmentSquared(TARGET_X[i], TARGET_Y[i], TARGET_Z[i],
                            projectileX, projectileY, projectileZ, nextX, nextY, nextZ)
                    <= square(TARGET_RADIUS + PROJECTILE_RADIUS)) {
                targetsDestroyed[i] = true;
                destroyedMask |= 1 << i;
                score += 100;
                projectileActive = false;
                resetProjectile();
                if (destroyedMask == (1 << TARGET_COUNT) - 1) {
                    gameState = STATE_WON;
                    status = "All targets cleared! You win. Score: " + score;
                } else if (ammoRemaining == 0) {
                    gameState = STATE_GAME_OVER;
                    status = "Game over — no ammunition left. Score: " + score;
                } else {
                    gameState = STATE_READY;
                    status = "Target hit! +100 points. Shots left: " + ammoRemaining + ".";
                }
                return;
            }
        }

        projectileX = nextX;
        projectileY = nextY;
        projectileZ = nextZ;
        if (projectileY <= PROJECTILE_RADIUS || projectileZ <= -8f || projectileAge >= 4f) {
            projectileActive = false;
            resetProjectile();
            if (ammoRemaining == 0) {
                gameState = STATE_GAME_OVER;
                status = "Game over — no ammunition left. Score: " + score;
            } else {
                gameState = STATE_READY;
                status = "Missed. Shots left: " + ammoRemaining + ". Aim again.";
            }
        }
    }

    public void restart() {
        for (int i = 0; i < TARGET_COUNT; i++) {
            targetsDestroyed[i] = false;
        }
        score = 0;
        destroyedMask = 0;
        ammoRemaining = INITIAL_AMMO;
        gameState = STATE_READY;
        aiming = false;
        projectileActive = false;
        resetProjectile();
        resetPull();
        status = "Drag from the slingshot area and release to shoot.";
    }

    public int getScore() {
        return score;
    }

    public int getAmmoRemaining() {
        return ammoRemaining;
    }

    public boolean hasWon() {
        return gameState == STATE_WON;
    }

    public boolean isGameOver() {
        return gameState == STATE_GAME_OVER;
    }

    public int getDestroyedMask() {
        return destroyedMask;
    }

    public boolean isAiming() {
        return aiming;
    }

    public boolean isProjectileVisible() {
        return gameState == STATE_READY || projectileActive || aiming;
    }

    public float getProjectileX() {
        return aiming ? START_X - pullX : projectileX;
    }

    public float getProjectileY() {
        return aiming ? START_Y - pullY * 1.2f : projectileY;
    }

    public float getProjectileZ() {
        return aiming ? START_Z + 0.08f : projectileZ;
    }

    public float getTargetX(int index) {
        return TARGET_X[index];
    }

    public float getTargetY(int index) {
        return TARGET_Y[index];
    }

    public float getTargetZ(int index) {
        return TARGET_Z[index];
    }

    public String getStatus() {
        return status;
    }

    private void updatePull(float x, float y) {
        pullX = clamp(dragStartX - x, -0.28f, 0.28f);
        pullY = clamp(y - dragStartY, -0.24f, 0.3f);
    }

    private void resetPull() {
        pullX = 0f;
        pullY = 0f;
    }

    private void resetProjectile() {
        projectileX = START_X;
        projectileY = START_Y;
        projectileZ = START_Z;
        velocityX = 0f;
        velocityY = 0f;
        velocityZ = 0f;
        projectileAge = 0f;
    }

    private static float distanceToSegmentSquared(float px, float py, float pz,
            float ax, float ay, float az, float bx, float by, float bz) {
        float dx = bx - ax;
        float dy = by - ay;
        float dz = bz - az;
        float lengthSquared = dx * dx + dy * dy + dz * dz;
        if (lengthSquared < 0.000001f) {
            return square(px - ax) + square(py - ay) + square(pz - az);
        }
        float t = clamp(((px - ax) * dx + (py - ay) * dy + (pz - az) * dz)
                / lengthSquared, 0f, 1f);
        float closestX = ax + t * dx;
        float closestY = ay + t * dy;
        float closestZ = az + t * dz;
        return square(px - closestX) + square(py - closestY) + square(pz - closestZ);
    }

    private static float square(float value) {
        return value * value;
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }
}
