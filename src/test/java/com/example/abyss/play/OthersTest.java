package com.example.abyss.play;

import com.example.abyss.art.Art;
import com.example.abyss.art.Beam;
import com.example.abyss.art.Crescent;
import com.example.abyss.art.FarBlow;
import com.example.abyss.art.Gale;
import com.example.abyss.art.Honey;
import com.example.abyss.art.Knives;
import com.example.abyss.art.Line;
import com.example.abyss.art.Moon;
import com.example.abyss.art.Silk;
import com.example.abyss.art.SlowLight;
import com.example.abyss.art.User;
import com.example.abyss.art.Whip;
import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import com.example.abyss.life.Person;
import com.example.abyss.world.voxel.VoxelType;
import com.example.abyss.art.Field;
import com.example.abyss.item.Injuries.Part;
import com.example.abyss.item.Injuries.State;
import com.example.abyss.life.Cut;
import com.example.abyss.life.Hit;
import com.example.abyss.life.Weapon;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What artifacts do in somebody else's hands: the same as in the player's, and to the player. */
@Tag("slow")
class OthersTest extends Floor {

    private Ground ground;
    private Art art;
    private Person p;
    private User they;
    private float was;

    /** Somebody stands so far ahead of the player, and has the thing in their hand. */
    private void theirs(double far) {
        ground = play.arts.ground;
        art = play.arts.art;
        p = partner("person", null);
        stand(p.x(), p.z(), far);
        they = ground.user(p);
        run(0.05);
        town.rests();
        play.own.injuries.clear();
        was = town.beaten();
    }

    /** From their hand to the middle of the player. */
    private float[] atThem() {
        return from(they.hand());
    }

    /** They look at the player. */
    private float[] looks() {
        return from(new double[]{they.x(), they.y() + they.eyes(), they.z()});
    }

    private float[] from(double[] h) {
        double x = player.x - h[0];
        double y = player.y + player.height * 0.6 - h[1];
        double z = player.z - h[2];
        double n = Math.sqrt(x * x + y * y + z * z);
        return new float[]{(float) (x / n), (float) (y / n), (float) (z / n)};
    }

    private void hurts(double within) {
        assertTrue(until(within, () -> town.beaten() > was || play.down()), "it did nothing to them");
        assertFalse(p.dead(), "and nothing to whoever used it");
    }

    @Test
    void theirKnivesGoForThePlayer() {
        theirs(5);
        Knives k = art.add(new Knives(ground, they, new Item(Kind.HOUND_KNIVES)));
        k.lets(they.hand());
        run(0.3);
        k.goes(ground.me);
        hurts(6);
    }

    @Test
    void theirMoonFliesAtThePlayer() {
        theirs(5);
        Moon m = art.add(new Moon(ground, they));
        for (int i = 0; i < 60; i++) {
            m.circles(TICK);
        }
        run(0.05);
        m.circles(TICK);
        m.shoots(looks());
        hurts(4);
    }

    @Test
    void theirCrescentHitsThePlayerAndComesBackToThem() {
        theirs(6);
        Crescent c = art.add(new Crescent(ground, they, new Item(Kind.CRESCENT), looks(), 6, 0, 0, true));
        hurts(4);
        assertTrue(until(8, () -> !art.all().contains(c)), "it is still about");
        assertTrue(p.weapon() == Kind.CRESCENT || play.lying.all().stream().anyMatch(l -> l.item.kind() == Kind.CRESCENT), "it is in their hand, or lies there");
    }

    @Test
    void theirHarpoonDrawsThePlayerToThem() {
        theirs(8);
        Line l = art.add(new Line(ground, they, new Item(Kind.GIVE_AND_TAKE), they.hand(), atThem(), 27));
        hurts(3);
        assertTrue(l.in() == ground.me, "it is stuck in them");
        double far = Math.hypot(player.x - p.x(), player.z - p.z());
        l.pulls(true);
        run(1);
        assertTrue(Math.hypot(player.x - p.x(), player.z - p.z()) < far - 1, "and they are drawn along");
    }

    @Test
    void theirWhipAndTheirFarFistReachThePlayer() {
        theirs(4.5);
        art.add(new Whip(ground, they, looks(), new float[]{0, -1, 0}, true));
        hurts(2);
        theirs(12);
        art.add(new FarBlow(ground, they, looks(), true));
        hurts(3);
    }

    @Test
    void theirLastWordLeavesNothingInItsWay() {
        theirs(14);
        int a = (int) Math.floor(player.x) - bx + 7; // a wall halfway between them
        int b = (int) Math.floor(player.z) - bz;
        box(a, b - 3, 0, a, b + 3, 4, VoxelType.STONE);
        int wall = cubes(a, b - 3, 0, a, b + 3, 4);
        art.add(new Beam(ground, they, they.hand(), atThem()));
        assertTrue(until(4, () -> play.down()), "they still stand there");
        assertTrue(cubes(a, b - 3, 0, a, b + 3, 4) < wall - 8 * 64, "and so does the wall");
        assertFalse(p.dead());
    }

    @Test
    void whoIsTakenWholeByItLeavesNothingAndIsMadeAgain() {
        theirs(14);
        takes(new Item(Kind.SWORD));
        art.add(new Beam(ground, they, they.hand(), atThem()));
        assertTrue(until(4, () -> play.down()));
        assertTrue(play.fallen.isEmpty(), "a body lies there");
        assertEquals(0, play.lying.all().stream().filter(l -> l.item.kind() == Kind.SWORD).count(), "and their sword is gone as well");
        assertFalse(play.places().isEmpty(), "the relic can make them again");
    }

    @Test
    void whatNothingStopsGoesThroughThePlayersArmorAndTheirSword() {
        theirs(2);
        play.own.clothe(new Item(Kind.PLATES));
        takes(new Item(Kind.SWORD));
        assertTrue(town.parted(player.x + 0.5, player.y + 1.2, player.z, p));
        assertNull(play.own.hand, "the sword is in two");
        town.hurt(new Hit(Kind.THIN_EDGE, Cut.Way.KEEN, false, 10, Part.LEFT_ARM, p.x(), p.z(), p));
        assertEquals(State.GONE, play.own.injuries.of(Part.LEFT_ARM), "and their arm is off, plates or not");
        takes(new Item(Kind.THIN_EDGE));
        assertFalse(town.parted(player.x + 0.5, player.y + 1.2, player.z, p), "one such blade stops another");
    }

    @Test
    void whatTheyDoToSomebodyElseIsNotThePlayersDoing() {
        theirs(9);
        Person q = town.folk.around(player.x, player.y, player.z, 60).stream().filter(o -> o != p).findFirst().orElse(null);
        assertNull(q, "nobody else is up here");
        Weapon axe = Weapon.AXE;
        float owed = town.standing().owed();
        // They are their own target here: what counts is whose doing it is.
        Field.Met on = ground.touch(player.x, player.y + 1.2, player.z, new float[]{1, 0, 0}, 12, java.util.Set.of(play));
        assertNotNull(on);
        ground.lands(they, Field.Blow.heavy(axe, 1), on, player.x, player.y + 1.2, player.z, new float[]{1, 0, 0}, new float[]{0, -1, 0});
        assertTrue(p.health() < 100 || p.dead(), "it hurt them");
        assertEquals(owed, town.standing().owed());
    }

    @Test
    void theirWindBlowsThePlayerAway() {
        theirs(4);
        double x = player.x;
        art.add(new Gale(ground, they, 1));
        run(1.5);
        assertTrue(player.x < x - 0.5, "the wind out of their bottle blows the player away: " + (player.x - x));
    }

    @Test
    void theirCandleAndTheirThickAirSlowThePlayerAndNotThemselves() {
        theirs(3);
        SlowLight candle = art.add(new SlowLight(ground, they.self(), at -> {
            at[0] = they.x();
            at[1] = they.y() + 1;
            at[2] = they.z();
            return true;
        }));
        Honey air = art.add(new Honey(they));
        air.up(true);
        run(0.5);
        assertTrue(candle.pace(play, player.x, player.y + 1, player.z, 5) < 0.5f, "the candle slows the player");
        assertTrue(candle.pace(p, p.x(), p.y() + 1, p.z(), 5) == 1, "and not whose it is");
        assertTrue(air.pace(play, player.x, player.y + 1, player.z, 5) < 1, "so does the thick air");
        assertTrue(air.pace(p, p.x(), p.y() + 1, p.z(), 5) == 1);
    }

    @Test
    void theirSilkHoldsThePlayer() {
        theirs(6);
        Silk s = art.add(new Silk(ground, they, atThem(), 12, true, null));
        assertTrue(until(2, s::held), "it caught nothing");
    }
}
