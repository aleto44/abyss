package com.example.abyss.mob;

import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import com.example.abyss.item.Loose;
import com.example.abyss.item.Lying;
import com.example.abyss.life.Things;
import com.example.abyss.world.air.Air;
import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.water.RaftGround;
import com.example.abyss.world.water.Rafts;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What is dropped on the back of something goes where that goes, and is still there when somebody comes back. */
class RidesTest {

    private static double left(Mob m, Loose l) {
        return Math.sin(m.yaw) * (l.x - m.x) - Math.cos(m.yaw) * (l.z - m.z);
    }

    private static double ahead(Mob m, Loose l) {
        return Math.cos(m.yaw) * (l.x - m.x) + Math.sin(m.yaw) * (l.z - m.z);
    }

    @Test
    void thingsStayOnTheOldOne() throws IOException {
        Wilds w = new Wilds(42);
        w.ground = w.pit.ground(new RaftGround(new Rafts(42), new Air(42).wind));
        Home old = w.homes(Layer.OCEANIA).get(Home.Kind.OLDONE).getFirst();
        w.run(0.1); // so that it is known what time it is, and with it where the Old One is
        w.visit(old, 20, 1);
        Mob m = w.pit.mobs().stream().filter(o -> o instanceof OldOne).findFirst().orElseThrow();
        w.one.x = m.x;
        w.one.z = m.z;
        w.one.y = m.y + 45;
        Loose l = w.drop(new Item(Kind.TORCH), m.x + 3, m.y + 45, m.z + 2, 1, 0, 0);
        w.run(3);
        assertTrue(l.rides(), "it lies on its back: " + (l.y - m.y) + " ground " + l.onGround + " waits " + l.waitingForChunks + " v " + l.vx + " " + l.vy + " at " + left(m, l) + " " + ahead(m, l) + " back " + m.back(left(m, l), ahead(m, l)) + " went " + (l.x - l.prevX) + " it " + m.vx + " " + m.vz);
        double a = left(m, l);
        double b = ahead(m, l);
        double most = 0;
        double wasX = l.x;
        for (int i = 0; i < 40 * 60; i++) {
            double x = l.x;
            double z = l.z;
            w.run(1 / 60.0);
            most = Math.max(most, Math.hypot(l.x - x, l.z - z));
        }
        assertTrue(Math.abs(l.x - wasX) + 1 > 0.5 && Math.hypot(left(m, l) - a, ahead(m, l) - b) < 0.1, "it slid: " + left(m, l) + " " + ahead(m, l) + " from " + a + " " + b);
        assertTrue(most < 1.6 / 60, "never faster than what it lies on: " + most * 60);
        assertEquals(m.y + m.back(a, b), l.y, 0.05, "it lies on the turf");
        // Kept and opened again.
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        w.lying.write(new DataOutputStream(out));
        Lying again = new Lying(Things::size);
        again.read(new DataInputStream(new ByteArrayInputStream(out.toByteArray())));
        assertEquals(1, again.all().size());
        w.run(20);
        again.tick(w.world, 1 / 60f, w.one.x, w.one.y, w.one.z, w.ground, w.seconds());
        Loose k = again.all().getFirst();
        assertTrue(k.rides() && Math.hypot(k.x - l.x, k.z - l.z) < 0.1, "found again on it");
        // Everybody goes away, and comes back when it has long swum on.
        w.one.y = 0;
        w.run(2);
        assertFalse(w.pit.mobs().contains(m));
        w.age += 900;
        w.run(0.1);
        w.visit(old, 20, 6);
        Mob now = w.pit.mobs().stream().filter(o -> o instanceof OldOne).findFirst().orElseThrow();
        assertTrue(l.rides() && Math.hypot(left(now, l) - a, ahead(now, l) - b) < 0.1, "it went along: " + left(now, l) + " " + ahead(now, l) + " from " + a + " " + b);
    }

    @Test
    void thingsStayOnALog() {
        Wilds w = new Wilds(42);
        w.breath = -1;
        Rafts rafts = new Rafts(42);
        w.ground = w.pit.ground(new RaftGround(rafts, new Air(42).wind));
        java.util.List<Rafts.Log> logs = new java.util.ArrayList<>();
        rafts.floatingNear(0, -3000, 400, logs);
        Rafts.Log log = logs.getFirst();
        w.one.x = log.x();
        w.one.z = log.z();
        w.one.y = com.example.abyss.world.water.OceaniaSea.LEVEL + 20;
        w.visit(new Home(1, Home.Kind.LOGBACK, log.x(), w.one.y, log.z(), 0, 1), 0, 0.5);
        Loose l = w.drop(new Item(Kind.TORCH), log.x(), com.example.abyss.world.water.OceaniaSea.LEVEL + 12, log.z(), 0, 0, 0);
        w.run(4);
        assertTrue(l.rides(), "it lies on the log " + l.y);
        double low = 1e9;
        double high = -1e9;
        for (int i = 0; i < 40; i++) {
            w.run(0.5);
            low = Math.min(low, l.y);
            high = Math.max(high, l.y);
        }
        assertTrue(l.rides() && high > low, "it goes up and down with it: " + low + " to " + high);
    }
}
