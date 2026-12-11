package com.sportradar.scoreboard;

import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * A live football score board for one tournament. Implementations must be safe for concurrent use.
 */
public interface ScoreBoard {

    /** Creates an in-memory board for a tournament; only teams in the registry may play. */
    static ScoreBoard create(String tournament, TeamRegistry registry) {
        return create(tournament, registry, UUID::randomUUID);
    }

    /**
     * Creates an in-memory board with a custom source for its board token (the identity stamped on every
     * {@link GameId}). The supplier is called once; tokens of boards that exchange ids must differ.
     */
    static ScoreBoard create(String tournament, TeamRegistry registry,
                             Supplier<UUID> boardTokenSupplier) {
        return new InMemoryScoreBoard(tournament, registry, boardTokenSupplier);
    }

    String tournament();

    /**
     * Starts a game at 0 - 0.
     *
     * @throws UnknownTeamException     if a team is not registered
     * @throws IllegalArgumentException if home and away are the same team
     * @throws IllegalStateException    if either team is already playing a live game
     */
    GameId startGame(TeamCode home, TeamCode away);

    /**
     * Replaces the score of a live game (absolute values, not increments; decreases are allowed to
     * accommodate corrections).
     *
     * @throws IllegalArgumentException if a score is negative
     * @throws GameNotFoundException    if the game is not live
     */
    void updateScore(GameId game, int homeScore, int awayScore);

    /**
     * Removes a game from the board.
     *
     * @throws GameNotFoundException if the game is not live
     */
    void finishGame(GameId game);

    /** Snapshot of live games: highest total score first, ties by most recently started first. */
    List<GameSummary> getSummary();
}
