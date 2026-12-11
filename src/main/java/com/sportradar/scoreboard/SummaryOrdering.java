package com.sportradar.scoreboard;

import java.util.Comparator;

/** Summary order: highest total score first; equal totals, most recently started game first. */
final class SummaryOrdering {

    static final Comparator<GameSummary> INSTANCE = Comparator
            .comparingInt(GameSummary::totalScore).reversed()
            .thenComparing(game -> game.id().sequence(), Comparator.reverseOrder());

    private SummaryOrdering() {
    }
}
