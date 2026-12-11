package com.sportradar.scoreboard;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class ScoreBoardConcurrencyTest {

    private static final int THREADS = 16;

    @Test
    void aTeamCanOnlyBeInOneLiveGameEvenWhenGamesStartConcurrently() throws Exception {
        ScoreBoard board = ScoreBoard.create("Race Cup", TeamRegistry.worldCup());
        TeamCode[] others = {TeamCode.of("CAN"), TeamCode.of("ESP"), TeamCode.of("BRA"), TeamCode.of("GER")};
        AtomicInteger started = new AtomicInteger();
        CountDownLatch go = new CountDownLatch(1);

        runConcurrently(THREADS, i -> {
            go.await();
            try {
                board.startGame(TeamCode.of("MEX"), others[i % others.length]);
                started.incrementAndGet();
            } catch (IllegalStateException expected) {
                // lost the race
            }
        }, go);

        assertThat(started).hasValue(1);
        assertThat(board.getSummary()).hasSize(1);
    }

    @Test
    void concurrentUpdatesAndSummariesStayConsistent() throws Exception {
        ScoreBoard board = ScoreBoard.create("Busy Cup", TeamRegistry.worldCup());
        GameId game = board.startGame(TeamCode.of("MEX"), TeamCode.of("CAN"));
        CountDownLatch go = new CountDownLatch(1);

        runConcurrently(THREADS, i -> {
            go.await();
            for (int n = 0; n < 500; n++) {
                board.updateScore(game, i, i);
                List<GameSummary> summary = board.getSummary();
                assertThat(summary).hasSize(1);
                assertThat(summary.getFirst().score().home()).isEqualTo(summary.getFirst().score().away());
            }
        }, go);
    }

    private interface Task {
        void run(int index) throws Exception;
    }

    private static void runConcurrently(int threads, Task task, CountDownLatch go) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        try {
            List<Future<?>> futures = new ArrayList<>();
            for (int i = 0; i < threads; i++) {
                int index = i;
                futures.add(pool.submit(() -> {
                    task.run(index);
                    return null;
                }));
            }
            go.countDown();
            for (Future<?> future : futures) {
                future.get(10, TimeUnit.SECONDS);
            }
        } finally {
            pool.shutdownNow();
        }
    }
}
