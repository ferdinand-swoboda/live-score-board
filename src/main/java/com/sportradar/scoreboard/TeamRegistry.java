package com.sportradar.scoreboard;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * The immutable set of teams eligible for a tournament. A game can only be started between registered teams.
 *
 * <p>Codes and display names are both unique (display names case-insensitively).
 */
public final class TeamRegistry {

    private static final String WORLD_CUP_RESOURCE = "world-cup-teams.csv";

    private final Map<TeamCode, Team> teamsByCode;

    private TeamRegistry(Map<TeamCode, Team> teamsByCode) {
        this.teamsByCode = teamsByCode;
    }

    /** Builds a registry from the given teams; rejects duplicate codes or display names. */
    public static TeamRegistry of(Collection<Team> teams) {
        Map<TeamCode, Team> byCode = new LinkedHashMap<>();
        Map<String, Team> byName = new LinkedHashMap<>();
        for (Team team : teams) {
            if (byCode.putIfAbsent(team.code(), team) != null) {
                throw new IllegalArgumentException("Duplicate team code: " + team.code());
            }
            String nameKey = team.displayName().toLowerCase(Locale.ROOT);
            if (byName.putIfAbsent(nameKey, team) != null) {
                throw new IllegalArgumentException("Duplicate team display name: " + team.displayName());
            }
        }
        return new TeamRegistry(Map.copyOf(byCode));
    }

    /**
     * Reads teams from CSV lines of the form {@code code,displayName}. Blank lines and lines starting
     * with {@code #} are ignored.
     */
    public static TeamRegistry fromCsv(Reader reader) {
        try (BufferedReader lines = new BufferedReader(reader)) {
            List<Team> teams = lines.lines()
                    .map(String::strip)
                    .filter(line -> !line.isEmpty() && !line.startsWith("#"))
                    .map(TeamRegistry::parseLine)
                    .toList();
            return of(teams);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** The bundled default registry ({@code world-cup-teams.csv} on the classpath). */
    public static TeamRegistry worldCup() {
        try (InputStream in = TeamRegistry.class.getClassLoader().getResourceAsStream(WORLD_CUP_RESOURCE)) {
            if (in == null) {
                throw new IllegalStateException(WORLD_CUP_RESOURCE + " not found on the classpath");
            }
            return fromCsv(new InputStreamReader(in, StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static Team parseLine(String line) {
        String[] parts = line.split(",", 2);
        if (parts.length != 2) {
            throw new IllegalArgumentException("Expected 'code,displayName' but was '" + line + "'");
        }
        return new Team(TeamCode.of(parts[0]), parts[1]);
    }

    public Optional<Team> find(TeamCode code) {
        return Optional.ofNullable(teamsByCode.get(code));
    }

    /** Returns the team for the code, or throws {@link UnknownTeamException}. */
    public Team require(TeamCode code) {
        return find(code).orElseThrow(() -> new UnknownTeamException(code));
    }

    public int size() {
        return teamsByCode.size();
    }

    @Override
    public String toString() {
        return "TeamRegistry" + teamsByCode.keySet().stream().sorted(Comparator.comparing(TeamCode::value)).toList();
    }
}
