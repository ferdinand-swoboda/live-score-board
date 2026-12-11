package com.sportradar.scoreboard;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ScoreBoardTest {

    private static final TeamCode MEX = TeamCode.of("MEX");
    private static final TeamCode CAN = TeamCode.of("CAN");
    private static final TeamCode ESP = TeamCode.of("ESP");
    private static final TeamCode BRA = TeamCode.of("BRA");
    private static final TeamCode GER = TeamCode.of("GER");
    private static final TeamCode FRA = TeamCode.of("FRA");
    private static final TeamCode URU = TeamCode.of("URU");
    private static final TeamCode ITA = TeamCode.of("ITA");
    private static final TeamCode ARG = TeamCode.of("ARG");
    private static final TeamCode AUS = TeamCode.of("AUS");

    private ScoreBoard board;

    @BeforeEach
    void setUp() {
        board = ScoreBoard.create("Test Cup", TeamRegistry.worldCup());
    }

    @Test
    void startedGameAppearsAtZeroZero() {
        board.startGame(MEX, CAN);

        assertThat(summaryLines()).containsExactly("Mexico 0 - Canada 0");
    }

    @Test
    void updateScoreReplacesTheScore() {
        GameId game = board.startGame(MEX, CAN);

        board.updateScore(game, 0, 5);
        board.updateScore(game, 1, 5);

        assertThat(summaryLines()).containsExactly("Mexico 1 - Canada 5");
    }

    @Test
    void scoreMayBeCorrectedDownwards() {
        GameId game = board.startGame(MEX, CAN);
        board.updateScore(game, 2, 0);

        board.updateScore(game, 1, 0);

        assertThat(summaryLines()).containsExactly("Mexico 1 - Canada 0");
    }

    @Test
    void negativeScoresAreRejectedAndLeaveTheGameUntouched() {
        GameId game = board.startGame(MEX, CAN);

        assertThatThrownBy(() -> board.updateScore(game, -1, 0)).isInstanceOf(IllegalArgumentException.class);

        assertThat(summaryLines()).containsExactly("Mexico 0 - Canada 0");
    }

    @Test
    void finishedGameIsRemovedAndItsTeamsMayPlayAgain() {
        GameId game = board.startGame(MEX, CAN);

        board.finishGame(game);

        assertThat(board.getSummary()).isEmpty();
        assertThat(board.startGame(MEX, CAN)).isNotEqualTo(game);
    }

    @Test
    void summaryMatchesTheExampleFromTheBrief() {
        GameId mexicoCanada = board.startGame(MEX, CAN);
        GameId spainBrazil = board.startGame(ESP, BRA);
        GameId germanyFrance = board.startGame(GER, FRA);
        GameId uruguayItaly = board.startGame(URU, ITA);
        GameId argentinaAustralia = board.startGame(ARG, AUS);
        board.updateScore(mexicoCanada, 0, 5);
        board.updateScore(spainBrazil, 10, 2);
        board.updateScore(germanyFrance, 2, 2);
        board.updateScore(uruguayItaly, 6, 6);
        board.updateScore(argentinaAustralia, 3, 1);

        assertThat(summaryLines()).containsExactly(
                "Uruguay 6 - Italy 6",
                "Spain 10 - Brazil 2",
                "Mexico 0 - Canada 5",
                "Argentina 3 - Australia 1",
                "Germany 2 - France 2");
    }

    @Test
    void updatingAScoreDoesNotChangeStartOrderTieBreak() {
        GameId first = board.startGame(MEX, CAN);
        GameId second = board.startGame(ESP, BRA);
        board.updateScore(second, 1, 0);
        board.updateScore(first, 0, 1);

        assertThat(summaryLines()).containsExactly("Spain 1 - Brazil 0", "Mexico 0 - Canada 1");
    }

    @Test
    void summaryIsAnImmutableSnapshot() {
        GameId game = board.startGame(MEX, CAN);
        List<GameSummary> before = board.getSummary();

        board.updateScore(game, 3, 3);

        assertThat(before).extracting(GameSummary::toString).containsExactly("Mexico 0 - Canada 0");
        assertThatThrownBy(() -> before.add(before.getFirst())).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void rejectsGameBetweenATeamAndItself() {
        assertThatThrownBy(() -> board.startGame(MEX, MEX)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsUnregisteredTeams() {
        assertThatThrownBy(() -> board.startGame(MEX, TeamCode.of("XXX"))).isInstanceOf(UnknownTeamException.class);
        assertThat(board.getSummary()).isEmpty();
    }

    @Test
    void rejectsStartingAGameForATeamThatIsAlreadyPlaying() {
        board.startGame(MEX, CAN);

        assertThatThrownBy(() -> board.startGame(MEX, ESP)).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> board.startGame(ESP, CAN)).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> board.startGame(CAN, MEX)).isInstanceOf(IllegalStateException.class);
        assertThat(board.getSummary()).hasSize(1);
    }

    @Test
    void failedStartDoesNotLeaveTeamsMarkedAsPlaying() {
        board.startGame(MEX, CAN);
        assertThatThrownBy(() -> board.startGame(ESP, CAN)).isInstanceOf(IllegalStateException.class);

        assertThat(board.startGame(ESP, BRA)).isNotNull();
    }

    @Test
    void operationsOnNonLiveGamesFail() {
        GameId game = board.startGame(MEX, CAN);
        board.finishGame(game);

        assertThatThrownBy(() -> board.updateScore(game, 1, 0)).isInstanceOf(GameNotFoundException.class);
        assertThatThrownBy(() -> board.finishGame(game)).isInstanceOf(GameNotFoundException.class);
    }

    @Test
    void idsFromAnotherBoardAreNotMistakenForLocalGames() {
        ScoreBoard other = ScoreBoard.create("Other Cup", TeamRegistry.worldCup());
        GameId foreign = other.startGame(MEX, CAN);
        board.startGame(MEX, CAN);

        assertThatThrownBy(() -> board.finishGame(foreign)).isInstanceOf(GameNotFoundException.class);
        assertThat(board.getSummary()).hasSize(1);
        assertThat(other.getSummary()).hasSize(1);
    }

    @Test
    void boardsOfDifferentTournamentsAreIndependent() {
        ScoreBoard other = ScoreBoard.create("Other Cup", TeamRegistry.worldCup());

        board.startGame(MEX, CAN);

        assertThat(other.getSummary()).isEmpty();
        assertThat(other.startGame(MEX, CAN)).isNotNull();
    }

    @Test
    void boardTokenComesFromTheInjectedSupplier() {
        UUID token = new UUID(0, 1);
        ScoreBoard injected = ScoreBoard.create("Token Cup", TeamRegistry.worldCup(), () -> token);

        assertThat(injected.startGame(MEX, CAN).boardToken()).isEqualTo(token);
    }

    @Test
    void tournamentNameMustNotBeBlank() {
        assertThatThrownBy(() -> ScoreBoard.create(" ", TeamRegistry.worldCup()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void entitiesHaveReadableStringRepresentations() {
        GameId game = board.startGame(MEX, CAN);
        board.updateScore(game, 0, 5);

        assertThat(game).hasToString("#1");
        assertThat(new Score(0, 5)).hasToString("0 - 5");
        assertThat(board.getSummary().getFirst()).hasToString("Mexico 0 - Canada 5");
        assertThat(board).hasToString("Test Cup - live score board\n1. Mexico 0 - Canada 5");
        assertThat(ScoreBoard.create("Empty Cup", TeamRegistry.worldCup()))
                .hasToString("Empty Cup - live score board\n(no live games)");
    }

    private List<String> summaryLines() {
        return board.getSummary().stream().map(GameSummary::toString).toList();
    }
}
