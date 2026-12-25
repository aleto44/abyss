package com.example.abyss.play;

/** Something a player does with their light that is heard. What it sounds like is not decided here ({@code sound/Soundscape}). */
public enum Cue {
    /** A flame is lit, or goes out in water; a flare catches. */
    LIGHTS, HISS, FLARE,
    /** The shutter of a lantern. */
    SHUTTER,
    /** The bottled noon is opened, and shut. The dark lantern is lit, and put out. */
    UNCORKS, DARKENS,
    /** They lie down to sleep, and get up. */
    LIES,
    /** They blow a whistle that nobody near hears but by the breath in it. */
    WHISTLES
}
