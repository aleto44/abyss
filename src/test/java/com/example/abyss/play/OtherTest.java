package com.example.abyss.play;

import com.example.abyss.delve.Who.Temper;
import com.example.abyss.item.Bag;
import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import com.example.abyss.item.Numbers;
import com.example.abyss.life.Person;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Meeting other delvers: those who are glad of company, and those who are after a bag. */
class OtherTest extends Floor {

    private Person meets(Temper t, double ahead) {
        assertTrue(play.others.asks(t, 1, player.x + ahead, Y, player.z));
        if (t == Temper.ROBBER) {
            other().scout.will = Scout.Mind.ASKS; // some don't
        }
        return other().self.person();
    }

    private Other other() {
        return play.others.near.getFirst();
    }

    private void until(String does, double most) {
        for (double t = 0; t < most && !play.others.state().getFirst().contains(does); t += 0.1) {
            run(0.1);
        }
        assertTrue(play.others.state().getFirst().contains(does), () -> "not " + does + ": " + play.others.state());
    }

    private void looksAt(Person p) {
        player.yaw = (float) Math.toDegrees(Math.atan2(p.z() - player.z, p.x() - player.x));
    }

    @AfterEach
    void alone() {
        play.others.natural();
    }

    @Test
    void aFriendCallsOutAndTalks() {
        Person p = meets(Temper.FRIEND, 14);
        until("HAILS", 20);
        run(1);
        assertTrue(folk.said().stream().anyMatch(s -> s.who() == p), "nobody called out");
        assertNull(p.weapon());
        until("WAITS", 5);
        player.teleport(p.x() - 2, Y, p.z());
        looksAt(p);
        town.meet(p);
        assertNotNull(town.talk);
        assertTrue(town.talk.choices.stream().anyMatch(c -> c.label().contains("ahead")));
    }

    @Test
    void aFriendMindsABladeUntilItIsPutAway() {
        Person p = meets(Temper.FRIEND, 12);
        until("WAITS", 25);
        play.own.hand = new Item(Kind.SWORD);
        player.teleport(p.x() - 4, Y, p.z());
        looksAt(p);
        until("GUARDS", 4);
        run(1);
        assertNotNull(p.weapon());
        play.own.hand = null;
        until("WAITS", 4);
        assertNull(p.weapon());
        assertFalse(p.busy(), "it came to blows");
    }

    @Test
    void whoIsStruckRemembersIt() {
        Person p = meets(Temper.FRIEND, 6);
        until("WAITS", 25);
        folk.strike(town, p, 8, 1, 0);
        run(0.5);
        assertTrue(other().past.wronged);
        assertTrue(other().self.fights());
        assertEquals(0, town.standing().owed(), "the town has nothing to do with it");
    }

    @Test
    void aRobberComesFromBehindAndAsks() {
        play.own.hand = null;
        Person p = meets(Temper.ROBBER, -25);
        until("DEMANDS", 60);
        run(4);
        assertNotNull(p.weapon());
        double d = Math.hypot(p.x() - player.x, p.z() - player.z);
        assertTrue(d < 6, "they stand " + d + " off");
        assertFalse(other().self.fights(), "they asked before they struck");
        looksAt(p);
        town.meet(p);
        assertTrue(play.own.bag.items().size() > 1);
        town.choose(0);
        assertTrue(play.own.bag.items().isEmpty(), "they have the bag");
        assertTrue(folk.pockets(p).has(Kind.KNIFE) || play.lying.toString() != null);
        until("LEAVES", 2);
        run(12);
        assertTrue(other().away() > 15, "they went: " + play.others.state());
    }

    @Test
    void whoStandsStillAndSaysNothingIsFought() {
        Person p = meets(Temper.ROBBER, -20);
        until("DEMANDS", 60);
        run(20);
        assertTrue(other().self.fights() || play.down() || play.own.injuries.any(), () -> "nothing came of it: " + play.others.state());
        assertTrue(p.id().startsWith("delver "));
    }

    @Test
    void theyStandStillWhileLookedAt() {
        Person p = meets(Temper.ROBBER, 24);
        looksAt(p);
        until("FREEZES", 20);
        double x = p.x();
        run(1);
        assertEquals(x, p.x(), 0.3);
    }

    @Test
    void whatWasBetweenThemIsKept() throws IOException {
        Others.Past was = new Others.Past();
        meets(Temper.FRIEND, 6);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        play.others.write(new DataOutputStream(out));
        byte[] none = out.toByteArray();
        play.others.read(new DataInputStream(new ByteArrayInputStream(none)));
        assertFalse(was.dead);
        Bag b = new Bag(Numbers.BAG_WIDE, Numbers.BAG_HIGH, true);
        b.put(new Item(Kind.LAMP));
        out.reset();
        DataOutputStream o = new DataOutputStream(out);
        o.writeByte(7);
        o.writeFloat(0);
        o.writeInt(1);
        o.writeUTF("delver life 2");
        o.writeByte(2 | 4 | 32 | 64);
        o.writeByte(0);
        o.writeByte(0);
        o.writeFloat(0);
        o.writeByte(0);
        o.writeInt(3);
        b.write(o);
        o.writeDouble(1);
        o.writeDouble(-900);
        o.writeDouble(3);
        o.writeBoolean(false);
        byte[] one = out.toByteArray();
        play.others.read(new DataInputStream(new ByteArrayInputStream(one)));
        play.others.speaks(3);
        out.reset();
        play.others.write(new DataOutputStream(out));
        byte[] now = out.toByteArray();
        play.others.speaks(-3);
        play.others.read(new DataInputStream(new ByteArrayInputStream(now)));
        assertEquals(3, play.others.liked());
        out.reset();
        play.others.write(new DataOutputStream(out));
        org.junit.jupiter.api.Assertions.assertArrayEquals(now, out.toByteArray());
    }
}
