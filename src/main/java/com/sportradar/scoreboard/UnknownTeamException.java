package com.sportradar.scoreboard;

/** Thrown when a {@link TeamCode} is not part of the tournament's {@link TeamRegistry}. */
public class UnknownTeamException extends RuntimeException {

    public UnknownTeamException(TeamCode code) {
        super("Team " + code + " is not registered for this tournament");
    }
}
