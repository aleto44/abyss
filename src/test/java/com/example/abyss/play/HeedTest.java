package com.example.abyss.play;

import com.example.abyss.delve.Who.Temper;
import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import com.example.abyss.life.Person;
import com.example.abyss.mob.Pit;
import com.example.abyss.sound.Noises;
import com.example.abyss.sound.Sound;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What the other delvers hear and see of light, and how they mind their own. */
class HeedTest extends Floor {

    private final Noises noises = new Noises();

    @BeforeEach
    void wild() {
        air.day.set(10, air.age());
        play.meets(new Pit(42, noises));
        play.prey.pit.empty();
    }

    @AfterEach
    void alone() {
        air.day.set(10, air.age());
        play.others.natural();
        play.prey.pit.natural();
    }

    private Other with(Temper t, int rank, double ahead) {
        assertTrue(play.others.asks(t, rank, player.x + ahead, Y, player.z));
        run(0.1);
        return play.others.near.getFirst();
    }

    private void night() {
        air.day.set(0, air.age());
        run(0.1);
    }

    private double from(Other o, double x, double z) {
        return Math.hypot(o.self.person().x() - x, o.self.person().z() - z);
    }

    @Test
    void aRobberGoesToWhereTheNoiseWasAndNotToWhoMadeIt() {
        Other o = with(Temper.ROBBER, 2, 50);
        double x = player.x + 50;
        double z = player.z + 24;
        noises.add(Sound.ROCK_HIT, x, Y + 1, z, 1, air.age());
        run(1);
        assertTrue(o.heed.on(), o::state);
        assertTrue(until(20, () -> from(o, x, z) < 11), () -> o.state() + ", " + from(o, x, z));
    }

    @Test
    void theyGoSoftlyThereAndCoverTheirLamp() {
        Other o = with(Temper.FRIEND, 2, 50);
        run(1);
        assertTrue(o.lamp());
        noises.add(Sound.ROCK_HIT, player.x + 50, Y + 1, player.z + 24, 1, air.age());
        run(0.6);
        assertFalse(o.lamp(), "it is covered at once");
        assertTrue(until(12, o::softly), o::state);
        assertTrue(until(45, o::lamp), "and open again when nothing comes of it");
    }

    @Test
    void whoIsWaryGoesTheOtherWay() {
        Other o = with(Temper.WARY, 2, 50);
        double x = player.x + 50;
        double z = player.z + 12;
        noises.add(Sound.ROCK_HIT, x, Y + 1, z, 1, air.age());
        double was = from(o, x, z);
        assertTrue(until(9, () -> from(o, x, z) > was + 3), o::state);
    }

    @Test
    void theSameNoiseOverAndOverIsNothingAnyMore() {
        Other o = with(Temper.NEEDY, 1, 50);
        for (int i = 0; i < 4; i++) {
            noises.add(Sound.ROCK_HIT, player.x + 50, Y + 1, player.z + 15, 1, air.age());
            run(9);
        }
        noises.add(Sound.ROCK_HIT, player.x + 50, Y + 1, player.z + 15, 1, air.age());
        run(1);
        assertFalse(o.heed.on());
    }

    @Test
    void whatIsTooFarOffIsNotHeard() {
        Other o = with(Temper.ROBBER, 2, 50);
        noises.add(Sound.DIG_LEAVES, player.x + 50, Y + 1, player.z + 60, 0.3f, air.age());
        run(1);
        assertFalse(o.heed.on());
    }

    @Test
    void aLightThatLiesAboutInTheDarkIsLookedInto() {
        night();
        Other o = with(Temper.ROBBER, 2, 60);
        double x = player.x + 60;
        double z = player.z + 26;
        play.lying.drop(new Item(Kind.LAMP), x, Y + 0.3, z, 0, 0, 0, 0, air.age());
        assertTrue(until(25, () -> from(o, x, z) < 11), () -> o.state() + ", " + from(o, x, z));
    }

    @Test
    void theirOwnLampShowsAtNightAndNotByDay() {
        Other o = with(Temper.FRIEND, 2, 50);
        run(0.5);
        assertTrue(o.lamp());
        assertEquals(0, o.hunted.glare());
        night();
        assertTrue(o.hunted.glare() > 40);
        play.prey.pit.put("SNUFFER", player.x + 62, Y, player.z, 0, 1);
        assertTrue(until(3, () -> !o.lamp()), "not with that about: " + o.state());
        assertEquals(0, o.hunted.glare());
    }

    @Test
    void whoGoesAlongGoesAsQuietlyAsThePlayer() {
        Other o = with(Temper.FRIEND, 2, 6);
        assertTrue(until(20, () -> o.state().contains(": WAITS")), o::state);
        Person p = o.self.person();
        player.teleport(p.x() - 1.8, Y, p.z());
        run(0.2);
        town.meet(p);
        town.talk.choices.stream().filter(c -> c.label().contains("Come with me")).findFirst().orElseThrow().act().run();
        town.leave();
        assertTrue(until(3, o::along), o::state);
        player.teleport(p.x() - 9, Y, p.z());
        input.descend = true;
        try {
            assertTrue(until(6, o::softly), o::state);
        } finally {
            input.descend = false;
        }
        assertTrue(o.lamp(), "by day it doesn't matter");
        night();
        play.lit("lamp");
        run(3);
        assertTrue(o.lamp(), "two lights are better than one");
        play.cover();
        assertTrue(until(2, () -> !o.lamp()), "they do as the player does");
        play.cover();
        assertTrue(until(4, o::lamp), "and open it again");
        player.teleport(p.x() - 9, Y, p.z());
        assertTrue(until(6, () -> !o.softly() && o.away() < 8), o::state);
    }
}
