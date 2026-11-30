package com.ar.slingshot.game;

public final class LevelConfig {
    public static final int MAX_LEVEL = 3;

    private LevelConfig() {}

    public static int targetCount(int level) {
        return 5 + Math.max(0, level - 1) * 2;
    }

    public static int ammoCount(int level) {
        return 7 + Math.max(0, level - 1) * 2;
    }

    public static int timeSeconds(int level) {
        return Math.max(30, 60 - (level - 1) * 10);
    }
}
