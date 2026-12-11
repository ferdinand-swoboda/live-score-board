package com.sportradar.scoreboard;

/** Read-only snapshot of a live game: who plays, and the score at the time of the snapshot. */
public record GameSummary(GameId id, Team home, Team away, Score score) {

    public int totalScore() {
        return score.total();
    }

    GameSummary withScore(Score newScore) {
        return new GameSummary(id, home, away, newScore);
    }

    @Override
    public String toString() {
        return home.displayName() + " " + score.home() + " - " + away.displayName() + " " + score.away();
    }
}
