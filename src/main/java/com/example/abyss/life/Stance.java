package com.example.abyss.life;

import com.example.abyss.item.Kind;

/** What somebody is at who follows no timetable: the player, or a townsman who has been startled out of theirs. */
public final class Stance {

    /** On foot, or how else they hold on or hold themselves. */
    public enum Way {FOOT, AIR, CLIMB, CLING, GLIDE, SWIM, YIELD, COWER}

    public Way way = Way.FOOT;
    /** Radians, 0 along +x. */
    public float yaw;
    /** The walk: where in it they are, in radians, and how much of it shows. */
    public float step;
    public float pace;
    /** Seconds, for what sways. */
    public float t;
    /** Which way the head is turned: to the left, and down, radians. */
    public float head;
    public float nod;
    /** What is in their hands, or null. */
    public Kind hand;
    /** How far through a blow they are, from 0 to 1; anything else for none. */
    public float blow = -1;
    /** How far something is held to the chest, 0 to 1; and before the eyes. */
    public float chest;
    public float close;
    /** What they do while they stand, or null. */
    Actor.Doing doing;
    /** How far fallen over, from 0 to 1. */
    public float fallen;
    /** How much they limp on the left leg, and on the right; 0 to 1. */
    public float limpLeft;
    public float limpRight;
    /** Whether an arm is held close, because it is broken; and how bent over they go. */
    public boolean leftHeld;
    public boolean rightHeld;
    public float bent;
}
