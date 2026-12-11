package com.sportradar.scoreboard;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * The short, unique identifier of a team: a FIFA-style three-letter code such as {@code MEX}.
 * Input is trimmed and upper-cased, so {@code " mex "} and {@code "MEX"} are the same code.
 */
public record TeamCode(String value) {

    private static final Pattern FORMAT = Pattern.compile("[A-Z]{3}");

    public TeamCode(String value) {
        String normalised = value.strip().toUpperCase(Locale.ROOT);
        if (!FORMAT.matcher(normalised).matches()) {
            throw new IllegalArgumentException("Team code must be three letters, e.g. MEX, but was '" + normalised + "'");
        }
        this.value = normalised;
    }

    public static TeamCode of(String value) {
        return new TeamCode(value);
    }

    @Override
    public String toString() {
        return value;
    }
}
