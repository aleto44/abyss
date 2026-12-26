package com.example.abyss.core;

import com.example.abyss.core.ViewCapture.View;
import com.example.abyss.entity.Body;
import com.example.abyss.entity.Player;
import com.example.abyss.life.Person;
import com.example.abyss.play.Play;
import com.example.abyss.world.World;
import com.example.abyss.world.air.Air;
import com.example.abyss.world.gen.Layer;
import com.example.abyss.world.gen.ProceduralGenerator;
import com.example.abyss.world.gen.places.Place;
import com.example.abyss.world.gen.places.Places;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * Pictures of those who live in the shelters below, at home (keep-house: whoever is first in it; -2 and on the others; -talk while the player talks with them, -bed at night, -dark once nobody keeps the lamp any more, -relic when
 * somebody reaches for the blood relic there).
 */
final class KeeperScenes implements Scenes {

    private static final float TICK = 1 / 60f;
    private static final Map<String, Layer> HOUSES = Map.of("stove", Layer.THE_EDGE, "low", Layer.FOREST_DEPTHS, "tether", Layer.HANGING_GARDENS, "wind", Layer.THE_THROAT, "rain", Layer.CLOUD_FLOOR,
            "bracket", Layer.THE_SPLINTERS, "hanger", Layer.UPSIDE_DOWN_FOREST, "tide", Layer.OCEANIA, "bell", Layer.THE_DRAIN, "last", Layer.THE_BOILER);

    static List<View> views() {
        List<View> out = new ArrayList<>();
        for (String h : HOUSES.keySet().stream().sorted(Comparator.comparing(HOUSES::get)).toList()) {
            out.add(of(h));
            out.add(of(h + "-talk"));
            out.add(of(h + "-dark"));
            out.add(of(h + "-bed@23"));
        }
        for (String s : List.of("stove-2", "low-2", "low-3", "bracket-2", "bracket-3", "wind-relic", "tide-relic", "last-relic", "low-mule", "low-shop", "stove-sells", "bell-in", "fire@22", "fire-talk@22", "fire-false@22")) {
            out.add(of(s));
        }
        return out;
    }

    private static View of(String name) {
        return new View("keep-" + name, 0, 0, 0, 0, 0, ViewCapture.Kind.MEET, 700);
    }

    static boolean has(String name) {
        return name.startsWith("keep-");
    }

    private final World world;
    private final Air air;
    private final Player player;
    private final Play play;

    KeeperScenes(World world, Air air, Player player, Play play) {
        this.world = world;
        this.air = air;
        this.player = player;
        this.play = play;
    }

    @Override
    public boolean behind() {
        return false;
    }

    /** Somewhere a delver might be for the night: one of the places in the Forest Depths. */
    private static double[] hollow() {
        List<double[]> all = Places.of(AbyssGame.SEED).spots(Layer.FOREST_DEPTHS, new ProceduralGenerator(AbyssGame.SEED));
        return all.get(2 % all.size());
    }

    private static boolean fire(View v) {
        return v.place().startsWith("keep-fire");
    }

    /** Somebody by their fire: from the side, talking, or in the middle of the night after they were asked to keep watch and didn't mean it. */
    private View fire(View v, String what) {
        double[] at = hollow();
        air.setTime(v.time());
        play.folk().patient = true;
        play.others.natural();
        com.example.abyss.delve.Who.Temper temper = what.equals("false") ? com.example.abyss.delve.Who.Temper.FALSE : com.example.abyss.delve.Who.Temper.FRIEND;
        for (int i = 0; i < 40; i++) {
            double a = i * 2.4;
            double r = 0.5 * i;
            if (play.others.asks(temper, 2, at[0] + r * Math.cos(a), at[1], at[2] + r * Math.sin(a))) {
                pass(1);
                if (!play.keepers.fires().isEmpty()) {
                    break;
                }
            }
        }
        pass(14);
        play.keepers.fires().forEach(s -> System.out.printf("[capture] %s: %s%n", v.name(), s));
        play.others.state().forEach(s -> System.out.printf("[capture] %s: %s%n", v.name(), s));
        Person who = play.folk().near().stream().filter(o -> !o.dead() && o.y() < -900).findFirst().orElse(null);
        if (who == null) {
            return look(v, at[0], at[1], at[2], at[0] + 3, at[1], at[2]);
        }
        View w = round(v, who.x() + Math.cos(who.yaw()) * 0.7, who.y() + 0.7, who.z() + Math.sin(who.yaw()) * 0.7, who.yaw() + 0.6, 3.4);
        pass(3);
        if (what.equals("talk") || what.equals("false")) {
            play.others.meets(0);
            pass(1);
            if (what.equals("false")) {
                play.others.says(0);
                pass(9);
                play.others.state().forEach(s -> System.out.printf("[capture] %s, after: %s%n", v.name(), s));
                System.out.printf("[capture] %s, after: %s, it is %.1f, %d things left%n", v.name(), play.note(), air.hour(), play.own.bag.items().size());
            }
        }
        return w;
    }

    private static Place place(View v) {
        return Places.of(AbyssGame.SEED).shelter(HOUSES.get(v.place().split("-")[1]), new ProceduralGenerator(AbyssGame.SEED));
    }

    @Override
    public View approach(View v) {
        play.close();
        play.clean();
        play.own.shed();
        play.own.hand = null;
        play.own.injuries.clear();
        play.keepers.anew();
        if (fire(v)) {
            double[] at = hollow();
            return new View(v.name(), (float) at[0], (float) at[1] + 1, (float) at[2], 0, 0, v.kind(), v.time());
        }
        Place.Refuge r = place(v).refuges.getFirst();
        return new View(v.name(), (float) r.x(), (float) r.y() + 0.2f, (float) r.z(), 0, 0, v.kind(), v.time());
    }

    @Override
    public View play(View v) {
        String[] name = v.place().split("-");
        String what = name.length > 2 ? name[2] : "1";
        if (fire(v)) {
            return fire(v, what);
        }
        Place p = place(v);
        Place.Refuge r = p.refuges.getFirst();
        air.setTime(v.time());
        play.folk().patient = true;
        if (what.equals("dark")) {
            air.setTime((float) (v.time() + 12 * 24 * com.example.abyss.world.air.Day.HOUR));
            play.keepers.dies(p.layer, 9);
        }
        player.teleport(r.x(), r.y() + 0.1, r.z());
        pass(1);
        // How they look and where they stand is worked out on other threads, which take their time as clocks tell it.
        for (int i = 0; i < 100 && !what.equals("dark") && play.keepers.state().isEmpty(); i++) {
            try {
                Thread.sleep(50);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            pass(0.4);
        }
        pass(4);
        if (what.equals("in")) {
            float t = (float) air.time();
            air.setTime(t + com.example.abyss.world.air.Breath.untilEruption(t) - 48);
            pass(44); // in good time before it erupts
        }
        play.keepers.state().forEach(s -> System.out.printf("[capture] %s: %s%n", v.name(), s));
        if (what.equals("dark")) {
            return room(v, r, r.x(), r.y() + 1, r.z(), 9);
        }
        if (what.equals("mule")) {
            Place.Moving m = p.moving.stream().filter(o -> o.what() == Place.Works.MULE).findFirst().orElseThrow();
            return round(v, m.x(), m.y() + 1, m.z(), m.facing(), 3.4);
        }
        int nr = what.matches("[2-9]") ? what.charAt(0) - '1' : 0;
        List<Person> there = play.folk().near().stream().filter(o -> o.role() != null && play.keepers.lives(o) >= 0).toList();
        Person who = there.stream().filter(o -> play.keepers.lives(o) == nr).findFirst().orElse(there.isEmpty() ? null : there.getFirst());
        if (who == null) {
            System.out.printf("[capture] %s: nobody is there%n", v.name());
            return room(v, r, r.x(), r.y() + 1, r.z(), 9);
        }
        if (what.equals("relic")) {
            Place.Post o = p.posts.stream().filter(q -> q.task() == Place.Task.RELIC).findFirst().orElseThrow();
            round(v, o.x(), o.y() + 0.5, o.z(), o.facing(), 1.9);
            pass(4);
            return look(v, player.x, player.y, player.z, o.x(), o.y() + 0.7, o.z());
        }
        View w = round(v, who.x(), who.y() + (what.equals("bed") ? 0.7 : 1.2), who.z(), who.yaw(), what.equals("talk") ? 1.9 : 3);
        if (what.equals("shop") || what.equals("sells")) {
            if (what.equals("sells")) {
                play.own.bag.put(new com.example.abyss.item.Item(com.example.abyss.item.Kind.SKIPSTONE));
                play.own.bag.put(new com.example.abyss.item.Item(com.example.abyss.item.Kind.SHED_GLASS));
            }
            play.keepers.meets(nr);
            play.keepers.trades(nr, what.equals("sells"));
            pass(1);
            return look(v, player.x, player.y, player.z, who.x(), who.y() + 1.2, who.z());
        }
        if (what.equals("talk")) {
            play.keepers.meets(nr);
            pass(1.2);
            return look(v, player.x, player.y, player.z, who.x(), who.y() + 1.2, who.z());
        }
        return w;
    }

    /** From before something, so far off, or wherever else round it there is somewhere to stand and nothing between. */
    private View round(View v, double x, double y, double z, double facing, double far) {
        double most = -1e9;
        double[] best = {x + far, y - 1.2, z};
        for (double off : new double[]{far, far * 0.8, far * 0.6, far * 1.3}) {
            for (int k = 0; k < 24; k++) {
                double turn = k * Math.PI / 12;
                double px = x + off * Math.cos(facing + turn);
                double pz = z + off * Math.sin(facing + turn);
                for (double feet = y - 2.4; feet < y + 0.8; feet += 0.25) {
                    if (Body.overlapsSolid(world, px - 0.3, feet, pz - 0.3, px + 0.3, feet + 1.8, pz + 0.3) || !Body.overlapsSolid(world, px - 0.3, feet - 0.3, pz - 0.3, px + 0.3, feet, pz + 0.3)
                            || !clear(px, feet + 1.6, pz, x, y, z)) {
                        continue;
                    }
                    double score = -Math.abs(Math.IEEEremainder(turn + 0.45, 2 * Math.PI)) - 0.8 * Math.abs(off - far) - 0.5 * Math.abs(feet + 1.2 - y);
                    if (score > most) {
                        most = score;
                        best = new double[]{px, feet, pz};
                    }
                }
            }
        }
        return look(v, best[0], best[1], best[2], x, y, z);
    }

    /** From inside a room, as far back in it as there is room. */
    private View room(View v, Place.Refuge r, double x, double y, double z, double far) {
        double most = -1;
        double[] best = {r.x(), r.y(), r.z()};
        for (int k = 0; k < 400; k++) {
            double a = k * 2.39996;
            double off = Math.sqrt(k / 400.0) * Math.max(r.halfWidth(), r.halfDepth());
            double px = r.x() + off * Math.cos(a);
            double pz = r.z() + off * Math.sin(a);
            double feet = r.y() + 0.05;
            if (r.has(px, feet + 0.5, pz) && off > most && off < far && !Body.overlapsSolid(world, px - 0.4, feet + 0.05, pz - 0.4, px + 0.4, feet + 1.8, pz + 0.4) && clear(px, feet + 1.6, pz, x, y + 0.4, z)) {
                most = off;
                best = new double[]{px, feet, pz};
            }
        }
        return look(v, best[0], best[1], best[2], x, y, z);
    }

    private boolean clear(double x, double y, double z, double tx, double ty, double tz) {
        double d = Math.sqrt((tx - x) * (tx - x) + (ty - y) * (ty - y) + (tz - z) * (tz - z));
        for (double t = 0.2; t < d - 0.5; t += 0.15) {
            double px = x + (tx - x) * t / d;
            double py = y + (ty - y) * t / d;
            double pz = z + (tz - z) * t / d;
            if (Body.overlapsSolid(world, px - 0.05, py - 0.05, pz - 0.05, px + 0.05, py + 0.05, pz + 0.05)) {
                return false;
            }
        }
        return true;
    }

    private View look(View v, double x, double y, double z, double tx, double ty, double tz) {
        if (Math.hypot(player.x - x, player.z - z) > 0.01) {
            player.teleport(x, y, z);
            player.flying = player.noclip = false;
            player.onGround = true;
        }
        double ey = player.y + Player.EYE_HEIGHT;
        player.yaw = (float) Math.toDegrees(Math.atan2(tz - z, tx - x));
        player.pitch = (float) Math.toDegrees(Math.atan2(ty - ey, Math.hypot(tx - x, tz - z)));
        return new View(v.name(), (float) player.x, (float) player.y, (float) player.z, player.yaw, player.pitch, v.kind(), v.time());
    }

    private void pass(double seconds) {
        for (int i = 0; i < Math.round(seconds * 60); i++) {
            air.tick(TICK);
            play.tick(TICK);
        }
    }
}
