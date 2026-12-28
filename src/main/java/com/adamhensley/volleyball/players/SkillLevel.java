package com.adamhensley.volleyball.players;

/** Beach volleyball's skill levels, lowest first. Keep them in order, so that they can be compared. */
public enum SkillLevel {
    /** Also called Rec. */
    C,
    B,
    BB,
    A,
    AA,
    /** Also called Open. */
    AAA;

    public static final String DESCRIPTION = "Lowest to highest: C (Rec), B, BB, A, AA, AAA (Open)";
}
