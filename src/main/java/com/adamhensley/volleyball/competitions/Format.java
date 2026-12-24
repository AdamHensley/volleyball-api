package com.adamhensley.volleyball.competitions;

/** How many play on each side. */
public enum Format {
    TWOS(2),
    FOURS(4);

    private final int teamSize;

    Format(int teamSize) {
        this.teamSize = teamSize;
    }

    public int teamSize() {
        return teamSize;
    }
}
