package com.sportradar.scoreboard;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.StringReader;
import java.util.List;
import org.junit.jupiter.api.Test;

class TeamRegistryTest {

    @Test
    void teamCodeIsTrimmedAndUpperCased() {
        assertThat(TeamCode.of(" mex ")).isEqualTo(TeamCode.of("MEX"));
        assertThat(TeamCode.of("mex")).hasToString("MEX");
    }

    @Test
    void teamCodeMustBeThreeLetters() {
        assertThatThrownBy(() -> TeamCode.of("MEXI")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> TeamCode.of("M3X")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> TeamCode.of(" ")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void teamRejectsBlankDisplayNameAndHasReadableToString() {
        assertThatThrownBy(() -> new Team(TeamCode.of("MEX"), " ")).isInstanceOf(IllegalArgumentException.class);
        assertThat(new Team(TeamCode.of("MEX"), " Mexico ")).hasToString("Mexico (MEX)");
    }

    @Test
    void findsRegisteredTeamsByCode() {
        TeamRegistry registry = TeamRegistry.of(List.of(new Team(TeamCode.of("MEX"), "Mexico")));

        assertThat(registry.find(TeamCode.of("mex"))).contains(new Team(TeamCode.of("MEX"), "Mexico"));
        assertThat(registry.find(TeamCode.of("CAN"))).isEmpty();
        assertThatThrownBy(() -> registry.require(TeamCode.of("CAN"))).isInstanceOf(UnknownTeamException.class);
    }

    @Test
    void rejectsDuplicateCodesAndDisplayNames() {
        Team mexico = new Team(TeamCode.of("MEX"), "Mexico");

        assertThatThrownBy(() -> TeamRegistry.of(List.of(mexico, new Team(TeamCode.of("MEX"), "Other"))))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("code");
        assertThatThrownBy(() -> TeamRegistry.of(List.of(mexico, new Team(TeamCode.of("MXC"), "MEXICO"))))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("display name");
    }

    @Test
    void parsesCsvIgnoringCommentsAndBlankLines() {
        TeamRegistry registry = TeamRegistry.fromCsv(new StringReader("# header\n\nENG, England\nSCO,Scotland\n"));

        assertThat(registry.size()).isEqualTo(2);
        assertThat(registry.require(TeamCode.of("ENG")).displayName()).isEqualTo("England");
    }

    @Test
    void rejectsMalformedCsvLine() {
        assertThatThrownBy(() -> TeamRegistry.fromCsv(new StringReader("MEX Mexico")))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void bundledWorldCupRegistryContainsTheDefaultTeams() {
        TeamRegistry registry = TeamRegistry.worldCup();

        assertThat(registry.size()).isEqualTo(10);
        assertThat(registry.require(TeamCode.of("URU")).displayName()).isEqualTo("Uruguay");
    }
}
