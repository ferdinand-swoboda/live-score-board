package com.sportradar.scoreboard;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Supplier;

/**
 * In-memory {@link ScoreBoard}. A single lock guards all mutable state; the critical sections are a few map
 * operations, so finer-grained locking would add complexity without benefit. Logging happens after the lock
 * is released.
 */
final class InMemoryScoreBoard implements ScoreBoard {

    private static final System.Logger LOG = System.getLogger(InMemoryScoreBoard.class.getName());

    private final String tournament;
    private final TeamRegistry registry;
    private final UUID boardToken;

    private final ReentrantLock lock = new ReentrantLock();
    // guarded by lock
    private final Map<GameId, GameSummary> liveGames = new HashMap<>();
    private final Set<TeamCode> playingTeams = new HashSet<>();
    private long nextSequence = 1;

    InMemoryScoreBoard(String tournament, TeamRegistry registry,
                       Supplier<UUID> boardTokenSupplier) {
        if (tournament.isBlank()) {
            throw new IllegalArgumentException("Tournament name must not be blank");
        }
        this.tournament = tournament.strip();
        this.registry = registry;
        this.boardToken = boardTokenSupplier.get();
        LOG.log(System.Logger.Level.INFO, "[{0}] Board created with {1} registered teams", this.tournament, registry.size());
    }

    @Override
    public String tournament() {
        return tournament;
    }

    @Override
    public GameId startGame(TeamCode home, TeamCode away) {
        if (home.equals(away)) {
            throw new IllegalArgumentException("A team cannot play itself: " + home);
        }
        Team homeTeam = registry.require(home);
        Team awayTeam = registry.require(away);

        GameSummary game = withLock(() -> {
            if (playingTeams.contains(home) || playingTeams.contains(away)) {
                throw new IllegalStateException(
                        "Team " + (playingTeams.contains(home) ? home : away) + " is already playing a live game");
            }
            GameSummary started = new GameSummary(new GameId(boardToken, nextSequence++), homeTeam, awayTeam, Score.ZERO);
            liveGames.put(started.id(), started);
            playingTeams.add(home);
            playingTeams.add(away);
            return started;
        });
        LOG.log(System.Logger.Level.INFO, "[{0}] Started game {1}: {2}", tournament, game.id(), game);
        return game.id();
    }

    @Override
    public void updateScore(GameId id, int homeScore, int awayScore) {
        Score newScore = new Score(homeScore, awayScore);

        GameSummary before = withLock(() -> {
            GameSummary current = requireLive(id);
            liveGames.put(id, current.withScore(newScore));
            return current;
        });
        LOG.log(System.Logger.Level.INFO, "[{0}] Game {1} ({2} v {3}) score {4} -> {5}",
                tournament, id, before.home().displayName(), before.away().displayName(), before.score(), newScore);
    }

    @Override
    public void finishGame(GameId id) {
        GameSummary finished = withLock(() -> {
            GameSummary current = requireLive(id);
            liveGames.remove(id);
            playingTeams.remove(current.home().code());
            playingTeams.remove(current.away().code());
            return current;
        });
        LOG.log(System.Logger.Level.INFO, "[{0}] Finished game {1}: {2}", tournament, id, finished);
    }

    @Override
    public List<GameSummary> getSummary() {
        List<GameSummary> snapshot = withLock(() -> new ArrayList<>(liveGames.values()));
        snapshot.sort(SummaryOrdering.INSTANCE);
        LOG.log(System.Logger.Level.DEBUG, "[{0}] Summary requested: {1} live games", tournament, snapshot.size());
        return List.copyOf(snapshot);
    }

    /** Runs the action while holding the lock. */
    private <T> T withLock(Supplier<T> action) {
        lock.lock();
        try {
            return action.get();
        } finally {
            lock.unlock();
        }
    }

    /** Must be called with the lock held. */
    private GameSummary requireLive(GameId id) {
        return Optional.ofNullable(liveGames.get(id)).orElseThrow(() -> new GameNotFoundException(id));
    }

    @Override
    public String toString() {
        List<GameSummary> summary = getSummary();
        StringBuilder text = new StringBuilder(tournament).append(" - live score board");
        if (summary.isEmpty()) {
            return text.append("\n(no live games)").toString();
        }
        for (int i = 0; i < summary.size(); i++) {
            text.append('\n').append(i + 1).append(". ").append(summary.get(i));
        }
        return text.toString();
    }
}
