package com.example.abyss.play;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Align;
import com.example.abyss.entity.Gifts;
import com.example.abyss.entity.Player;
import com.example.abyss.item.Bag;
import com.example.abyss.item.Device;
import com.example.abyss.item.Finds;
import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import com.example.abyss.item.Loose;
import com.example.abyss.item.Remains;
import com.example.abyss.item.Injuries;
import com.example.abyss.build.Furnish;
import com.example.abyss.build.Work;
import com.example.abyss.life.Affine;
import com.example.abyss.life.Fittings;
import com.example.abyss.life.Flames;
import com.example.abyss.life.Folk;
import com.example.abyss.life.Helmet;
import com.example.abyss.life.Life;
import com.example.abyss.life.Marks;
import com.example.abyss.life.Outfit;
import com.example.abyss.life.Person;
import com.example.abyss.life.Puppet;
import com.example.abyss.life.Relic;
import com.example.abyss.life.Stage;
import com.example.abyss.life.Stance;
import com.example.abyss.life.Sculpt;
import com.example.abyss.life.Things;
import com.example.abyss.life.Water;

import com.example.abyss.render.Camera;
import com.example.abyss.render.Sheets;
import com.example.abyss.settings.Keys;
import com.example.abyss.settings.Settings.Level;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/** Shows what a player holds, wears, sees lying about and has laid out before them ({@link Play}). Only reads; main thread only. */
public final class PlayView {

    private static final float SEEN = 95;
    private static final float MARKED = 42;
    private static final float[] UPWARD = {0, 1, 0};
    /** Something this many times its own size away is a dot, and left out. */
    private static final float DOT = 170;
    /** How bright what is laid out is at the least, in the dark of the abyss as in a house. */
    private static final float READABLE = 0.9f;
    /** Seen through their own eyes, what is open hangs so many blocks before them. */
    private static final float BEFORE = 3.5f;
    /** What is open trails behind them by so many seconds' way, and by so many blocks at most. */
    private static final float TRAILS = 0.045f;
    private static final float TRAILS_MOST = 0.3f;
    /** How wide the lines beside the pointer are at most, in pixels. */
    private static final float TIP = 340;
    /** What is written on the screen was laid out for letters of so many pixels; for others it goes further apart. */
    private static final float LAID = 15;
    /** How big letters beside a grid are at most, in its slots: bigger ones would run into each other; there is more room between what is sold. */
    private static final float LABEL = 0.45f, SOLD = 0.58f;
    /** Seen from outside, how far their head turns after the look, and how far round that may be before it stops trying, in degrees. */
    private static final float HEAD_TURNS = 60;
    private static final float HEAD_LETS_GO = 130;

    private final Play play;
    private final Marks marks = new Marks();
    private final Puppet puppet = new Puppet();
    /** Themselves with what is hurt in red, as only they see it. */
    private final Puppet felt = new Puppet();
    /** The bodies they left, as they lie there. */
    private final Map<Remains, Puppet> left = new IdentityHashMap<>();
    private final Stance lying = new Stance();
    private final WakeView wakes = new WakeView();
    private final BookView book;
    private final WorldBookView worldBook;
    private final WellView well;
    private final ChillView chill;
    private final MendView mend;
    private final HallView hall;
    private final NamesView names;
    private final OpeningView opening;
    /** What is in their hands while they read. */
    private static final Item READ = new Item(Kind.BOOK);
    private final BuildingView building;
    /** Whether they are seen from outside. */
    private boolean third;
    private final Stance stance = new Stance();
    private final Affine[] one = {new Affine()};
    private final Vector3 at = new Vector3();
    private final GlyphLayout layout = new GlyphLayout();
    private final Lettering lettering = new Lettering();
    private final Matrix4 plane = new Matrix4();
    /** Where what is open hangs, how far it has come out, and how far it trails behind them. */
    private final Hang hang = new Hang();
    private float out;
    private final Vector3 trail = new Vector3();
    private final Vector3 point = new Vector3();
    private float open = 1;
    private int sinceOpen;
    private double seconds;
    private float close;

    public PlayView(Play play) {
        this.play = play;
        building = new BuildingView(play);
        book = new BookView(play);
        worldBook = new WorldBookView(play.worldBook, play.player);
        well = new WellView(play);
        chill = new ChillView(play);
        mend = new MendView(play);
        hall = new HallView(play);
        names = new NamesView(play);
        opening = new OpeningView(play);
    }

    /** What they are about to build, if they do. */
    public void building(ShapeRenderer shapes, Vector3 camera) {
        building.ghost(shapes, camera, seconds);
    }

    // ------------------------------------------------------------------ in the world

    /**
     * Puts everything on the stage.
     *
     * @param from   where it is seen from
     * @param time   the time to draw at
     * @param feet   the player's, between the last tick and this one
     * @param third  whether they are seen from outside
     * @param fade   how far they fade then, because they are right before the camera: 0 to 1
     */
    public void show(Stage stage, Camera from, double time, Vector3 eye, double feetX, double feetY, double feetZ, float alpha, float dt, boolean third, float fade) {
        Vector3 camera = from.position;
        seconds += dt;
        moved = dt;
        eyeX = camera.x;
        eyeY = camera.y;
        eyeZ = camera.z;
        this.third = third;
        later = true; // what hangs from their hand is drawn once that is
        world(stage, camera, time);
        later = false;
        hall.show(stage, book.pages, camera, time, dt == 0);
        names.show(book.pages, camera);
        if (!worldBook.out()) { // a helmet that is just being put on would be before it
            opening.show(stage, from, eye, alpha, third);
        }
        play.drop.show(stage, camera);
        dress();
        if (sinceOpen-- <= 0) {
            sinceOpen = 15;
            open = Life.open(play.world, feetX, feetY, feetZ);
        }
        close += ((play.examining && play.own.hand != null ? 1 : 0) - close) * Math.min(1, dt * 12);
        if (!play.body.shown()) {
            arts(stage, camera, time);
            return; // there is nobody
        }
        if (play.grown.closed() > 0) {
            stage.fade(third ? fade : 0);
        }
        if (play.grown.boulder(stage, (float) (feetX - camera.x), (float) (feetY - camera.y), (float) (feetZ - camera.z), third, open)) {
            stage.fade(0); // they are in there
        } else if (third) {
            stage.fade(fade);
            outside(stage, (float) (feetX - camera.x), (float) (feetY - camera.y), (float) (feetZ - camera.z), new double[]{feetX, feetY, feetZ}, alpha, dt);
            stage.fade(0);
        } else if (play.laid() > 0.12f) {
            // Bound and on their back, they look down along themselves.
            stance.headless = true;
            outside(stage, (float) (feetX - camera.x), (float) (feetY - camera.y), (float) (feetZ - camera.z), new double[]{feetX, feetY, feetZ}, alpha, dt);
            stance.headless = false;
        } else {
            stance.forget();
            inside(stage, alpha, eye);
        }
        arts(stage, camera, time);
        // Seen from outside, it comes out where their head is turned to.
        chill.show(stage, marks, camera, eye, third ? stance.yaw - stance.head : (float) Math.toRadians(play.player.yaw), third ? -stance.nod : (float) Math.toRadians(play.player.pitch),
                (float) (eye.y - feetY), third, time, open);
        mend.show(stage, marks, (float) (feetX - camera.x), (float) (feetY - camera.y), (float) (feetZ - camera.z), (float) Math.toRadians(third ? play.player.facing(alpha) : play.player.yaw), third,
                eye.x - camera.x, eye.y - camera.y, eye.z - camera.z, time, open);
        book.show(stage, puppet, from, third, alpha, dt, open);
        spread(stage, from, time, third, dt, (float) (feetY + Player.HEIGHT / 2 - camera.y), (float) (feetX - camera.x), (float) (feetZ - camera.z));
        Player p = play.player;
        if (play.mist.on) {
            mist(stage, (float) (feetX - camera.x), (float) (feetY - camera.y), (float) (feetZ - camera.z), time);
        }
        if (p.gifts.way == Gifts.Way.STREAM) {
            mist(stage, (float) (feetX - camera.x), (float) (feetY - camera.y), (float) (feetZ - camera.z), time * 5);
        }
    }

    /** Puts the book of the world on the stage, whatever else goes on: even somebody who is dead can leave. {@code dt} is how much time really went by. */
    public void worldBook(Stage stage, Camera from, float alpha, float dt) {
        worldBook.show(stage, book.pages, play.down() ? null : puppet, from, third, alpha, dt, open); // who is dead has no hands to hold it in
    }

    /** How dark it is behind the book of the world, 0 to 1: as dark as it is without it. */
    public float behindWorldBook() {
        return play.worldBook.isOpen() ? dark() : 0;
    }

    /** The dark there, right behind the book: after the scene, which it hides. */
    public void behindWorldBook(ShapeRenderer shapes, Camera from) {
        worldBook.behind(shapes, from, dark());
    }

    private float dark() {
        return Math.max(Math.max(play.opening.dark(), play.sleep.dark()), Math.max(play.body.dark(), play.town == null ? 0 : play.town.dark()));
    }

    /** The mouse on it, from -1 to 1 to the right and up. True if that shut it. */
    public boolean turns(double x, double y, boolean pressed, boolean held) {
        return worldBook.mouse(x, y, pressed, held);
    }

    /** Greys what stands still. */
    public void still(ShapeRenderer shapes, int width, int height) {
        worldBook.still(shapes, width, height);
    }

    /** Where in the window something in it is, as {@link #turns} counts it, or null: for checks. */
    public float[] inWorldBook(String what) {
        return worldBook.at(what);
    }

    /** The player as they are, standing somewhere with what is in their hands: for pictures. */
    public void stand(Stage stage, Vector3 camera, double x, double y, double z, float yaw, float t) {
        settle();
        Stance s = new Stance();
        s.yaw = yaw;
        s.t = t;
        puppet.show(stage, s, play.own.hand, play.own.hooks, (float) (x - camera.x), (float) (y - camera.y), (float) (z - camera.z), Life.open(play.world, x, y, z));
    }

    private boolean later;

    /** What artifacts have going on in the world. */
    private void arts(Stage stage, Vector3 camera, double time) {
        play.arts.art.show(stage, camera.x, camera.y, camera.z, time);
        play.arts.marks(stage, camera.x, camera.y, camera.z);
    }

    /** What lies about and is set up. */
    public void world(Stage stage, Vector3 camera, double time) {
        book.pages.clear();
        Flames.at(time);
        play.fires.show(stage, camera);
        for (Loose l : play.lying.all()) {
            float x = (float) (l.lerpX(1) - camera.x);
            float y = (float) (l.lerpY(1) - camera.y);
            float z = (float) (l.lerpZ(1) - camera.z);
            if (l.sticks) {
                stuck(stage, l, x, y, z);
                continue;
            }
            lying(stage, l.item, x, y, z, l.yaw, time, System.identityHashCode(l) & 0xFFF, l.x, l.y, l.z);
            if (play.burns(l)) {
                Flames.flare(stage, x, y, z, 31);
            }
        }
        for (Finds.Find f : play.near) {
            lying(stage, plain(f.kind()), (float) (f.x() - camera.x), (float) (f.y() - camera.y), (float) (f.z() - camera.z), f.yaw(), time, (int) f.key() & 0xFFF, f.x(), f.y(), f.z());
        }
        if (play.town != null) {
            for (Town.Laid l : play.town.laid()) {
                lying(stage, l.item(), (float) (l.x() - camera.x), (float) (l.y() - camera.y), (float) (l.z() - camera.z), l.yaw(), time, l.nr() * 97, l.x(), l.y(), l.z());
            }
        }
        fittings(stage, camera, time);
        well.show(stage, marks, camera, time);
        play.aiming.shots.show(stage, camera.x, camera.y, camera.z, 1);
        if (!later) {
            arts(stage, camera, time);
        }
        play.blade.strewn.show(stage, camera.x, camera.y, camera.z, (x, y, z) -> Life.open(play.world, x, y, z));
        for (Remains r : play.fallen) {
            fallen(stage, r, (float) (r.lerpX(1) - camera.x), (float) (r.lerpY(1) - camera.y), (float) (r.lerpZ(1) - camera.z));
        }
        for (Other o : play.others.near) {
            Shrouds.Lies l = play.shrouds.of(o.self.person());
            if (l != null) {
                shroud(stage, l, (float) (l.x() - camera.x), (float) (l.y() - camera.y), (float) (l.z() - camera.z));
            }
        }
        if (play.town != null) {
            Condition.Place p = play.town.relic();
            float x = (float) (p.x() - camera.x);
            float y = (float) (p.y() - camera.y);
            float z = (float) (p.z() - camera.z);
            float away = (float) Math.sqrt(x * x + y * y + z * z);
            if (play.fate.hard()) {
                // There is none. What lies there among the candles is the oldest helmet anybody knows of.
                if (away < SEEN) {
                    one[0].stand(x, y, z, p.yaw(), Puppet.UNIT * 1.12f);
                    stage.add(Helmet.figure(), Helmet.figure().colours(), lod(away), one, open(p.x(), p.y(), p.z()), x, y + 0.2f, z, 0.5f);
                }
            } else if (away < 2 * DOT) {
                one[0].stand(x, y, z, p.yaw(), Puppet.UNIT);
                stage.add(Relic.big(), Relic.big().colours(), lod(away * 0.6f), one, open(p.x(), p.y(), p.z()), x, y + 1, z, 1.6f);
            }
        }
        for (Device d : play.devices) {
            float x = (float) (d.x - camera.x);
            float y = (float) (d.y - camera.y);
            float z = (float) (d.z - camera.z);
            Things.Thing t = Things.of(d.kind());
            float away = (float) Math.sqrt(x * x + y * y + z * z);
            switch (d.kind()) {
                case ENDLESS_ROPE -> play.hung.show(stage, d, camera.x, camera.y, camera.z, !third, 1);
                case COIL -> {
                    float open = open(d.x, d.y, d.z);
                    play.hung.show(stage, d, camera.x, camera.y, camera.z, !third, open);
                }
                case GRAPNEL -> {
                    float open = open(d.x, d.y, d.z);
                    double[] c = Grapnels.claws(d);
                    if (!play.arts.grapnels.settles(d)) {
                        play.hung.show(stage, d, camera.x, camera.y, camera.z, !third, open);
                    }
                    if (away < SEEN) {
                        com.example.abyss.art.Grapnel.iron(stage, (float) (c[0] - camera.x), y + 0.09f, (float) (c[2] - camera.z), d.yaw, 0.3f, open);
                    }
                }
                case PEG -> {
                    if (away < SEEN) {
                        // Its point in, the ring out.
                        one[0].stand(x, y, z, d.yaw, Puppet.UNIT);
                        if (d.extent == 0) {
                            one[0].pitch((float) Math.PI / 2);
                        } else if (d.extent < 0) {
                            one[0].pitch((float) Math.PI);
                        }
                        one[0].move(0, 1.2f, 0);
                        stage.add(t.figure(), t.figure().colours(), lod(away), one, open(d.x, d.y + 0.3, d.z), x, y, z, 0.5f);
                    }
                }
                case UPWARD_BUCKET -> {
                    Water.bucket(stage, x, y, z, d.yaw, lod(away), open(d.x, d.y + 0.3, d.z));
                    Water.column(stage, x, (float) (d.extent - camera.y), y + (float) com.example.abyss.art.Jet.OPENS, z, time, 1);
                }
                case NAIL -> {
                    if (away < SEEN) {
                        // Its head out, its point in.
                        one[0].stand(x, y, z, d.yaw, Puppet.UNIT * 1.6f).pitch((float) Math.PI / 2);
                        stage.add(t.figure(), t.figure().colours(), lod(away), one, 1, x, y, z, 1);
                        marks.show(stage, Kind.NAIL, true, time, 77, t.figure(), one[0], UPWARD, null, 1, 1);
                    }
                }
                case BLOOD_RELIC -> {
                    if (away < SEEN) {
                        var f = Relic.small((int) (play.rooted(d) * Relic.STEPS));
                        one[0].stand(x, y, z, d.yaw, Puppet.UNIT);
                        stage.add(f, f.colours(), lod(away), one, open(d.x, d.y + 0.3, d.z), x, y + 0.3f, z, 0.9f);
                    }
                }
                default -> {
                    if (away < SEEN) {
                        t.lie(one[0], x, y, z, d.yaw, 1);
                        stage.add(t.figure(), t.figure().colours(), lod(away), one, open(d.x, d.y, d.z), x, y + t.reach(), z, t.reach() * 1.8f);
                    }
                }
            }
        }
    }

    /** What hangs or stands in a base and isn't made of the world's cubes. */
    private void fittings(Stage stage, Vector3 camera, double time) {
        for (Work w : play.works.all()) {
            float x = (float) (w.ax - camera.x);
            float y = (float) (w.ay - camera.y);
            float z = (float) (w.az - camera.z);
            switch (w.sort) {
                case LAMP -> Fittings.lamp(stage, w.colour, Furnish.RGB[w.colour], x, y, z, w.yaw, open(w.ax, w.ay, w.az));
                case BANNER -> Fittings.banner(stage, w.colour, Furnish.RGB[w.colour], x, y, z, w.yaw, time + w.id(), open(w.ax, w.ay - 1, w.az));
                case SHELF -> {
                    if (w.shown != null) {
                        lying(stage, w.shown, x, y + 0.01f, z, w.yaw, time, w.id() * 131, w.ax, w.ay, w.az);
                    }
                }
                case LIFT -> {
                    double[] at = Furnish.stands(w);
                    double[] crank = Furnish.crank(w);
                    Water.rope(stage, x, y, (float) (at[1] - camera.y), z, open(w.ax, at[1] + 1, w.az));
                    Fittings.crank(stage, (float) (crank[0] - camera.x), (float) (crank[1] - camera.y), (float) (crank[2] - camera.z), w.height() * 0.8f, open(crank[0], crank[1], crank[2]));
                }
                default -> {
                }
            }
        }
    }

    /** A body where it fell, on its back; it falls over while one looks, if that has only just happened. */
    private void fallen(Stage stage, Remains r, float x, float y, float z) {
        float away = (float) Math.sqrt(x * x + y * y + z * z);
        if (away > SEEN) {
            return;
        }
        Puppet p = dressed(r);
        float t = (float) Math.clamp(r.seen / 0.75, 0, 1);
        lying.yaw = r.yaw;
        lying.fallen = r.splat() ? 1 : t * t * (3 - 2 * t);
        lying.splat = r.splat() ? r.seen : -1;
        p.show(stage, lying, r.hand, r.hooks, x, y, z, open(r.x, r.y, r.z));
        if (t >= 1 && p.made()) {
            shroud(stage, Shrouds.of(r), x, y, z);
        }
    }

    /** What has grown over somebody. */
    private void shroud(Stage stage, Shrouds.Lies l, float x, float y, float z) {
        com.example.abyss.art.Shroud.show(stage, play.shrouds.cover(l), play.shrouds.grown(l), x, y, z, (float) l.yaw(), lod((float) Math.sqrt(x * x + y * y + z * z)), open(l.x(), l.y() + 0.5, l.z()));
    }

    private Puppet dressed(Remains r) {
        Puppet p = left.computeIfAbsent(r, k -> new Puppet());
        p.wear(Outfit.player(r.grown, Math.clamp(r.bag.full(), 0.15f, 1), r.clothed(Kind.Part.HEAD), r.clothed(Kind.Part.BODY)));
        return p;
    }

    private float open(double x, double y, double z) {
        return Life.open(play.world, x, y, z);
    }

    static int lod(float away) {
        return Stage.lod(away);
    }

    /** What flew there and sticks in something. */
    private void stuck(Stage stage, Loose l, float x, float y, float z) {
        float d2 = x * x + y * y + z * z;
        Things.Thing t = Things.of(l.item);
        if (d2 > SEEN * SEEN || d2 > t.reach() * DOT * t.reach() * DOT) {
            return;
        }
        com.example.abyss.life.Shots.lie(one[0], t, x, y, z, l.yaw, l.pitch, t.y1() - t.y0() < 0.1 || com.example.abyss.life.Weapon.of(l.item.kind()).flies == com.example.abyss.life.Weapon.Flies.STRAIGHT);
        stage.add(t.figure(), t.figure().colours(), lod((float) Math.sqrt(d2)), one, open(l.x, l.y, l.z), x, y, z, t.reach() * 2 + 0.1f);
    }

    private static final Item[] PLAIN = new Item[Kind.values().length];

    /** One of a kind, as anybody would find it. */
    private static Item plain(Kind k) {
        return PLAIN[k.ordinal()] == null ? PLAIN[k.ordinal()] = new Item(k) : PLAIN[k.ordinal()];
    }

    private void lying(Stage stage, Item i, float x, float y, float z, float yaw, double time, int salt, double wx, double wy, double wz) {
        float d2 = x * x + y * y + z * z;
        if (d2 > SEEN * SEEN) {
            return;
        }
        float away = (float) Math.sqrt(d2);
        Kind k = i.kind();
        Things.Thing t = Things.of(i);
        float light = away < MARKED ? open(wx, wy, wz) : 1;
        t.lie(one[0], x, y, z, yaw, 1);
        if (away < t.reach() * DOT) {
            stage.add(t.figure(), t.figure().colours(), lod(away), one, light, x, y, z, t.reach() * 2 + 0.1f);
            Flames.of(stage, k, one[0], t, salt);
            com.example.abyss.life.RelicsHeld.lies(stage, i, one[0], light, salt);
        }
        if (away < MARKED) {
            marks.show(stage, k, play.own.knows(k), time, salt, t.figure(), one[0], UPWARD, null, light, 1);
        }
    }

    // ------------------------------------------------------------------ the player

    private void dress() {
        Map<Kind, Float> grown = new EnumMap<>(Kind.class);
        for (Kind k : play.own.worn()) {
            grown.put(k, play.own.growth(k, play.air.age()));
        }
        puppet.wear(looks(grown).hurt(play.own.injuries, false));
        if (play.own.injuries.any()) {
            felt.wear(looks(grown).hurt(play.own.injuries, true)); // made at once, not only when they look
        }
    }

    private Outfit looks(Map<Kind, Float> grown) {
        return Outfit.player(grown, play.own.bagless() ? -1 : Math.clamp(play.own.bag.full(), 0.15f, 1), play.own.clothed(Kind.Part.HEAD), play.own.clothed(Kind.Part.BODY));
    }

    /** Them as they are to be seen now: with their injuries, while they go through their own bag. */
    private Puppet seen() {
        return play.spread != null && play.spread.of == Spread.Of.OWN && play.own.injuries.any() ? felt : puppet;
    }

    /** The same for a film, before every picture of it: it goes faster or slower than the clock. */
    public void dressed() {
        dress();
        puppet.now();
    }

    /** Makes sure the player looks as they should at once: for pictures. */
    public void settle() {
        for (int i = 0; i < 2; i++) {
            dress();
            puppet.now();
            felt.now();
        }
        play.fallen.forEach(f -> dressed(f).now());
        wakes.on(play, 99);
        wakes.on(play, 99);
    }

    /** At once as far up before the eyes as it goes, or down. */
    public void close(boolean up) {
        close = up ? 1 : 0;
    }

    private float blow() {
        if (play.swung >= play.swing) {
            return -1;
        }
        // Thrown back, it goes up again the way it came, and only then home.
        return play.bounced < 0 ? play.swung / play.swing : 0.42f * (1 - (play.swung - play.bounced) / (play.swing - play.bounced));
    }

    private void outside(Stage stage, float x, float y, float z, double[] from, float alpha, float dt) {
        Player p = play.player;
        float facing = p.facing(alpha);
        stance.yaw = (float) Math.toRadians(facing);
        // The head follows the look as far as it turns, and lets go of what is behind them.
        float off = p.yaw - facing;
        off -= 360 * Math.round(off / 360);
        float follows = Math.clamp((HEAD_LETS_GO - Math.abs(off)) / (HEAD_LETS_GO - HEAD_TURNS), 0f, 1f);
        stance.head = (float) Math.toRadians(-Math.clamp(off, -HEAD_TURNS, HEAD_TURNS)) * follows;
        stance.nod = (float) Math.toRadians(-p.pitch) * 0.55f * follows;
        stance.t = (float) seconds;
        // The two count a stride alike: left foot forward at a quarter turn.
        stance.step = p.stridePhase(alpha);
        stance.pace = Math.min(1.25f, p.strideAmount(alpha) * 0.75f);
        stance.cycle = p.strideLength(alpha);
        stance.vx = p.wentX;
        stance.vy = p.vy - p.groundVy();
        stance.vz = p.wentZ;
        stance.y = (float) p.lerpY(alpha);
        stance.depth = (float) (p.submerged * Player.HEIGHT);
        stance.sinks = p.gifts.sinks > 0;
        stance.dt = dt;
        stance.climbs(p, p.lerpX(alpha), p.lerpY(alpha), p.lerpZ(alpha));
        stance.blow = blow();
        stance.swing = play.blade.swing();
        stance.alpha = alpha;
        stance.goesFor(from[0], from[1], from[2]);
        if (play.arts.brace.speaks()) {
            stance.yaw = play.arts.brace.yaw; // it isn't to be turned any more
        }
        stance.draws = play.aiming.draw();
        stance.leftly = play.leftly();
        stance.flesh = puppet.maim(play.own.injuries);
        stance.brace = play.arts.brace;
        stance.coils = play.arts.coils;
        stance.effort = play.arts.effort;
        stance.aims = (float) Math.toRadians(play.aiming.draw() >= 0 || play.arts.brace.how > 0 || !play.blade.swing().on() ? p.pitch : play.blade.pitch());
        stance.chest = Math.min(1, play.putting * 1.6f);
        stance.close = close;
        stance.uses = play.arts.ring() != null || play.grown.ring() != null || play.own.hand != null && play.own.hand.marks() == 1 && play.own.hand.kind() == Kind.THICK_AIR
                || play.arts.grapnels.out() || play.arts.grapnels.twirls();
        stance.leaps = p.leapt();
        stance.way = switch (p.gifts.way) {
            case CLIMB -> Stance.Way.CLIMB;
            case OVER -> Stance.Way.OVER;
            case CLING -> p.gifts.wallX == 0 && p.gifts.wallZ == 0 ? Stance.Way.HANG : Stance.Way.CLING;
            case GLIDE -> Stance.Way.GLIDE;
            case HANG, HELD, SWING -> Stance.Way.HANG;
            case FLOAT -> p.gifts.umbrella ? Stance.Way.AIR : Stance.Way.FLY;
            case STREAM -> Stance.Way.FLY;
            case FOOT -> p.flying || p.noclip ? p.onGround && Math.hypot(p.wentX, p.wentZ) < 6 ? Stance.Way.FOOT : Stance.Way.FLY
                    : p.gifts.sinks > 0 && p.submerged > 0.45f && p.onGround ? Stance.Way.FOOT : p.submerged > 0.45f || p.submerged > 0.01f && !p.onGround && Math.abs(p.vy) < 1.5f ? Stance.Way.SWIM : p.onGround ? Stance.Way.FOOT : Stance.Way.AIR;
        };
        stance.nose = p.nose();
        stance.crash = play.body.crash;
        stance.low = p.low(alpha);
        stance.rolled = p.rolled(alpha);
        stance.stumbles = p.stumbling();
        if (p.rolling()) {
            stance.way = Stance.Way.ROLL;
        }
        Injuries hurt = play.own.injuries;
        stance.limpLeft = 0.5f * hurt.of(Injuries.Part.LEFT_LEG).ordinal();
        stance.limpRight = 0.5f * hurt.of(Injuries.Part.RIGHT_LEG).ordinal();
        stance.leftHeld = hurt.of(Injuries.Part.LEFT_ARM) == Injuries.State.BROKEN;
        stance.rightHeld = hurt.of(Injuries.Part.RIGHT_ARM) == Injuries.State.BROKEN && (play.leftly() || play.own.hand == null && stance.blow < 0);
        stance.shiver = play.body.chill.shakes();
        stance.wound = play.prey == null ? 0 : play.prey.swathed();
        stance.twists = play.twists();
        stance.laid = play.laid();
        if (stance.laid > 0) {
            // They lie the way they went over, whichever way they look.
            float lies = (float) play.prey.along();
            float by = lies - stance.yaw;
            by -= 6.2832f * Math.round(by / 6.2832f);
            float k = Math.min(1, stance.laid * 3);
            stance.yaw += by * k;
            stance.head = Math.clamp(stance.head - by * k, -1, 1) * 0.6f;
            stance.nod *= 1 - 0.5f * k;
            stance.pace = 0;
            stance.vx = stance.vy = stance.vz = 0;
            stance.way = Stance.Way.FOOT;
            stance.slung = play.prey.slung();
        }
        stance.tends = play.mender.there();
        stance.tended = play.mender.at();
        stance.bent = 0.5f * hurt.of(Injuries.Part.BODY).ordinal();
        stance.fallen = play.sleep.lies();
        stance.seat = play.opening.seat();
        play.drop.hands(stance);
        play.grown.shows(stance, (float) seconds, alpha);
        stance.hauls = play.grown.hauls(eyeX + x, eyeY + y, eyeZ + z);
        float made = play.body.made();
        if (made < 1) {
            stage.made(made);
            stance.way = Stance.Way.FOOT;
        }
        if (play.reads()) {
            stance.close = 1;
        }
        stance.ties = play.arts.around.tied.on();
        com.example.abyss.life.Puppet.LEFT[3] = 0;
        com.example.abyss.life.Jaws.shown = play.arts.jaws();
        seen().show(stage, stance, play.reading.open ? READ : play.aiming.stone() ? com.example.abyss.life.Things.PEBBLE : play.arts.seen(), play.own.hooks, x, y, z, open);
        stage.fade(0);
        if (!play.reading.open) {
            tip();
        }
        play.grown.wrist(eyeX, eyeY, eyeZ, com.example.abyss.life.Puppet.LEFT);
    }

    private float hangs;
    private float whirls;

    private void inside(Stage stage, float alpha, Vector3 eye) {
        Player p = play.player;
        if (book.out() || worldBook.out()) {
            return; // both are at the book
        }
        puppet.maim(play.own.injuries);
        puppet.ties = play.arts.around.tied.on();
        puppet.draws(play.aiming.draw());
        puppet.brace = play.arts.brace;
        puppet.coils = play.arts.coils;
        puppet.effort = play.arts.effort;
        puppet.swings(play.blade.swing(), alpha, (float) Math.toRadians(play.blade.yaw()), (float) Math.toRadians(play.blade.pitch()));
        Injuries.Part at = play.mender.at();
        if (at != null && blow() < 0) {
            mend.path = puppet.tends(stage, at, play.own.injuries.of(Injuries.Part.RIGHT_ARM) == Injuries.State.BROKEN, (float) Math.toRadians(p.yaw), (float) Math.toRadians(p.pitch),
                    play.mender.there(), (float) seconds, open);
            return;
        }
        puppet.hauls(play.grown.hauls(eyeX, eyeY - Player.HEIGHT * 0.7, eyeZ));
        puppet.climbs(p, p.lerpX(alpha), p.lerpY(alpha), p.lerpZ(alpha), (float) p.eyes(alpha), p.gifts.rope[7] == Hung.HELD ? (float) Hung.HELD_EYES : (float) p.gifts.rope[7], (float) Math.toRadians(p.yaw), moved);
        hangs = Math.clamp(hangs + (p.gifts.way == com.example.abyss.entity.Gifts.Way.HELD ? moved / 0.12f : -moved / 0.25f), 0, 1);
        puppet.hangs = hangs * hangs * (3 - 2 * hangs);
        whirls = Math.clamp(whirls + (play.blade.swing().whirling() ? moved / 0.2f : -moved / 0.12f), 0, 1);
        puppet.whirls = whirls * whirls * (3 - 2 * whirls);
        com.example.abyss.life.Jaws.shown = play.arts.jaws();
        puppet.arms(stage, play.aiming.stone() ? com.example.abyss.life.Things.PEBBLE : play.arts.seen(), (float) Math.toRadians(p.yaw), (float) Math.toRadians(p.pitch), p.bobSide(alpha) * 0.5f, -p.bobUp(alpha) * 0.4f,
                blow(), Math.min(1, play.putting * 1.6f), close, (float) seconds * 0.7f, play.aiming.draw() >= 0 ? play.aiming.shakes() : play.body.chill.shakes(), (float) seconds, open);
        tip();
        play.grown.wrist(eyeX, eyeY, eyeZ, com.example.abyss.life.Puppet.LEFT);
        if (close < 0.5f) {
            puppet.grown(stage, (float) Math.toRadians(p.yaw), (float) Math.toRadians(p.pitch), play.grown.doing((float) seconds, (float) Math.toRadians(p.yaw), (float) Math.toRadians(p.pitch), alpha), open);
        }
    }

    /** Tells where the hand is that holds something, for what flies out of it or hangs from it. */
    private void tip() {
        if (play.arts.seen() != null) {
            float[] t = com.example.abyss.life.Puppet.TIP;
            play.arts.held(eyeX + t[0], eyeY + t[1], eyeZ + t[2]);
        }
    }

    /** Where the camera is, for this frame. */
    private double eyeX;
    private double eyeY;
    private double eyeZ;

    /** A drift of pale cubes all round somebody. */
    private void mist(Stage stage, float x, float y, float z, double time) {
        for (int i = 0; i < 5; i++) {
            float a = i * 1.257f + (float) time * 0.12f;
            marks.cloud(stage, time + i * 0.6, 400 + i, x + 0.9f * (float) Math.cos(a), y + 0.2f, z + 0.9f * (float) Math.sin(a), 1.9f, open);
        }
        marks.cloud(stage, time, 410, x, y + 0.3f, z, 1.8f, open);
    }

    // ------------------------------------------------------------------ what is laid out

    private void spread(Stage stage, Camera camera, double time, boolean third, float dt, float y, float x, float z) {
        Spread s = play.spread;
        if (s == null) {
            hang.down();
            out = 0;
            trail.setZero();
            return;
        }
        // It hangs round the middle of them, a little behind when they move, and never quite still. In a picture it is all the way out at once.
        out = dt == 0 ? 1 : Math.min(1, out + dt * 7);
        Player p = play.player;
        at.set(p.vx, p.vy, p.vz).scl(-TRAILS).limit(TRAILS_MOST);
        trail.lerp(at, Math.min(1, dt * 7));
        if (third) {
            at.set(x, y, z);
        } else {
            at.set(camera.direction).scl(BEFORE);
        }
        at.add(trail);
        at.y += 0.02f * (float) Math.sin(seconds * 1.6);
        float come = 0.4f + 0.6f * out * (2 - out);
        double[] bounds = s.bounds();
        hang.place(camera, at, bounds, likes(Level.SIZE), come);
        hang.keep(camera, bounds, come); // they may stand low on the screen, or under it, or look far down
        if (!third) {
            hang.bodyU = hang.bodyV = 0; // they are shown on it, and go with it
        }
        s.bodyU = hang.bodyU;
        s.bodyV = hang.bodyV;
        stage.light(READABLE);
        laid(stage, s, time, third);
        stage.light(0);
    }

    public void dispose() {
        wakes.dispose();
        book.dispose();
        worldBook.dispose();
        hall.dispose();
        names.dispose();
        lettering.dispose();
    }

    private float likes(Level l) {
        return play.worldBook.settings == null ? l.usual : play.worldBook.settings.get(l);
    }

    /** What is written on the screen is written with these. */
    public BitmapFont letters(int width, int height) {
        return lettering.at(Lettering.pixels(Lettering.UI * likes(Level.SIZE), width, height));
    }

    /** How much further apart that stands than letters of 15 pixels would. */
    public float times(int width, int height) {
        return Math.max(0.75f, Lettering.pixels(Lettering.UI * likes(Level.SIZE), width, height) / LAID);
    }

    private BitmapFont spoken(int width, int height) {
        return lettering.at(Lettering.pixels(Lettering.TALK * likes(Level.TALK), width, height));
    }

    /** Before anything is written in a frame. */
    public void tidy() {
        lettering.tidy();
    }

    /** All paper that is to be read: the notices in the delvers' house, and the knowledge book for as long as it is out. */
    public Sheets pages() {
        return book.pages;
    }

    /** Where something in the open book is on the screen, as {@link #reads} counts it: for films. */
    public double[] inBook(String what, String key, int nr) {
        return book.at(what, key, nr);
    }

    /** The mouse on it, in pixels from the upper left. */
    public void reads(double x, double y, boolean pressed, boolean held) {
        book.mouse(x, y, pressed, held);
    }

    /** Puts the pointer where the mouse is on what is open: so many half heights of the screen to the right of its middle, and down from it. */
    public void point(double x, double y) {
        if (hang.hangs()) {
            double[] to = hang.point(x, y);
            play.point(to[0], to[1]);
        }
    }

    private void laid(Stage stage, Spread s, double time, boolean third) {
        Object on = play.aim == null ? null : play.aim.of() instanceof Spread.Cell c ? c.under() : play.aim.of();
        for (Spread.Slot slot : s.slots) {
            slot(stage, slot, on == slot, time);
        }
        Item held = play.own.lifted;
        if (held != null) {
            // It goes with the pointer, over everything else.
            stack(stage, held, (float) s.u, (float) s.v, 1.6f, held.kind().wide, held.kind().high, play.turned, 0.22f, time);
        }
        if (s.of == Spread.Of.OWN && !third) {
            // They themselves, small: from outside they are seen as it is.
            Vector3 feet = hang.on(point, Play.SHOWN[0], Play.SHOWN[1]);
            float x = feet.x;
            float y = feet.y;
            float z = feet.z;
            Stance still = new Stance();
            still.yaw = (float) (Math.atan2(hang.level[0], -hang.level[2]) + 0.75 * Math.sin(seconds * 0.6));
            still.t = (float) seconds;
            int from = stage.jointCount();
            seen().show(stage, still, play.own.hand, play.own.hooks, x, y, z, 1);
            stage.shrink(from, x, y, z, (float) (Play.SHOWN[2] * hang.cell / 1.86), hang.level, hang.up);
        }
    }

    /** One of the things where it lies: it rocks when the pointer is on it. */
    private void slot(Stage stage, Spread.Slot slot, boolean on, double time) {
        Kind k = slot.item().kind();
        float lean = on ? 0.55f * (float) Math.sin(seconds * 3) : 0.22f;
        boolean turned = slot.place() != null && slot.place().turned();
        // As big as it is in the bag, or as goes into its place.
        double wide = turned ? k.high : k.wide;
        double high = turned ? k.wide : k.high;
        float fit = (float) Math.min(1, Math.min(slot.wide() / wide, (slot.high() - (slot.price() >= 0 ? 0.5 : 0)) / high));
        stack(stage, slot.item(), (float) (slot.u() + slot.wide() / 2), (float) (slot.v() + slot.high() / 2 - (slot.price() >= 0 ? 0.25 : 0)), on ? 0.9f : 0.4f, k.wide * fit, k.high * fit, turned, lean, time);
    }

    /** Something round a point, up to four of it a little apart if it is a stack. {@code wide} and {@code high} are in slots, before it is turned. */
    private void stack(Stage stage, Item i, float u, float v, float out, float wide, float high, boolean turned, float lean, double time) {
        int shown = i.many() && !i.kind().heaps() ? Math.min(4, i.count()) : 1;
        float less = shown > 1 ? 0.72f : 1;
        for (int nr = 0; nr < shown; nr++) {
            float du = shown == 1 ? 0 : ((nr & 1) - 0.5f) * 0.3f * (turned ? high : wide);
            float dv = shown == 1 ? 0 : ((nr >> 1) - (shown > 2 ? 0.5f : 0)) * 0.3f * (turned ? wide : high);
            in(stage, i.kind(), u + du, v + dv, out, wide * less, high * less, turned, lean, time);
        }
    }

    /** Shows something in the slots round a point, so many slots out from it towards the eyes, where it looks to be over that very point. */
    private void in(Stage stage, Kind k, float u, float v, float out, float wide, float high, boolean turned, float lean, double time) {
        Vector3 p = hang.on(point, u, v);
        float closer = hang.nearer(p, u, out);
        float[] up = hang.up;
        float x = p.x * closer;
        float y = p.y * closer;
        float z = p.z * closer;
        float side = hang.cell * closer;
        Things.Thing t = Things.of(k);
        t.slot(one[0], x, y, z, hang.right(u), up, wide * side, high * side, 15 * side, 0.75f * side, turned, lean);
        stage.add(t.figure(), t.figure().colours(), 0, one, 1, x, y, z, 0.8f);
        float[] r = hang.right(u);
        float[] seen = {r[1] * up[2] - r[2] * up[1], r[2] * up[0] - r[0] * up[2], r[0] * up[1] - r[1] * up[0]};
        marks.show(stage, k, play.own.knows(k), time, k.ordinal() * 7, t.figure(), one[0], up, seen, 1, 0.4f * side / 0.13f);
    }

    /** Whether anything is open, with slots to draw. */
    public boolean plates() {
        return play.spread != null && hang.hangs();
    }

    /** The slots behind what lies in them: drawn after the scene, of which what lies in them is part and hides them. */
    public void plates(ShapeRenderer shapes) {
        for (int side = 0; side < 2; side++) {
            hang.onto(plane, side);
            shapes.setTransformMatrix(plane);
            wing(shapes, play.spread, side);
        }
        shapes.setTransformMatrix(plane.idt());
    }

    /** One side of it: all that is left of them, or right. */
    private void wing(ShapeRenderer shapes, Spread s, int side) {
        Aim a = play.aim;
        Object on = a == null ? null : a.of();
        shapes.begin(ShapeRenderer.ShapeType.Filled);
        for (Spread.Panel p : s.panels) {
            if (p.u() < 0 != (side == 0)) {
                continue;
            }
            float u = (float) p.u();
            float v = (float) p.v();
            shapes.setColor(0.05f, 0.05f, 0.07f, 0.74f);
            shapes.rect(u - 0.12f, v - 0.12f, p.bag().wide + 0.24f, p.bag().high + 0.24f);
            if (p.rows() > p.bag().high) {
                shapes.setColor(0.2f, 0.06f, 0.05f, 0.74f); // no room for these: they can only come out
                shapes.rect(u - 0.12f, v + p.bag().high + 0.12f, p.bag().wide + 0.24f, p.rows() - p.bag().high);
            }
            for (Spread.Slot i : s.slots) {
                if (i.panel() == p) {
                    fill(shapes, i.item(), on == i);
                    shapes.rect(u + i.place().x() + 0.05f, v + i.place().y() + 0.05f, i.place().wide() - 0.1f, i.place().high() - 0.1f);
                }
            }
        }
        for (Spread.Spot p : s.spots) {
            if (p.u() < 0 != (side == 0)) {
                continue;
            }
            if (p.what() == Spread.Beside.PART) {
                continue; // it is on them themselves
            }
            shapes.setColor(0.05f, 0.05f, 0.07f, 0.74f);
            shapes.rect((float) p.u(), (float) p.v(), (float) p.wide(), (float) p.high());
            for (Spread.Slot i : s.slots) {
                if (i.spot() == p) {
                    fill(shapes, i.item(), on == i);
                    shapes.rect((float) p.u() + 0.05f, (float) p.v() + 0.05f, (float) p.wide() - 0.1f, (float) p.high() - 0.1f);
                }
            }
        }
        for (Spread.Slot i : s.slots) {
            if (i.price() >= 0 && side == 1) { // for sale, or to be sold
                shapes.setColor(0.05f, 0.05f, 0.07f, 0.74f);
                shapes.rect((float) i.u(), (float) i.v(), (float) i.wide(), (float) i.high());
                fill(shapes, i.item(), on == i);
                shapes.rect((float) i.u() + 0.05f, (float) i.v() + 0.05f, (float) i.wide() - 0.1f, (float) i.high() - 0.1f);
            }
        }
        if (on instanceof Spread.Cell x && play.own.lifted != null && x.panel().u() < 0 == (side == 0)) {
            Kind k = play.own.lifted.kind();
            if (x.fits()) {
                shapes.setColor(0.45f, 0.85f, 0.45f, 0.4f);
            } else {
                shapes.setColor(0.9f, 0.3f, 0.22f, 0.4f);
            }
            shapes.rect((float) x.panel().u() + x.x(), (float) x.panel().v() + x.y(), x.turned() ? k.high : k.wide, x.turned() ? k.wide : k.high);
        }
        shapes.end();
        shapes.begin(ShapeRenderer.ShapeType.Line);
        for (Spread.Panel p : s.panels) {
            if (p.u() < 0 != (side == 0)) {
                continue;
            }
            float u = (float) p.u();
            float v = (float) p.v();
            int wide = p.bag().wide;
            int high = p.bag().high;
            shapes.setColor(1, 1, 1, 0.1f);
            for (int k = 1; k < wide; k++) {
                shapes.line(u + k, v, u + k, v + high);
            }
            for (int k = 1; k < high; k++) {
                shapes.line(u, v + k, u + wide, v + k);
            }
            shapes.setColor(1, 1, 1, 0.45f);
            shapes.rect(u, v, wide, high);
            for (Spread.Slot i : s.slots) {
                if (i.panel() == p) {
                    shapes.setColor(1, 0.95f, 0.8f, 0.4f);
                    shapes.rect(u + i.place().x(), v + i.place().y(), i.place().wide(), i.place().high());
                }
            }
        }
        for (Spread.Spot p : s.spots) {
            if (s.u(p) < 0 != (side == 0)) {
                continue;
            }
            if (p.what() == Spread.Beside.PART && on != p) {
                continue;
            }
            shapes.setColor(1, 1, 1, on == p || on instanceof Spread.Slot i && i.spot() == p ? 0.9f : 0.4f);
            shapes.rect((float) s.u(p), (float) s.v(p), (float) p.wide(), (float) p.high());
        }
        shapes.end();
    }

    private static void fill(ShapeRenderer shapes, Item i, boolean on) {
        float a = on ? 0.55f : 0.26f;
        if (i.stolen()) {
            shapes.setColor(0.62f, 0.3f, 0.24f, a);
        } else {
            shapes.setColor(0.6f, 0.55f, 0.45f, a);
        }
    }

    /** What the grids and the places beside them are, how many are in a stack, and what things cost. */
    public void labels(SpriteBatch batch, int width, int height) {
        Spread s = play.spread;
        if (s == null || !hang.hangs()) {
            return;
        }
        BitmapFont font = lettering.at(Math.min(Lettering.pixels(Lettering.UI * likes(Level.SIZE), width, height), (s.of == Spread.Of.SHOP ? SOLD : LABEL) * hang.pixels(height)));
        // Whose it all is, over the first of it.
        double top = s.slots.stream().mapToDouble(Spread.Slot::v).min().orElse(0);
        if (s.of == Spread.Of.SHOP) {
            label(batch, font, width, height, s.title, Spread.BESIDE + Spread.ROWS_ACROSS / 2, top - 0.7, 1);
            if (s.slots.isEmpty()) {
                label(batch, font, width, height, "Nothing.", Spread.BESIDE + Spread.ROWS_ACROSS / 2, 0.5, 0.85f);
            }
        } else if (!s.title.isEmpty()) {
            Spread.Panel p = s.panels.getFirst();
            label(batch, font, width, height, s.title, p.u() + p.bag().wide / 2.0, p.v() - 1.3, 1);
        }
        for (Spread.Panel p : s.panels) {
            label(batch, font, width, height, p.title(), p.u() + p.bag().wide / 2.0, p.v() - 0.6, 0.85f);
        }
        for (Spread.Spot p : s.spots) {
            String what = switch (p.what()) {
                case HEAD -> Kind.Part.HEAD.label;
                case BODY -> Kind.Part.BODY.label;
                case HOOK -> p.nr() > 0 ? "" : p.own() ? "On hooks" : "On their hooks";
                case PURSE -> "";
                case HANDS -> p.own() ? "In your hands" : "In their hands";
                case SPARE -> p.nr() > 0 ? "" : "In the spare hands";
                case LITTLE -> "It holds";
                case PART -> "";
            };
            label(batch, font, width, height, what, p.u() + (p.what() == Spread.Beside.HOOK || p.what() == Spread.Beside.SPARE ? 1.3 : p.wide() / 2), p.v() - 0.45, 0.7f);
            if (p.what() == Spread.Beside.PURSE) {
                label(batch, font, width, height, Item.coins(play.own.bag.coins()).name(true), p.u() + p.wide() + 1.6, p.v() + p.high() / 2, 0.85f);
            }
        }
        if (s.of == Spread.Of.OWN) {
            // What is wrong with them, over their head, the worst first.
            double v = -6.6;
            for (Injuries.State state : new Injuries.State[]{Injuries.State.HURT, Injuries.State.BROKEN, Injuries.State.GONE}) {
                for (Injuries.Part p : Injuries.Part.values()) {
                    if (play.own.injuries.of(p) == state) {
                        boolean broken = state != Injuries.State.HURT;
                        label(batch, font, width, height, p.label + (state == Injuries.State.GONE ? play.own.injuries.bound(p) ? ": gone, bandaged" : ": gone" : broken ? ": broken" : play.own.injuries.bound(p) ? ": bound up" : ": hurt") + (play.own.injuries.thread(p) > 0 ? ", mending" : ""), 0, v, broken ? 1 : 0.75f);
                        v -= 0.62;
                    }
                }
            }
            if (play.body.resting() && play.own.injuries.any()) {
                label(batch, font, width, height, "You are resting", 0, v - 0.2, 0.6f);
            }
        }
        for (Spread.Slot i : s.slots) {
            if (i.item().many() && (i.spot() == null || i.spot().what() != Spread.Beside.PURSE)) {
                label(batch, font, width, height, Integer.toString(i.item().count()), i.u() + i.wide() - 0.25, i.v() + i.high() - (i.price() >= 0 ? 0.75 : 0.25), 1);
            }
            if (i.price() >= 0) {
                boolean sells = ((Shop) s.whose).selling;
                label(batch, font, width, height, i.price() == 0 ? sells ? "-" : "free" : Integer.toString(i.price()), i.u() + i.wide() / 2, i.v() + i.high() - 0.3, sells && i.price() == 0 ? 0.4f : 0.9f);
            }
        }
        Item held = play.own.lifted;
        if (held != null && held.many()) {
            label(batch, font, width, height, Integer.toString(held.count()), s.u + (play.turned ? held.kind().high : held.kind().wide) / 2.0, s.v + (play.turned ? held.kind().wide : held.kind().high) / 2.0, 1);
        }
        font.setColor(1, 1, 1, 1);
    }

    private void label(SpriteBatch batch, BitmapFont font, int width, int height, String what, double u, double v, float shown) {
        layout.setText(font, what);
        font.setColor(1, 1, 1, shown);
        hang.screen(point, u, v, width, height);
        font.draw(batch, what, point.x - layout.width / 2, point.y + layout.height / 2);
    }

    /** What the pointer is on, in a box beside it: over everything else. */
    public void tip(ShapeRenderer shapes, SpriteBatch batch, int width, int height) {
        Spread s = play.spread;
        Aim a = play.aim;
        if (s == null || !hang.hangs() || a == null || play.own.lifted != null) {
            return;
        }
        String what = a.name();
        if (a.of() instanceof Spread.Slot i) {
            what += (i.price() >= 0 ? price(i, s) : "") + "\n" + about(i.item());
        }
        BitmapFont font = letters(width, height);
        float k = times(width, height);
        layout.setText(font, what, Color.WHITE, TIP * k, Align.left, true);
        hang.screen(point, s.u, s.v, width, height);
        float wide = 0;
        for (GlyphLayout.GlyphRun r : layout.runs) {
            wide = Math.max(wide, r.x + r.width);
        }
        float x = Math.clamp(point.x + 22 * k, 0, Math.max(0, width - wide - 20));
        float y = Math.clamp(point.y - 6, layout.height + 20, height);
        shapes.begin(ShapeRenderer.ShapeType.Filled);
        shapes.setColor(0.04f, 0.04f, 0.06f, 0.92f);
        shapes.rect(x, y - layout.height - 20, wide + 20, layout.height + 20);
        shapes.end();
        batch.begin();
        font.draw(batch, layout, x + 10, y - 10);
        batch.end();
    }

    // ------------------------------------------------------------------ on the screen

    private final Ring ring = new Ring();
    /** Seconds the last frame took, 0 in a picture. */
    private float moved;

    /** Bars and boxes: before the text. */
    public void bars(ShapeRenderer shapes, int width, int height) {
        feels(shapes, width, height);
        float dark = dark();
        if (dark > 0) {
            shapes.setColor(0.02f, 0.01f, 0.02f, dark);
            shapes.rect(0, 0, width, height);
        }
        ring.draw(shapes, width, height, dark < 0.5f ? Ring.of(play) : null, moved);
    }

    /** Heat and want of air close in from the edges, in squares; and a cracked glass is cracked, for whoever looks through it. */
    private void feels(ShapeRenderer shapes, int width, int height) {
        float hot = play.body.heat;
        float dry = play.body.drowning;
        int cell = Math.max(4, height / 90);
        if (hot > 0.03f || dry > 0.03f) {
            boolean heat = hot > dry;
            float how = Math.max(hot, dry);
            float beat = how > 0.6f ? 0.12f * (float) Math.sin(seconds * (heat ? 7 : 4.4)) : 0;
            int cols = width / cell + 1;
            int rows = height / cell + 1;
            float reach = (0.06f + 0.3f * how + beat * how) * rows;
            for (int y = 0; y < rows; y++) {
                for (int x = 0; x < cols; x++) {
                    int edge = Math.min(Math.min(x, cols - 1 - x), Math.min(y, rows - 1 - y));
                    if (edge > reach) {
                        x = Math.max(x, cols - 1 - edge); // on to the other side
                        continue;
                    }
                    float n = Sculpt.hash(x, y, heat ? (int) (seconds * 5) + (x + y & 3) : 1);
                    float in = 1 - edge / reach;
                    float a = in * in * (0.3f + 0.7f * n) * Math.min(0.95f, 0.4f + how * 0.7f);
                    if (heat) {
                        shapes.setColor(0.8f, 0.2f + 0.26f * n, 0.05f, a * 0.85f);
                    } else {
                        shapes.setColor(0.01f, 0.04f, 0.09f + 0.05f * n, a);
                    }
                    shapes.rect(x * cell, y * cell, cell, cell);
                }
            }
        }
        chill.rime(shapes, width, height, cell, (float) seconds);
        int head = play.own.injuries.of(Injuries.Part.HEAD).ordinal();
        if (head > 0 && !third) {
            // Cracks from a corner of the glass, and from another when it is broken.
            crack(shapes, width * 0.93f, height * 0.97f, 3.75f, height, 1);
            crack(shapes, width * 0.93f, height * 0.97f, 4.35f, height * 0.7f, 2);
            crack(shapes, width * 0.93f, height * 0.97f, 3.2f, height * 0.6f, 3);
            if (head > 1) {
                crack(shapes, width * 0.05f, height * 0.12f, 0.6f, height * 1.1f, 4);
                crack(shapes, width * 0.05f, height * 0.12f, 1.2f, height * 0.6f, 5);
                crack(shapes, width * 0.05f, height * 0.12f, 0.1f, height * 0.5f, 6);
            }
        }
    }

    /** A crack in the glass: small squares from a point on, a way in radians, so long; with splinters off it. */
    private static void crack(ShapeRenderer shapes, float x, float y, float way, float length, int salt) {
        float cell = 3;
        float turn = 0;
        for (int i = 0; i * cell < length * 0.55f; i++) {
            if (Sculpt.hash(i, salt, 1) < 0.1f) {
                turn = (Sculpt.hash(i, salt, 2) - 0.5f) * 1.5f;
            }
            x += (float) Math.cos(way + turn) * cell;
            y += (float) Math.sin(way + turn) * cell;
            float a = 0.62f * (1 - i * cell / (length * 0.55f));
            shapes.setColor(0.88f, 0.97f, 1, a);
            shapes.rect(Math.round(x / cell) * cell, Math.round(y / cell) * cell, cell, cell);
            shapes.setColor(0.02f, 0.05f, 0.07f, a * 0.7f);
            shapes.rect(Math.round(x / cell) * cell + cell, Math.round(y / cell) * cell - cell, cell, cell);
        }
    }

    /** Whether they look for a place to wake, over all else; call once a frame. */
    public boolean wakes(float dt) {
        return wakes.on(play, dt);
    }

    public void wakes(SpriteBatch batch, ShapeRenderer shapes, int width, int height) {
        wakes.draw(play, batch, shapes, letters(width, height), times(width, height), width, height, seconds);
    }

    /** The mouse is there, so many pixels from the upper left: on one of the places to wake. Whether it is. */
    public boolean wakes(int x, int y) {
        int nr = wakes.at(play, x, y);
        if (nr >= 0) {
            play.pick(nr);
        }
        return nr >= 0;
    }

    /** What people nearby call out, over their heads. */
    public void voices(SpriteBatch batch, Camera camera, int width, int height) {
        if (play.town == null) {
            return;
        }
        BitmapFont font = spoken(width, height);
        float step = font.getLineHeight() * 1.1f;
        int letters = Math.clamp((int) (width * 0.8f / (font.getCapHeight() * 0.75f)), 12, LINE);
        for (Folk.Said s : play.town.folk.said()) {
            Person p = s.who();
            at.set((float) (p.x() - camera.position.x), (float) (p.y() + 2.15 - camera.position.y), (float) (p.z() - camera.position.z));
            float away = at.len();
            boolean near = away < HEARD;
            if (away > 45 || at.dot(camera.direction) < 0.2f && !near) {
                continue;
            }
            // Whoever is near is heard, wherever one looks: what they say keeps to that side of the picture.
            boolean behind = at.dot(camera.direction) < 0.2f;
            float side = Math.signum(at.x * camera.direction.z * -1 + at.z * camera.direction.x);
            at.prj(camera.viewProjection);
            float x = behind ? side : at.x;
            float y = behind ? -0.3f : at.y;
            List<String> lines = near ? lines(s.what(), letters) : List.of(s.what());
            float wide = 0;
            for (String l : lines) {
                layout.setText(font, l);
                wide = Math.max(wide, layout.width);
            }
            float middle = (x + 1) / 2 * width;
            float top = (y + 1) / 2 * height + font.getCapHeight() + (lines.size() - 1) * step; // the last line is over their head
            if (near) {
                middle = Math.clamp(middle, wide / 2 + 18, Math.max(wide / 2 + 18, width - wide / 2 - 18));
                top = Math.min(Math.max(top, height * 0.2f + (lines.size() - 1) * step), height * 0.92f);
            }
            for (int i = 0; i < lines.size(); i++) {
                font.setColor(1, 0.93f, 0.78f, Math.clamp(1.4f - away / 40, 0.3f, 1));
                if (near) {
                    shaded(batch, font, lines.get(i), Math.round(middle * 2), top - i * step);
                } else {
                    layout.setText(font, lines.get(i));
                    font.draw(batch, lines.get(i), middle - layout.width / 2, top);
                }
            }
        }
        font.setColor(1, 1, 1, 1);
    }

    /** So near somebody is heard whom one doesn't look at, in blocks; and how long a line of what they say is at most, in letters. */
    private static final float HEARD = 9;
    private static final int LINE = 52;

    /** What somebody says in lines of about the same length. */
    private static List<String> lines(String s, int letters) {
        int n = (s.length() + letters - 1) / letters;
        if (n < 2) {
            return List.of(s);
        }
        List<String> out = new ArrayList<>();
        String left = s;
        for (int i = n; i > 1; i--) {
            int at = left.lastIndexOf(' ', left.length() / i + 5);
            if (at <= 0) {
                break;
            }
            out.add(left.substring(0, at));
            left = left.substring(at + 1);
        }
        out.add(left);
        return out;
    }

    /**
     * What is being said, and what one can say to it.
     *
     * @param foot how high up something else is written
     * @return where it begins, from the bottom of the screen
     */
    private float talk(SpriteBatch batch, Town.Talk t, int width, int height, float foot) {
        BitmapFont font = spoken(width, height);
        float step = font.getLineHeight() * 1.15f;
        float wide = width * 0.62f;
        List<String> says = wrapped(font, "\"" + t.says + "\"", wide);
        List<String> choices = new ArrayList<>();
        for (int i = 0; i < t.choices.size(); i++) {
            choices.addAll(wrapped(font, (i + 1) + "  " + t.choices.get(i).label(), wide));
        }
        float top = Math.max(height * 0.4f, foot + (1.5f + says.size() + choices.size()) * step);
        float y = top;
        font.setColor(1, 0.85f, 0.6f, 1);
        shaded(batch, font, t.who.called(), width, y);
        font.setColor(1, 1, 1, 1);
        for (String l : says) {
            shaded(batch, font, l, width, y -= step);
        }
        y -= step * 0.5f;
        font.setColor(1, 1, 1, 0.8f);
        for (String l : choices) {
            shaded(batch, font, l, width, y -= step);
        }
        font.setColor(1, 1, 1, 1);
        return top;
    }

    /** On as many lines as it needs, broken between words. */
    private List<String> wrapped(BitmapFont font, String text, float wide) {
        List<String> out = new ArrayList<>();
        String line = "";
        for (String word : text.split(" ", -1)) {
            String longer = line.isEmpty() ? word : line + " " + word;
            layout.setText(font, longer);
            if (layout.width > wide && !line.isEmpty()) {
                out.add(line);
                line = word;
            } else {
                line = longer;
            }
        }
        out.add(line);
        return out;
    }

    /** With a shadow: what is said is read before whoever says it, and they may be pale. */
    private void shaded(SpriteBatch batch, BitmapFont font, String what, float width, float y) {
        float r = font.getColor().r;
        float g = font.getColor().g;
        float b = font.getColor().b;
        float a = font.getColor().a;
        font.setColor(0, 0, 0, 0.55f);
        float off = Math.max(1.5f, font.getCapHeight() * 0.11f);
        for (int k = 0; k < 4; k++) {
            middle(batch, font, what, width + (k % 2 == 0 ? 2 * off : -2 * off), y + (k < 2 ? off : -off));
        }
        font.setColor(r, g, b, a);
        middle(batch, font, what, width, y);
    }

    public void text(SpriteBatch batch, int width, int height) {
        BitmapFont font = letters(width, height);
        float k = times(width, height);
        float low = 26 * k;
        float step = 22 * k;
        String status = play.town == null ? "" : play.town.status();
        if (!status.isEmpty()) {
            font.setColor(1, 0.55f, 0.4f, 1);
            middle(batch, font, status, width, height - 14 * k);
            font.setColor(1, 1, 1, 1);
        }
        if (play.body.stage == Condition.Stage.DYING && play.body.left != null) {
            middle(batch, font, play.body.left.how, width, height * 0.6f);
        }
        if (play.down() || play.opening.dark() >= 1) {
            return; // they see and do nothing until they wake
        }
        Item hand = play.own.hand;
        Spread s = play.spread;
        Aim a = play.aim;
        if (play.reads()) {
            return; // the book is before all that
        }
        float lift = 0; // the more lines there are at the bottom, the higher goes what is over them
        float said = 0;
        if (s != null) {
            font.setColor(1, 1, 1, 0.85f);
            List<String> lines = lines(font, Keys.current().keys(hint(s)), width - 20);
            lift = step * (lines.size() - 1);
            for (int i = 0; i < lines.size(); i++) {
                middle(batch, font, lines.get(i), width, low + lift - step * i);
            }
            font.setColor(1, 1, 1, 1);
        } else if (play.building.on) {
            building.text(batch, font, k, width, height);
        } else {
            if (!play.opening.seated()) { // whoever sits there has nothing to be told about their hands
                Kind out = hand == null ? play.arts.afield() : null;
                List<String> lines = lines(font, Keys.current().hint(out != null ? com.example.abyss.item.Uses.hint(out, true) + (out == Kind.GIVE_AND_TAKE ? "   G: let the line go" : out == Kind.GRAPNEL ? "   G: let the rope go" : "")
                        : hand == null ? "E take   Alt+wheel or Tab: what you carry   J: book   Q: build   H: blocks" : hint(hand)), width - 20);
                lift = step * (lines.size() - 1);
                middle(batch, font, out != null ? out.label + ", out of your hand" : hand == null ? "Empty hands" : play.title(hand), width, low + step * lines.size());
                font.setColor(1, 1, 1, 0.6f);
                for (int i = 0; i < lines.size(); i++) {
                    middle(batch, font, lines.get(i), width, low + lift - step * i);
                }
                font.setColor(1, 1, 1, 1);
            }
            if (play.town != null && play.town.talk != null) {
                said = talk(batch, play.town.talk, width, height, low + lift + 1.5f * step);
            } else if (a != null && play.opening.fitted()) {
                middle(batch, font, a.name(), width, height / 2f - 24 * k);
                font.setColor(1, 1, 1, 0.85f);
                middle(batch, font, a.does() == null ? "" : Keys.current().name(Keys.Action.TAKE) + ": " + a.does(), width, height / 2f - 44 * k);
                font.setColor(1, 1, 1, 1);
            } else if (close > 0.5f && hand != null) {
                List<String> lines = wrapped(font, about(hand), width * 0.7f);
                for (int i = 0; i < lines.size(); i++) {
                    middle(batch, font, lines.get(i), width, height * 0.27f + step * (lines.size() - 1 - i));
                }
            }
        }
        // Over what somebody is saying to them, if anybody is.
        float from = said > 0 ? said + 26 * k : height * 0.36f;
        float at = from + 26 * k;
        for (String f : play.body.feels()) {
            font.setColor(1, 0.8f, 0.66f, 1);
            middle(batch, font, f, width, at);
            at += step;
        }
        font.setColor(1, 1, 1, 1);
        String note = play.note();
        if (!note.isEmpty()) {
            layout.setText(font, note);
            if (layout.width > width - 40) { // too long for one line
                float wide = Math.min(width - 40, layout.width * 0.6f);
                layout.setText(font, note, font.getColor(), wide, Align.center, true);
                font.draw(batch, layout, (width - wide) / 2, s == null ? from : 48 * k + lift + layout.height);
            } else {
                middle(batch, font, note, width, s == null ? from : 48 * k + lift);
            }
        }
        String depth = play.depth();
        if (!depth.isEmpty() && s == null) {
            font.setColor(0.6f, 0.95f, 0.88f, 1);
            middle(batch, font, depth, width, 94 * k + lift);
            font.setColor(1, 1, 1, 1);
        }
        if (play.quiet.on) {
            middle(batch, font, String.format("Quiet: %.0f s", play.quiet.left), width, 114 * k + lift);
        }
        if (play.mist.on) {
            middle(batch, font, String.format("Hidden: %.0f s", play.mist.left), width, 134 * k + lift);
        }
    }

    /** What the mouse does in what is open. */
    private String hint(Spread s) {
        if (play.own.lifted != null) {
            return "left click: lay it down   right click: one of it   R: turn it   G, or outside: drop it   Esc: close";
        }
        return switch (s.of) {
            case OWN -> "left click or drag: move   right click: half a stack, or put it on   G, or drag it out: drop   Esc: close";
            case HOLDER, LEFT -> "left click or drag: move   right click: half a stack   Shift and click: straight across   Esc: close";
            case CHEST -> "left click or drag: move   right click: half a stack   Shift and click: straight across   Esc: close";
            case FALLEN -> "left click or drag: move   Shift and click: into your bag   R: all there is room for   Esc: close";
            case PERSON -> "left click or drag: take   right click: half a stack   Shift and click: into your bag   Esc: leave it";
            case SHOP -> (((Shop) s.whose).selling ? "left click: sell one   Shift and click: the whole stack   Tab: buy" : "left click: buy   Tab: sell") + "   Esc: done   you have " + play.own.bag.coins() + " coins";
        };
    }

    private static String price(Spread.Slot slot, Spread s) {
        String each = slot.item().many() ? " each" : "";
        return ((Shop) s.whose).selling ? slot.price() == 0 ? "\nthey don't want it" : "\nthey give " + slot.price() + " coins" + each : slot.price() == 0 ? "\ntake it" : "\n" + slot.price() + " coins";
    }

    private String about(Item i) {
        Kind k = i.kind();
        if (play.theirs(i)) {
            return "Everything they found out, in their own hand. Take it, and it goes into your book.";
        }
        if (!play.own.knows(k)) {
            return k.sort == Kind.Sort.AUGMENT ? "It is warm, and it moves when you hold it to you." : "You don't know what it does.";
        }
        return k.does + (k.works ? "" : "  (does nothing yet)") + (i.stolen() ? "   stolen" : "");
    }

    private String hint(Item i) {
        Kind k = i.kind();
        boolean known = play.own.knows(k);
        String use = switch (k.sort) {
            case AUGMENT -> "hold right click: hold it to your chest";
            case UTILITY -> !known ? "right click: try it" : switch (k) {
                case NAIL -> play.powers.carried().isEmpty() ? "right click a rock: take it along   left click a foot, a wing: nail it" : "right click: nail it there   G: let it fall";
                default -> com.example.abyss.item.Uses.hint(k);
            };
            case CURIO -> k.small() ? com.example.abyss.item.Uses.hint(k) : "right click: set it down";
            case CLOTHES -> "right click: put it on" + (k == Kind.CAP_LAMP ? "   T: cover it" : "");
            default -> switch (k) {
                case POWDER -> "right click: set it down and light it";
                case DRESSING -> "right click: splint or bandage what is broken";
                case COIL -> "right click a peg or wood: tie it there   Space, Ctrl: climb";
                case GRAPNEL -> com.example.abyss.item.Uses.hint(k);
                case HAMMER -> "right click: drive a peg in";
                case PEG -> "right click: drive it in, with a hammer";
                case BLOOD_RELIC -> "right click: set it down, to take root";
                case BOARDS, LOG, STONE, SHEAF, CLOTH, BARS -> "right click: into your pouch, to build with";
                case LAMP -> "right click: set it down   T: cover it";
                case TORCH -> "right click: stick it in the ground, or throw it";
                case FLARE -> "right click: light it and throw it";
                case STUMP_FEATHER -> "right click: tie them on your shoes";
                case PALE_SKIN -> "right click: pull it over you";
                case KNUCKLE -> "right click: lash it to a pick you have with you";
                case SHED_GLASS -> "right click: make a blade of it";
                case GLOWCAP -> "right click: throw it, and it sticks";
                case BOW -> "hold left click: draw it   right click: tie a torch, a rope or a Quickthorn to the arrow";
                default -> "right click: set it down";
            };
        };
        return use + (use.contains("left click") ? "" : "   left click: strike") + "   G: drop   X: look closely";
    }

    /** What the keys do, on as many lines as it needs: broken between one key and the next. */
    private List<String> lines(BitmapFont font, String text, float wide) {
        List<String> lines = new ArrayList<>();
        String line = "";
        for (String one : text.split(" {3}")) {
            String longer = line.isEmpty() ? one : line + "   " + one;
            layout.setText(font, longer);
            if (layout.width > wide && !line.isEmpty()) {
                lines.add(line);
                line = one;
            } else {
                line = longer;
            }
        }
        lines.add(line);
        return lines;
    }

    private void middle(SpriteBatch batch, BitmapFont font, String text, float width, float y) {
        layout.setText(font, text);
        font.draw(batch, text, (width - layout.width) / 2, y);
    }
}
