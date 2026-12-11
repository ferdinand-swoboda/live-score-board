# Live Score Board

An in-memory live football score board (Java 25, Maven, no runtime dependencies). Vocabulary is in [GLOSSARY.md](GLOSSARY.md).

```java
ScoreBoard board = ScoreBoard.create("FIFA World Cup 2026", TeamRegistry.worldCup());

GameId game = board.startGame(TeamCode.of("MEX"), TeamCode.of("CAN")); // 0 - 0
board.updateScore(game, 0, 5);                                         // absolute score
board.getSummary().forEach(System.out::println);                       // Mexico 0 - Canada 5
board.finishGame(game);
```

Run the tests and all quality gates with `mvn verify` (or `mvn test`).

## Build quality gates

- **Error Prone** runs inside `javac` on every compile.
- **NullAway** (JSpecify mode) is an error: the package is `@NullMarked`, so nothing is nullable unless declared. Absence is modelled with `Optional`, never `null`. The JSpecify annotations are `provided`-scope, so the library has no runtime dependencies.
- **Error Prone `Var`** is an error: locals and parameters are never written `final` (they are effectively final), and any that is deliberately reassigned must say so with `@Var`. `final` is kept on fields and classes.
- Error Prone needs the `--add-exports` flags in `.mvn/jvm.config` on JDK 17+.

## Behaviour and assumptions

| Situation | Behaviour |
|---|---|
| Summary order | Total score descending; equal totals: most recently *started* game first. Score updates never change start order. |
| `updateScore` | Replaces the score (not an increment). Negative values: `IllegalArgumentException`. Decreases are allowed (corrections). |
| Unknown team code | `UnknownTeamException`. Teams come from the `TeamRegistry`. |
| Same team on both sides | `IllegalArgumentException`. |
| Team already in a live game | `IllegalStateException` (also covers starting the same pairing twice). |
| Update/finish a game that is not live | `GameNotFoundException` (no silent no-ops). |
| `getSummary()` | Immutable snapshot; later updates do not alter a list already returned. |

## Design

- **`ScoreBoard`** is the public interface; `ScoreBoard.create(name, registry)` is the factory. `InMemoryScoreBoard` is package-private, so callers depend only on the interface.
- **`TeamRegistry`** is an immutable set of tournament teams (code + display name), loaded from CSV (`world-cup-teams.csv` is the bundled default) or built in code. The API takes `TeamCode`s only. Validation of "is this a real national team" is therefore configuration, not code: the JDK's ISO 3166 list was rejected because it lacks England, Scotland and Wales.
- **Tournaments are independent.** A board owns all of its state (no statics), so several tournaments can run concurrently. `GameId`s carry a per-board token, so an id from another board is rejected rather than hitting an unrelated game. The token comes from a `Supplier<UUID>` passed to `ScoreBoard.create(name, registry, supplier)` (default `UUID::randomUUID`), so id generation is decoupled and deterministic in tests.
- **Concurrency:** one `ReentrantLock` inside `InMemoryScoreBoard` guards all state (locking is a storage concern; the interface only requires implementations to be thread-safe). Critical sections are a few map operations; check-then-act validation (team already playing, unknown game) happens inside the lock. `getSummary()` copies under the lock and sorts outside. A read-write lock or striping was considered and rejected as complexity without a measurable benefit at this size.
- **Logging** uses the JDK's `System.Logger` (no dependency; bridges to SLF4J/Log4j via standard backends). Start/finish/score changes are `INFO`, summary reads `DEBUG`. Rejected operations are not logged (the caller gets the exception). Logging happens after the lock is released.
- **Start order** is a per-board monotonic counter rather than a clock timestamp: deterministic and tie-free.

## How it would evolve

**Audit trail of score changes.** Today the board stores only the current score. To keep the history for a game's lifetime:

1. Introduce an immutable event, e.g. `ScoreChanged(gameId, previousScore, newScore, occurredAt)` (plus `GameStarted`/`GameFinished`).
2. Add a `GameEventLog` port (`append(event)`, `history(gameId)`) with an in-memory implementation, injected through `ScoreBoard.create(...)` next to an injected `Clock` for timestamps.
3. Append the event inside the same critical section as the state change, so the log order always equals the order in which changes were applied; keep logging and any external publishing outside the lock.
4. Decide retention: finished games must not vanish from the log, so history queries need to work after `finishGame`. Optionally derive the current state from events (event sourcing) once the log is the source of truth.
5. Expose `history(GameId)` on a read-side interface, leaving `ScoreBoard` unchanged.

**Other likely changes**
- Full tournament teams: replace the CSV, or supply another `TeamRegistry`.
- A persistent store: implement `ScoreBoard` against it (its transactions replace the in-memory lock).
- Contention: if profiling ever shows lock contention, move to a read-write lock or a concurrent map with per-game locks; the interface does not change.
- Other sports or scoring models: `Score` and `SummaryOrdering` are the extension points.
