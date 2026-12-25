package com.example.abyss.life;

import com.example.abyss.item.Injuries;
import com.example.abyss.item.Kind;

/**
 * A blow of somebody's that got through to a visitor: with what, how hard, and where it landed.
 *
 * @param much  what it would take off somebody of the town
 * @param at    which part of them it landed on
 * @param fromX where it came from
 * @param by    whose it was
 */
public record Hit(Kind with, Cut.Way way, boolean heavy, float much, Injuries.Part at, double fromX, double fromZ, Person by) {
}
