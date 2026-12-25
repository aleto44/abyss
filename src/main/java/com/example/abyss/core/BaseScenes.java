package com.example.abyss.core;

import com.example.abyss.build.Work;
import com.example.abyss.build.Work.Sort;
import com.example.abyss.core.ViewCapture.View;
import com.example.abyss.entity.Player;
import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import com.example.abyss.item.Stuff;
import com.example.abyss.play.Play;

import java.util.ArrayList;
import java.util.List;

/**
 * Builds a base in a hollow of the real terrain for pictures of it (views called base-something), with the same looks and clicks a player
 * would need. Each picture goes on from the one before, so all of them are taken in one run.
 */
final class BaseScenes implements Scenes {

    /** The mouth of a hollow in the wall of the Forest Depths, on seed 42, open towards where x is more: its middle, and its floor at the lowest. */
    private static final double X = -939.5;
    static final double Y = -930;
    private static final double Z = -122;
    /** Where they stand in it. */
    static final double IN_X = -942.6;
    static final double IN_Z = -122.3;

    private static final List<String> NAMES = List.of("hollow", "beam", "frame", "gap", "front", "drawn", "door", "inside", "just-closed", "at-rest", "open", "far-end", "lift", "overgrown", "closed-over", "afar");

    static List<View> views() {
        List<View> out = new ArrayList<>();
        for (String name : NAMES) {
            out.add(new View("base-" + name, (float) X, (float) Y, (float) Z, 0, 0, ViewCapture.Kind.MEET, 700));
        }
        return out;
    }

    private final Player player;
    private final Play play;

    BaseScenes(Player player, Play play) {
        this.player = player;
        this.play = play;
    }

    @Override
    public boolean behind() {
        return false;
    }

    @Override
    public View approach(View v) {
        play.close();
        play.own.hand = null;
        play.own.injuries.clear();
        if (play.own.hooks.isEmpty()) {
            play.own.hooks.add(new Item(Kind.LAMP));
        }
        player.flying = true;
        for (Stuff s : Stuff.values()) {
            play.own.pouch.put(s, 999);
        }
        return new View(v.name(), (float) X, (float) Y, (float) Z, 0, 0, v.kind(), v.time());
    }

    @Override
    public View play(View v) {
        play.own.shed(); // whatever they wore in a picture before
        return switch (v.place().substring("base-".length())) {
            case "hollow" -> from(v, X + 8, Y + 2, Z + 1, X - 1, Y + 3.5, Z);
            case "beam" -> { // begun, and shown where it would go
                stand();
                pick(Sort.BEAM);
                click(X, floor(X, Z), Z);
                yield from(v, IN_X, floor(IN_X, IN_Z), IN_Z, X, Y + 9, Z);
            }
            case "frame" -> {
                stand();
                click(X, Y + 9, Z);
                click(X, Y + 4, Z);
                look(X - 1.2, floor(X - 1.2, Z - 0.7), Z - 0.7, X, Y + 4, Z - 3.9);
                press();
                stand();
                yield from(v, IN_X, floor(IN_X, IN_Z), IN_Z, X, Y + 3, Z + 0.6);
            }
            case "gap" -> {
                stand();
                pick(Sort.PLANKS);
                yield from(v, IN_X, floor(IN_X, IN_Z), IN_Z, X, Y + 2, Z + 1.3);
            }
            case "front" -> {
                stand();
                click(X, Y + 2, Z + 1.3);
                pick(Sort.STONES);
                click(X, Y + 2.8, Z - 0.9);
                pick(Sort.WOVEN);
                click(X, Y + 5.3, Z - 0.9);
                yield from(v, X + 6, Y + 2, Z + 1.5, X, Y + 3.6, Z);
            }
            case "drawn" -> {
                stand();
                pick(Sort.DOOR);
                click(X, Y + 1.15, Z + 0.55);
                yield from(v, IN_X, floor(IN_X, IN_Z), IN_Z, X, Y + 2.9, Z + 1.75);
            }
            case "door" -> {
                stand();
                click(X, Y + 2.9, Z + 1.75);
                pick(Sort.WINDOW);
                click(X, Y + 4.7, Z + 0.6);
                click(X, Y + 5.7, Z + 1.7);
                yield from(v, IN_X, floor(IN_X, IN_Z), IN_Z, X, Y + 3.2, Z + 0.7);
            }
            case "far-end" -> from(v, IN_X, floor(IN_X, IN_Z), IN_Z, IN_X - 4, Y + 3, IN_Z);
            case "inside" -> {
                stand();
                pick(Sort.CHEST);
                click(IN_X - 2, floor(IN_X - 2, IN_Z + 0.9), IN_Z + 0.9);
                pick(Sort.SHELF);
                click(IN_X - 0.4, Y + 4, IN_Z - 4);
                click(IN_X - 2.2, floor(IN_X - 2.2, IN_Z - 0.6), IN_Z - 0.6);
                pick(Sort.LAMP);
                click(IN_X + 1, Y + 14, IN_Z);
                play.pouch();
                show(Kind.EMBER_HEART, 0);
                show(Kind.ENDLESS_ROPE, 1);
                double rx = IN_X - 0.4;
                double rz = IN_Z + 1.3;
                play.devices.add(new com.example.abyss.item.Device(new Item(Kind.BLOOD_RELIC).given("delver"), rx, floor(rx, rz), rz, 0, -9e3, 0));
                yield from(v, X - 0.7, floor(X - 0.7, Z), Z, IN_X - 1.6, Y + 1.6, IN_Z + 0.2);
            }
            case "just-closed", "at-rest" -> { // the green that tells it is a place to get well
                play.shut(IN_X, floor(IN_X, IN_Z) + 1, IN_Z);
                play.homely(v.place().endsWith("rest") ? 60 : 1.5f);
                yield from(v, X - 0.7, floor(X - 0.7, Z), Z, IN_X - 1.6, Y + 1.6, IN_Z + 0.2);
            }
            case "open" -> {
                stand();
                pick(Sort.BANNER);
                look(X + 3, Y + 2, Z + 1.3, X, Y + 7, Z + 1.3);
                press();
                pick(Sort.LAMP);
                for (int i = 0; i < 2; i++) {
                    play.tint();
                }
                look(X + 3, Y + 2, Z - 1, X, Y + 3.3, Z - 1.2);
                press();
                play.pouch();
                look(X + 2, floor(X + 2, Z + 1), Z + 1, X, Y + 1.5, Z + 1);
                play.interact();
                play.works.still();
                yield from(v, X + 6, Y + 2, Z + 1.5, X, Y + 3.6, Z);
            }
            case "lift" -> { // from the rock that hangs over beside the mouth, down to the slope
                stand();
                pick(Sort.LIFT);
                look(X + 9.5, Y + 9, Z - 1.6, X + 8.3, Y + 14, Z - 1.6);
                press();
                look(X + 11, Y + 9, Z - 1.6, X + 8.3, Y - 20, Z - 1.6);
                press();
                pick(Sort.LADDER);
                double foot = floor(X + 4.5, Z + 4.4);
                look(X + 4.5, foot, Z + 4.4, X, foot + 0.6, Z + 4.4);
                press();
                look(X + 4.5, foot, Z + 4.4, X + 2.4, foot + 7, Z + 4.4);
                press();
                for (Work w : play.works.all()) {
                    if (w.sort == Sort.LIFT) {
                        play.works.crank(w);
                        for (int i = 0; i < 26; i++) {
                            play.works.tick(0.2f);
                        }
                        play.works.halt(w);
                    }
                }
                play.pouch();
                yield from(v, X + 16, Y + 3, Z + 5, X + 5, Y + 6, Z);
            }
            case "overgrown" -> {
                grows(1.35);
                yield from(v, X + 6, Y + 2, Z + 1.5, X, Y + 3.6, Z);
            }
            case "closed-over" -> {
                grows(4);
                yield from(v, X + 6, Y + 2, Z + 1.5, X, Y + 3.6, Z);
            }
            case "afar" -> from(v, X + 60, Y + 14, Z + 20, X, Y + 3, Z);
            default -> throw new IllegalArgumentException(v.name());
        };
    }

    /** What grew by itself in so many steps, on everything there. */
    private void grows(double steps) {
        for (Work w : List.copyOf(play.works.all())) {
            if (w.sort != Sort.GROWTH) {
                play.overgrowth.grow(w, steps * 3600 / 1.3);
            }
        }
    }

    private void show(Kind k, int nr) {
        play.works.all().stream().filter(w -> w.sort == Sort.SHELF).skip(nr).findFirst().ifPresent(w -> w.shown = new Item(k));
    }

    /** The floor under a place in the hollow. */
    private double floor(double x, double z) {
        for (int y = (int) Y + 3; y > Y - 12; y--) {
            int id = play.block((int) Math.floor(x), y, (int) Math.floor(z));
            if (id > 0 && com.example.abyss.world.voxel.VoxelType.isSolid(id)) {
                return y + 1;
            }
        }
        return Y;
    }

    private void stand() {
        player.teleport(IN_X, floor(IN_X, IN_Z), IN_Z);
        if (!play.builds()) {
            play.pouch();
        }
    }

    private void pick(Sort s) {
        play.builds(s);
    }

    /** They stand somewhere, and look at a point. */
    private View from(View v, double x, double y, double z, double tx, double ty, double tz) {
        look(x, y, z, tx, ty, tz);
        return new View(v.name(), (float) x, (float) y, (float) z, player.yaw, player.pitch, v.kind(), v.time());
    }

    private void look(double x, double y, double z, double tx, double ty, double tz) {
        player.teleport(x, y, z);
        double dx = tx - x;
        double dy = ty - y - Player.EYE_HEIGHT;
        double dz = tz - z;
        player.yaw = (float) Math.toDegrees(Math.atan2(dz, dx));
        player.pitch = (float) Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz)));
        eyes();
    }

    private float[] eyes() {
        double yaw = Math.toRadians(player.yaw);
        double pitch = Math.toRadians(player.pitch);
        float[] d = {(float) (Math.cos(pitch) * Math.cos(yaw)), (float) Math.sin(pitch), (float) (Math.cos(pitch) * Math.sin(yaw))};
        play.look(player.x, player.y + Player.EYE_HEIGHT, player.z, d[0], d[1], d[2]);
        return d;
    }

    /** From where they stand, they look at a point and press the right button. */
    private void click(double tx, double ty, double tz) {
        look(player.x, player.y, player.z, tx, ty, tz);
        press();
    }

    private void press() {
        float[] d = eyes();
        play.use(true, true, player.x, player.y + Player.EYE_HEIGHT, player.z, d[0], d[1], d[2], 0);
        String said = play.said();
        if (!said.isEmpty()) {
            log.accept(said);
        }
    }

    /** What went wrong, in what a delver would be told. */
    java.util.function.Consumer<String> log = said -> com.badlogic.gdx.Gdx.app.log("Base", "not built: " + said);
}
