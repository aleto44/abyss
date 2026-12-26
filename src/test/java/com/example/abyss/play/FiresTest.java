package com.example.abyss.play;

import com.example.abyss.delve.Who.Temper;
import com.example.abyss.item.Injuries;
import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import com.example.abyss.life.Person;
import com.example.abyss.mob.Pit;
import com.example.abyss.sound.Noises;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The other delvers by their fires at night: who lights one, and what comes of sleeping there. */
@Tag("slow")
class FiresTest extends Floor {

    @BeforeEach
    void night() {
        play.meets(new Pit(42, new Noises()));
        play.prey.pit.empty();
        air.day.set(22, air.age());
    }

    @AfterEach
    void day() {
        play.others.natural();
        play.prey.pit.natural();
        air.day.set(10, air.age());
    }

    private Other with(Temper t) {
        assertTrue(play.others.asks(t, 2, player.x + 5, Y, player.z));
        return play.others.near.getFirst();
    }

    /** They sit by it, and the player beside them. */
    private Other sits(Temper t) {
        Other o = with(t);
        assertTrue(until(40, () -> !play.keepers.fires().isEmpty()), o::state);
        assertTrue(until(20, () -> o.self.person().talking() || play.fires.by(o)), o::state);
        run(4);
        Person p = o.self.person();
        player.teleport(p.x() - 2, Y, p.z() + 1);
        run(0.2);
        return o;
    }

    private void picks(String part) {
        Town.Choice found = town.talk.choices.stream().filter(c -> c.label().contains(part)).findFirst().orElse(null);
        assertTrue(found != null, () -> part + " isn't there: " + town.talk.choices.stream().map(Town.Choice::label).toList());
        found.act().run();
    }

    private void sleeps(Other o) {
        town.meet(o.self.person());
        assertTrue(town.talk != null, o::state);
        picks("keep watch");
        if (town.talk != null) {
            town.leave();
        }
        assertTrue(until(40, play.body::calm));
        if (!play.sleep.on()) {
            play.sleep.lie();
        }
        assertTrue(play.sleep.on(), play::note);
        assertTrue(until(12, () -> !play.sleep.on()));
    }

    @Test
    void someWalkOnThroughTheNightAndMostDont() {
        var all = com.example.abyss.delve.Careers.of(42).all().stream().filter(l -> !l.dead() && !l.home() && l.temper != Temper.ROBBER).toList();
        long walk = all.stream().filter(Fires::walks).count();
        assertTrue(walk > 0 && walk < all.size() * 0.6, walk + " of " + all.size());
    }

    @Test
    void aFriendKeepsWatchAndNothingIsMissingAndNothingHeals() {
        Other o = sits(Temper.FRIEND);
        play.own.bag.put(new Item(Kind.SKIPSTONE));
        play.own.injuries.harm(Injuries.Part.LEFT_ARM, 2);
        Injuries.State was = play.own.injuries.of(Injuries.Part.LEFT_ARM);
        int things = play.own.bag.items().size();
        sleeps(o);
        assertTrue(air.hour() > 4 && air.hour() < 8, "it is " + air.hour());
        assertEquals(things, play.own.bag.items().size());
        assertEquals(was, play.own.injuries.of(Injuries.Part.LEFT_ARM));
    }

    @Test
    void whoIsFalseIsGoneInTheNightWithTheBestOfIt() {
        Other o = sits(Temper.FALSE);
        for (Kind k : new Kind[]{Kind.SKIPSTONE, Kind.BREAD, Kind.DRESSING, Kind.SHED_GLASS}) {
            play.own.bag.put(new Item(k));
        }
        int things = play.own.bag.items().size();
        sleeps(o);
        assertTrue(air.hour() > 22 || air.hour() < 5, "it is still night: " + air.hour());
        assertTrue(play.own.bag.items().size() <= things / 2, play.own.bag.items().toString());
        assertTrue(o.away() > 9 && o.away() < 45, o::state);
        assertTrue(play.keepers.fires().isEmpty());
    }

    @Test
    void nobodyLightsOneByDayAndNoRobberEver() {
        air.day.set(12, air.age());
        with(Temper.FRIEND);
        run(12);
        assertTrue(play.keepers.fires().isEmpty());
        play.others.natural();
        air.day.set(22, air.age());
        with(Temper.ROBBER);
        run(8);
        assertTrue(play.keepers.fires().isEmpty());
    }

    @Test
    void aFireWarms() {
        sits(Temper.FRIEND);
        assertTrue(play.fires.felt(f -> Math.max(0, 1 - Math.hypot(f[0] - player.x, f[2] - player.z) / 6)) > 0.2);
        assertFalse(play.fires.betrayed());
    }
}
