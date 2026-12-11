package com.sportradar.scoreboard;

/** A national side: identified by its {@link TeamCode}, shown under its display name. */
public record Team(TeamCode code, String displayName) {

    public Team(TeamCode code, String displayName) {
        String stripped = displayName.strip();
        if (stripped.isEmpty()) {
            throw new IllegalArgumentException("Team display name must not be blank");
        }
        this.code = code;
        this.displayName = stripped;
    }

    @Override
    public String toString() {
        return displayName + " (" + code + ")";
    }
}
