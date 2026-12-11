package com.sportradar.scoreboard;

/** The goals a game currently has: one count for the home team and one for the away team. */
public record Score(int home, int away) {

    public static final Score ZERO = new Score(0, 0);

    public Score {
        if (home < 0 || away < 0) {
            throw new IllegalArgumentException("Scores must not be negative but were " + home + " - " + away);
        }
    }

    public int total() {
        return home + away;
    }

    @Override
    public String toString() {
        return home + " - " + away;
    }
}
