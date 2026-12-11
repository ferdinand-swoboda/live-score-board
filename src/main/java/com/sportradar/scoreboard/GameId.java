package com.sportradar.scoreboard;

import java.util.UUID;

/**
 * Handle for a game on one particular board, returned by {@link ScoreBoard#startGame}.
 *
 * <p>{@code sequence} is the game's start order on its board. {@code boardToken} ties the id to the board that
 * issued it, so an id from another board (e.g. another tournament) is never mistaken for a local game.
 */
public record GameId(UUID boardToken, long sequence) {

    @Override
    public String toString() {
        return "#" + sequence;
    }
}
