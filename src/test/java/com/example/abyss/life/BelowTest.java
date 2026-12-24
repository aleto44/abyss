package com.example.abyss.life;

import com.example.abyss.world.MovingGround;
import com.example.abyss.world.air.Breath;
import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.gen.ProceduralGenerator;
import com.example.abyss.world.gen.places.Place;
import com.example.abyss.world.gen.places.Places;
import com.example.abyss.world.water.OceaniaSea;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The works in the shelters below: they go by the breath and the tide alone, so they are where they are at any time, for everybody. */
@Tag("slow")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@Execution(ExecutionMode.SAME_THREAD)
class BelowTest {

    private static final long SEED = 42;

    private final ProceduralGenerator generator = new ProceduralGenerator(SEED);
    private Below below;

    @BeforeAll
    void wake() {
        below = new Below(SEED);
    }

    private Place go(Layer layer) throws InterruptedException {
        Place p = Places.of(SEED).shelter(layer, generator);
        below.at(p.x, p.y, p.z, 0);
        while (!below.near.settled()) {
            Thread.sleep(5);
        }
        below.at(p.x, p.y, p.z, 0);
        return p;
    }

    private static Place.Moving works(Place p, Place.Works what) {
        return p.moving.stream().filter(m -> m.what() == what).findFirst().orElseThrow();
    }

    /** The breath in the time of the simulation: so far into it, from 0 to 1. */
    private static float at(double phase) {
        return (float) (phase * Breath.PERIOD);
    }

    @Test
    void theWindShutsTheDoorAndOpensIt() throws InterruptedException {
        Place p = go(Layer.THE_THROAT);
        Place.Moving door = works(p, Place.Works.WIND_DOOR);
        assertEquals(1, Below.Disc.open(at(0.2)), 1e-6, "all the way open while the abyss breathes out");
        assertEquals(1, Below.Disc.open(at(0.45)), 1e-6, "and still in the lull after that");
        assertEquals(0, Below.Disc.open(at(0.7)), 1e-6, "shut while it breathes in");
        assertEquals(0, Below.Disc.open(at(0.95)), 1e-6);
        // Somebody in the middle of the doorway, a little beside its axis: pushed out of the stone when it is shut, let through when it stands open.
        MovingGround ground = below.ground(new None());
        double right = door.facing() - Math.PI / 2;
        double x = door.x() - 0.9 * Math.cos(right);
        double z = door.z() - 0.9 * Math.sin(right);
        double[] out = new double[3];
        boolean shut = ground.pushOut(x, door.y() - 1.2, z, 0.3, 1.8, null, at(0.7), out);
        assertTrue(shut, "nobody walks through it");
        assertFalse(ground.pushOut(x, door.y() - 1.2, z, 0.3, 1.8, null, at(0.2), out), "somebody walks through it");
        // It doesn't jump: a twentieth of a second is never more than a few hundredths of the way.
        for (double s = 0; s < Breath.PERIOD; s += 0.05) {
            assertTrue(Math.abs(Below.Disc.open(s + 0.05) - Below.Disc.open(s)) < 0.03, "at " + s);
        }
    }

    @Test
    void theTideRingsItsBellOnceInABreath() throws InterruptedException {
        Place p = go(Layer.OCEANIA);
        Below.Hammer hammer = new Below.Hammer(works(p, Place.Works.TIDE_HAMMER));
        Below.Bell bell = new Below.Bell(works(p, Place.Works.BELL), false);
        Mover.Pose pose = new Mover.Pose();
        double highest = -1e9;
        double when = 0;
        double most = 0;
        double swings = 0;
        for (double s = 0; s < Breath.PERIOD; s += 0.1) {
            hammer.at(s, pose);
            if (pose.y > highest) {
                highest = pose.y;
                when = s;
            }
            pose.tilt = 0;
            bell.at(s, pose);
            if (Math.abs(pose.tilt) > most) {
                most = Math.abs(pose.tilt);
                swings = s;
            }
        }
        assertTrue(most > 0.15 && Math.abs(when - swings) < 6, "it swings at " + swings + ", and the hammer is up at " + when);
        assertEquals(OceaniaSea.tide((float) when), highest - works(p, Place.Works.TIDE_HAMMER).y(), 0.06, "the hammer goes by the tide");
        // Up there it meets the bell, and at low tide it is well under it.
        hammer.at(when, pose);
        double head = pose.y + works(p, Place.Works.TIDE_HAMMER).size();
        bell.at(when, pose);
        double lip = pose.y;
        assertTrue(Math.abs(head - lip) < 1.6, "its head at " + head + ", the bell at " + lip);
    }

    @Test
    void theOtherBellRingsWhenSomebodyPullsTheLine() throws InterruptedException {
        Place p = go(Layer.CLOUD_FLOOR);
        Below.Bell bell = new Below.Bell(works(p, Place.Works.BELL), true);
        Mover.Pose pose = new Mover.Pose();
        bell.at(10, pose);
        assertEquals(0, pose.tilt, 1e-9, "nobody has rung it yet");
        bell.rung = 10;
        double most = 0;
        for (double s = 10; s < 14; s += 0.05) {
            bell.at(s, pose);
            most = Math.max(most, Math.abs(pose.tilt));
        }
        assertTrue(most > 0.2);
        bell.at(60, pose);
        assertEquals(0, pose.tilt, 0.01, "and it comes to rest");
        bell.at(100, pose);
        for (double s = 0; s < 3; s += 0.05) {
            pose.tilt = 0;
            bell.at(10 + s, pose);
            assertEquals(0, pose.tilt, 1e-9, "the clock has come round, and nobody has rung it since");
        }
        // A frame is drawn a little before the time it was rung at.
        bell.rung = 20;
        bell.at(19.99, pose);
        assertEquals(0, pose.tilt, 1e-9);
        bell.at(20.3, pose);
        assertTrue(Math.abs(pose.tilt) > 0.2);
        assertTrue(Math.hypot(works(p, Place.Works.PULL).x() - works(p, Place.Works.BELL).x(), works(p, Place.Works.PULL).z() - works(p, Place.Works.BELL).z()) > 15,
                "it hangs well away from the house");
    }

    @Test
    void thereIsAirInTheWaitingBellAndCoolInTheLastHouse() throws InterruptedException {
        Place bell = go(Layer.THE_DRAIN);
        Place.Refuge air = bell.refuges.stream().filter(r -> r.good() == Place.Good.AIR).findFirst().orElseThrow();
        assertTrue(below.near.has(Place.Good.AIR, air.x(), air.y() + 1, air.z()));
        assertFalse(below.near.has(Place.Good.AIR, air.x() + 8, air.y() + 1, air.z()));
        Place last = go(Layer.THE_BOILER);
        Place.Refuge cool = last.refuges.stream().filter(r -> r.good() == Place.Good.COOL).findFirst().orElseThrow();
        assertTrue(below.near.has(Place.Good.COOL, cool.x(), cool.y() + 1, cool.z()));
        assertFalse(below.near.has(Place.Good.COOL, last.x, last.y + 1, last.z));
    }

    /** No other ground that moves. */
    private static final class None implements MovingGround {
        @Override
        public boolean floor(double x, double z, double halfWidth, double minTop, double maxTop, float seconds, Contact out) {
            return false;
        }

        @Override
        public double top(Object piece, double x, double z, double halfWidth, float seconds) {
            return Double.NaN;
        }

        @Override
        public boolean pushOut(double x, double y, double z, double halfWidth, double height, Object standing, float seconds, double[] out) {
            return false;
        }
    }
}
