package com.ar.slingshot.game;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class Leaderboard {
    private static final String PREFS = "ar_slingshot_leaderboard";
    private static final int LIMIT = 5;
    private final SharedPreferences preferences;

    public Leaderboard(Context context) {
        preferences = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public void addScore(int score) {
        List<Integer> scores = getScores();
        scores.add(score);
        Collections.sort(scores, Collections.reverseOrder());
        if (scores.size() > LIMIT) {
            scores = scores.subList(0, LIMIT);
        }
        SharedPreferences.Editor editor = preferences.edit();
        editor.clear();
        for (int i = 0; i < scores.size(); i++) {
            editor.putInt("score_" + i, scores.get(i));
        }
        editor.apply();
    }

    public List<Integer> getScores() {
        List<Integer> scores = new ArrayList<>();
        for (int i = 0; i < LIMIT; i++) {
            int score = preferences.getInt("score_" + i, -1);
            if (score >= 0) scores.add(score);
        }
        return scores;
    }

    public String format() {
        List<Integer> scores = getScores();
        if (scores.isEmpty()) return "No scores yet";
        StringBuilder result = new StringBuilder();
        for (int i = 0; i < scores.size(); i++) {
            result.append(i + 1).append(". ").append(scores.get(i)).append('\n');
        }
        return result.toString();
    }
}
