# Live Score Board

Tracks the football matches currently in progress at a World Cup and their scores, and presents them as a ranked summary.

## Language

**Tournament**:
The named competition (e.g. "FIFA World Cup 2026") that a Board and its Team registry belong to. Several Tournaments can run side by side, each with its own Board.
_Avoid_: Competition, event, cup

**Board**:
The collection of all live Games. A Game is on the Board from the moment it starts until it finishes.
_Avoid_: Scoreboard (as two words in prose), leaderboard, table

**Game**:
A single football match in progress between a home Team and an away Team, with a current Score.
_Avoid_: Match, fixture

**Team**:
A national side taking part in the World Cup, identified by a Team code and shown under its display name. Only registered Teams can play a Game.
_Avoid_: Country, nation, side

**Team code**:
The short, unique identifier of a Team, e.g. `MEX`. It is what identifies a Team on the Board, never its display name.
_Avoid_: Team id, country code

**Display name**:
The human-readable name of a Team as shown in the Summary, e.g. "Mexico".
_Avoid_: Team name, label

**Team registry**:
The configured set of Teams eligible for the World Cup. A Game can only be started between Teams in the registry.
_Avoid_: Team list, team catalogue

**Home team** / **Away team**:
The two roles a Team plays in a Game. The roles are fixed when the Game starts.

**Score**:
The pair of goals counts, one for the home Team and one for the away Team, that a Game currently has. It always starts at 0 - 0.
_Avoid_: Result

**Total score**:
The sum of the home and away goals of a Game. It is the primary ranking key of the Summary.

**Summary**:
The ranked view of the Board: Games ordered by Total score descending, with ties broken by Start order (most recently started first).

**Start order**:
The order in which Games were added to the Board. Games that start later rank higher among equal Total scores (most recently added first). Score updates do not affect it.
_Avoid_: Recency, creation time
