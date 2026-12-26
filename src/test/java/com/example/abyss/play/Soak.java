package com.example.abyss.play;

import com.example.abyss.delve.Careers;
import com.example.abyss.delve.Terrain;
import com.example.abyss.delve.Who;
import com.example.abyss.entity.Player;
import com.example.abyss.entity.PlayerInput;
import com.example.abyss.life.Folk;
import com.example.abyss.life.Life;
import com.example.abyss.life.Person;
import com.example.abyss.mob.Pit;
import com.example.abyss.sound.Noises;
import com.example.abyss.world.air.Air;
import com.example.abyss.world.edit.Regrowth;
import com.example.abyss.world.edit.WorldEdits;
import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.power.Powers;

import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;

/**
 * The delvers of a seed in the world as it is, with what lives there: each for a while by themselves, or going along with somebody who is now here and now there.
 * Writes down what came of it. Arguments: seed, layer, seconds for each, {@code lives} or {@code along}, and how many at most.
 */
final class Soak {

    private static final float TICK = 1 / 60f;

    public static void main(String[] args) throws Exception {
        long seed = Long.parseLong(args[0]);
        Layer layer = Layer.valueOf(args[1]);
        double most = Double.parseDouble(args[2]);
        boolean along = args[3].equals("along");
        String[] beasts = args[3].equals("lives") || along ? new String[0] : args[3].split(","); // or the creatures that come upon them, one after another
        int many = args.length > 4 ? Integer.parseInt(args[4]) : 99;
        Terrain land = new Terrain(seed);
        Air air = new Air(seed);
        air.day.set(11, 0);
        WorldEdits edits = new WorldEdits();
        land.world.keepEdits(edits, air::age);
        Play[] play = new Play[1];
        Regrowth regrowth = new Regrowth(land.world, edits, (x, y, z) -> false, (x, y, z) -> { });
        Powers powers = new Powers(land.world, air, regrowth, (x, y, z) -> false, (x, y, z) -> play[0].changed(x, y, z));
        Life life = new Life(seed, air.day);
        while (!life.ready()) {
            Thread.sleep(20);
        }
        Folk folk = life.folk(land.world);
        folk.patient = true;
        List<double[]> spots = com.example.abyss.world.gen.places.Places.of(seed).spots(layer, land.generator());
        List<Who> all = Careers.of(seed).all().stream().filter(l -> !l.dead() && !l.home() && l.at() == layer).map(l -> Who.of(l, spots.get(Math.floorMod(l.spot(), spots.size())))).toList();
        System.out.println(layer + ": " + all.size());
        int nr = 0;
        for (Who w : all) {
            if (nr++ >= many) {
                break;
            }
            if (args.length > 5 && nr != Integer.parseInt(args[5])) {
                continue;
            }
            land.round(w.x(), w.y(), w.z(), 3, 2, 3);
            Player player = new Player(0, 0, 0);
            play[0] = new Play(land.world, player, air, powers, seed);
            Play p = play[0];
            p.arrive(folk, seed);
            p.meets(new Pit(seed, new Noises()));
            PlayerInput input = new PlayerInput();
            player.teleport(w.x() + (along ? 3 : 20), w.y() + (along ? 0 : 14), w.z());
            player.flying = !along;
            Who.Temper temper = along ? Who.Temper.FRIEND : w.temper();
            if (!p.others.asks(temper, w.rank(), w.dice() % 1000, w.x(), w.y(), w.z(), false)) {
                System.out.println("  nowhere to stand");
                continue;
            }
            Other o = p.others.near.getFirst();
            Person who = o.self.person();
            System.out.println("  " + o.state() + " has " + who.hooks().stream().map(i -> i.kind().name()).toList());
            if (along) {
                double[] by = null; // beside them, on something: three blocks to the side may be over an edge
                for (int i = 0; i < 24 && by == null; i++) {
                    double[] s = com.example.abyss.delve.Legs.stand(land.world, who.x() + Math.cos(i) * 3, who.y(), who.z() + Math.sin(i) * 3);
                    by = s != null && Math.abs(s[1] - who.y()) < 3 && Math.hypot(s[0] - who.x(), s[2] - who.z()) < 6 ? s : null;
                }
                if (by != null) {
                    player.teleport(by[0], by[1], by[2]);
                }
                o.past.met = true;
                o.goesAlong();
            }
            if (beasts.length > 0) {
                p.prey.pit.empty();
                double[] by = null;
                for (int i = 0; i < 24 && by == null; i++) {
                    double[] s = com.example.abyss.delve.Legs.stand(land.world, who.x() + Math.cos(i) * (9 - i / 5), who.y() + 1, who.z() + Math.sin(i) * (9 - i / 5));
                    by = s != null && Math.abs(s[1] - who.y()) < 4 && Math.hypot(s[0] - who.x(), s[2] - who.z()) > 4 ? s : null;
                }
                String kind = beasts[nr % beasts.length];
                System.out.println("    " + kind + " x" + (by == null ? 0 : p.prey.pit.put(kind, by[0], by[1], by[2], Math.atan2(who.z() - by[2], who.x() - by[0]), 70 + nr)));
            }
            Map<String, Integer> did = new TreeMap<>();
            Random dice = new Random(seed + nr);
            double worst = 0;
            double slowest = 0;
            long sum = 0;
            int ticks = 0;
            int asked = 0;
            int came = 0;
            double since = 0;
            String was = "";
            for (double t = 0; t < most && !who.dead(); t += TICK) {
                if (along && (since += TICK) > 45 || along && since > 3 && Math.hypot(who.x() - player.x, who.z() - player.z) < 8 && Math.abs(who.y() - player.y) < 5) {
                    came += since < 45 && asked > 0 ? 1 : 0;
                    if (since >= 45) {
                        System.out.printf("    %.0fs: not there: %s, wants %.1f %.1f %.1f%s%s%n", t, o.state(), player.x, player.y, player.z, p.down() ? ", who is down" : "", o.waits() ? ", waits at the rope" : "");
                    }
                    double[] to = null;
                    for (int i = 0; i < 60 && to == null; i++) {
                        double a = dice.nextDouble() * 6.28;
                        double d = 12 + dice.nextDouble() * 12;
                        to = com.example.abyss.delve.Legs.stand(land.world, who.x() + Math.cos(a) * d, who.y() + dice.nextDouble() * 16 - 10, who.z() + Math.sin(a) * d);
                    }
                    if (to == null) {
                        System.out.println("    nowhere to go");
                        break;
                    }
                    player.teleport(to[0], to[1], to[2]);
                    player.flying = false;
                    land.round(to[0], to[1], to[2], 3, 2, 3);
                    asked++;
                    since = 0;
                }
                float health = who.health();
                long t0 = System.nanoTime();
                p.looks(TICK);
                air.tick(TICK);
                player.tick(land.world, input, TICK);
                p.tick(TICK);
                powers.tick(TICK);
                double ms = (System.nanoTime() - t0) / 1e6;
                sum += (long) (ms * 1000);
                ticks++;
                slowest = ticks > 200 ? Math.max(slowest, ms) : 0;
                p.own.injuries.heal(9);
                String now = o.state().replaceAll(".*: ([A-Z]+[a-z ]*) at.*", "$1");
                did.merge(now, 1, Integer::sum);
                if (who.health() < health - 0.02f || !now.equals(was) && did.get(now) == 1) {
                    System.out.printf("    %.0fs %.2f: %s; near: %s%n", t, who.health(), o.state(), p.prey.pit.around(who.x(), who.y(), who.z(), 12).stream().map(m -> m.kind() + (m.dead() ? " dead" : m.means() ? " hunts" : "")).toList());
                }
                was = now;
                if (System.getenv("TRACE") != null && ticks % 15 == 0 && o.self.fights()) {
                    System.out.printf("      %.2f %.2f %.1f %.1f %.1f yaw %.1f able %s %s; %s%n", t, who.health(), who.x(), who.y(), who.z(), who.yaw(), o.self.able(), who.weapon(),
                            p.prey.pit.all().stream().map(m -> m.toString()).toList());
                }
            }
            did.replaceAll((k, v) -> v / 60);
            System.out.printf("    %s seconds of %s; %.2f ms a tick, %.0f at most%s%n", who.dead() ? "DEAD after" : "", did, sum / 1000.0 / Math.max(1, ticks), slowest, along ? "; came " + came + " of " + (asked - 1) : "");
            p.others.natural();
            folk.leave(p.town);
            p.finds.close();
        }
        life.close();
        System.exit(0);
    }
}
