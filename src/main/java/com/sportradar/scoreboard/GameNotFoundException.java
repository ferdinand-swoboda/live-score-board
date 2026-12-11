package com.sportradar.scoreboard;

/** Thrown when an operation refers to a game that is not live on the board. */
public class GameNotFoundException extends RuntimeException {

    public GameNotFoundException(GameId id) {
        super("Game " + id + " is not live on this board");
    }
}
