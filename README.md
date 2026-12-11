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

## Design decisions and alternatives

| # | Decision | Alternatives considered or possible | Why this one |
|---|---|---|---|
| 1 | Public `ScoreBoard` interface plus a static `create(...)` factory; implementation is package-private. | A concrete public class; a separate `ScoreBoardFactory` type; a DI framework. | Callers depend on the contract only, so the storage can be swapped. A factory type would add a class with no extra behaviour. No framework was wanted. |
| 2 | `startGame` returns an opaque `GameId`; update and finish take it. | Identify a game by its home/away pair; return a mutable `Game` object. | A pairing is not a stable identity (a fixture can be replayed, names get normalised). An id also doubles as the start-order key. A mutable handle would leak state across the boundary. |
| 3 | `GameId` carries a per-board token from an injected `Supplier<UUID>`. | Plain sequence number; a global static counter; UUID per game. | A plain number from board A would silently hit a different game on board B. A global counter is shared mutable state and makes tests order-dependent. Injecting the supplier keeps ids deterministic in tests. |
| 4 | Ties are broken by a per-board monotonic start counter. | Clock timestamp (`Instant`/`nanoTime`); insertion-ordered map (`LinkedHashMap`). | Clocks can tie or go backwards. The counter is deterministic and testable. An insertion-ordered map works too, but ties the ordering rule to the storage choice. |
| 5 | `updateScore` replaces the score with absolute values. | Increment/delta API (`goal(home)`); accept only increasing scores. | The brief says the pair *updates* the score, and feeds send absolute values. Decreases are allowed so corrections (e.g. VAR) work. A rule the brief does not state was not invented. |
| 6 | Negative scores: `IllegalArgumentException`. | Clamp to 0; ignore the update. | Silently fixing bad input hides feed bugs. |
| 7 | A team may be in only one live game; same-team games are rejected. | Allow any combination; allow the same pairing twice. | A team cannot play two matches at once. This one rule also rejects duplicate starts. |
| 8 | Unknown or finished game: unchecked `GameNotFoundException`. | `Optional`/boolean result; silent no-op; checked exception; a `Result` type. | A silent no-op hides bugs. Checked exceptions or result types add ceremony for programming errors that callers cannot recover from. |
| 9 | `getSummary()` returns an immutable list of read-only `GameSummary` records. | A live/mutable view; exposing the internal game objects; a pre-sorted structure kept up to date on every write (e.g. `TreeSet`). | A snapshot cannot change under the reader and keeps mutable state inside the board. Sorting on read is O(n log n) for a handful of live games, so a maintained sorted structure is complexity without a benefit. |
| 10 | Game state is stored as immutable records that are replaced on update. | A mutable `Game` entity with setters. | Snapshots can be handed out without copying, and there is no partially updated state to reason about. |
| 11 | Teams must be in an immutable `TeamRegistry` (code and display name) loaded from CSV or built in code. | Free-text team names; an enum of nations; the JDK's ISO 3166 list (`Locale.getISOCountries()`); a registry with runtime `register(...)`. | Free text allows typos and duplicates. An enum bakes the tournament into code, so it cannot serve other tournaments. ISO lacks England, Scotland and Wales and its names differ from common usage. An immutable registry needs no synchronisation. |
| 12 | `TeamCode` is a normalised three-letter code (FIFA style). | Raw `String`; free-length codes. | The type makes invalid codes unrepresentable and prevents passing a display name by mistake. The format is strict; relax it if a tournament uses other schemes. |
| 13 | CSV (`code,displayName`) parsed with the JDK. | Properties, JSON or YAML; a database. | No dependencies, trivial to replace. A richer format is justified only when more fields are needed. |
| 14 | One `ReentrantLock` inside `InMemoryScoreBoard` guards all state. | `synchronized` methods; `ReadWriteLock`; `ConcurrentHashMap` with per-game locks; a single-threaded executor/actor; no thread-safety. | The critical sections are a few map operations, so a single lock is simplest and correct, and check-then-act rules (team already playing) need one atomic region anyway. The lock is a storage concern, so it lives in the implementation, not the interface. Finer-grained schemes can be adopted later without changing the API. |
| 15 | `getSummary()` copies under the lock and sorts outside it. | Sort while holding the lock. | Keeps the critical section short; the copy is immutable, so sorting needs no lock. |
| 16 | Logging with the JDK's `System.Logger`, outside the lock; rejected operations are not logged. | SLF4J or Log4j dependency; `java.util.logging` directly; logging rejections as well. | No runtime dependency, and any SLF4J/Log4j backend can still receive the output. I/O never extends the critical section. A rejection is already reported through the exception, so logging it too would be duplicate noise. |
| 17 | Non-null by default (`@NullMarked`, NullAway as an error); absence is `Optional`. | Runtime `Objects.requireNonNull` everywhere; nullable return values; no null checking. | Null-safety is proven at compile time instead of discovered at runtime. JSpecify is `provided` scope, so there is no runtime dependency. |
| 18 | Effectively-final locals and parameters; Error Prone `Var` requires `@Var` on deliberate reassignment. | The `final` keyword on every variable; Checkstyle `FinalLocalVariable`; convention only. | Less noise than `final` everywhere, with the same guarantee enforced by the compiler. |
| 19 | Errors are unchecked exceptions with specific types where callers may care (`UnknownTeamException`, `GameNotFoundException`). | One generic exception; checked exceptions; error codes. | Specific types allow targeted handling without forcing `throws` clauses on every caller. |
| 20 | Several tournaments run side by side: each board owns all of its state, with no statics. | A single global board with a tournament key; a registry of boards keyed by name. | Instances are isolated, trivially concurrent and easy to test. Managing a set of boards is a caller concern. |
| 21 | No audit trail, listeners or persistence in this version. | Event log, observer/listener callbacks for push updates, a repository port. | Out of scope for the brief and easy to add later at the seams described below. |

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
