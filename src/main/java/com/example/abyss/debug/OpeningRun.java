package com.example.abyss.debug;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.PixmapIO;
import com.example.abyss.core.Start;
import com.example.abyss.entity.Player;
import com.example.abyss.entity.PlayerInput;
import com.example.abyss.life.Person;
import com.example.abyss.play.Play;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Plays the first minutes of a new world in a hidden window, each time another way: hears them out, walks off, hits whoever gives them the helmet, gives
 * blood too soon or never. Prints how it stands and what is said, and takes pictures on the way. Run by {@code gradlew openingRun}, in a folder of its own.
 */
public final class OpeningRun extends ApplicationAdapter {

    private static final float BEAT = 1 / 60f;
    /** Every way to play it. */
    private static final List<String> ALL = List.of("sits", "hears", "angry", "annoyed", "defeated", "amused", "worried", "hits", "blood", "never", "quits", "hard", "wall");

    private interface Act {
        void go();
    }

    private record Then(float at, Act act) {
    }

    private final Path dir;
    private final String seed;
    private final List<String> ways;
    /** Saves every other frame as a film, for as many seconds; or 0. */
    private final float films;
    private final Start start;
    private int nr = -1;
    private String way = "";
    private final List<Then> script = new ArrayList<>();
    private Play play;
    private Player player;
    private float t;
    private double[] goal;
    private double[] then;
    /** Which way they turn to look, in the clip. */
    private float turned;
    private float tipped = 3;
    private float heading = Float.NaN;
    private String heard = "";
    private int film;
    private boolean began;
    private boolean reopens;
    private float ends;

    private OpeningRun(Path dir, String seed, List<String> ways, float films, double hour) {
        this.dir = dir;
        this.seed = seed;
        this.ways = ways;
        this.films = films;
        String home = System.getProperty("home");
        start = new Start(home != null ? Path.of(home) : dir.resolve("home-" + ProcessHandle.current().pid()), null, com.example.abyss.item.Party.ALONE, null, hour);
    }

    public static void main(String[] args) throws Exception {
        Path dir = Files.createDirectories(Path.of(args[0]));
        Lwjgl3ApplicationConfiguration config = new Lwjgl3ApplicationConfiguration();
        config.setWindowedMode(1280, 720);
        config.setInitialVisible(false);
        config.disableAudio(true);
        config.useVsync(false);
        config.setForegroundFPS(0);
        new Lwjgl3Application(new OpeningRun(dir, args[1], args[2].equals("all") ? ALL : List.of(args[2].split(",")), Float.parseFloat(args[3]), Double.parseDouble(args[4])), config);
    }

    @Override
    public void create() {
        start.create();
    }

    @Override
    public void resize(int width, int height) {
        start.resize(width, height);
    }

    // ------------------------------------------------------------------ the ways

    private void at(float when, Act act) {
        script.add(new Then(when, act));
    }

    private void shot(float when, String name) {
        at(when, () -> picture(way + "-" + name));
    }

    private void writes() {
        script.clear();
        ends = 0;
        switch (way) {
            case "sits" -> {
                for (float s : new float[]{0.7f, 1.3f, 1.8f, 2.9f, 3.5f, 3.8f, 4.1f, 4.7f, 5.1f, 6.2f, 9, 14}) {
                    shot(s, String.format(Locale.ROOT, "%04.1f", s));
                }
                at(20, () -> player.yaw += 70);
                shot(20.5f, "looks");
                ends = 21;
            }
            case "hears" -> {
                at(9, () -> play.opening.up());
                for (float s : new float[]{9.1f, 9.25f, 9.5f, 9.8f, 10.3f, 14, 20, 27, 33, 38, 43, 48, 53}) {
                    shot(s, String.format(Locale.ROOT, "%04.1f", s));
                }
                at(41, this::takesBag);
                at(56, () -> goal = play.town().map().headquarters().at(53, 60));
                for (float s : new float[]{60, 66, 72, 78, 84, 90, 96, 102}) {
                    shot(s, String.format(Locale.ROOT, "%05.1f", s));
                }
                ends = 112;
            }
            case "angry", "annoyed", "defeated", "amused", "worried" -> {
                at(0.1f, () -> play.opening.takesIt(way.toUpperCase(Locale.ROOT)));
                at(1, () -> play.opening.up());
                shot(1.4f, "up");
                at(4, this::out);
                for (float s : new float[]{7.5f, 8.6f, 9.2f, 9.7f, 11.5f, 13, 15}) {
                    shot(s, String.format(Locale.ROOT, "%04.1f", s));
                }
                at(17, this::in);
                shot(24, "back");
                ends = 27;
            }
            case "hits" -> {
                at(12, () -> play.opening.up());
                at(12.8f, this::faces);
                at(13.4f, () -> play.strike());
                shot(13.7f, "blow");
                shot(14.5f, "after");
                shot(17, "later");
                ends = 24;
            }
            case "blood" -> {
                at(8, () -> play.opening.up());
                at(8.5f, () -> goal = play.town().map().headquarters().at(55.5, 60));
                at(14, () -> goal = play.town().map().headquarters().at(55.5, 79));
                at(18, this::bleeds);
                for (float s : new float[]{18.3f, 18.5f, 18.75f, 18.95f, 19.1f, 19.6f}) {
                    shot(s, String.format(Locale.ROOT, "%04.1f", s));
                }
                shot(20.5f, "said");
                shot(24, "after");
                ends = 34;
            }
            case "never" -> {
                at(8, () -> play.opening.up());
                at(9, this::takesBag);
                at(10, this::out);
                at(18, () -> player.vy = -60);
                at(18.1f, () -> play.dies("You fell."));
                shot(20, "dying");
                shot(24, "gone");
                for (float s : new float[]{29, 31, 33, 36, 40}) {
                    shot(s, String.format(Locale.ROOT, "%04.1f", s));
                }
                ends = 44;
            }
            case "quits" -> {
                at(3.2f, () -> reopens = true);
                ends = 12;
            }
            case "hard" -> {
                at(8, () -> play.opening.up());
                at(8.4f, this::takesBag);
                at(8.6f, () -> goal = play.town().map().headquarters().at(55.5, 62));
                shot(14, "arch");
                at(15, () -> goal = play.town().map().headquarters().at(55.5, 76));
                shot(20, "chamber");
                at(21, () -> goal = play.town().map().headquarters().at(60, 50));
                ends = 95;
            }
            case "clip" -> {
                // To be filmed: they look about, get up, and walk out in the middle of it.
                at(0.1f, () -> play.opening.takesIt("ANGRY"));
                at(7.4f, () -> turns(38, -16));
                at(9.6f, () -> turns(-14, 2));
                at(12.2f, () -> play.opening.up());
                at(15, this::out);
                ends = 31;
            }
            case "wall" -> {
                // Three of them, one after another, and then somebody goes to look for what is left.
                for (int k = 0; k < 3; k++) {
                    at(1 + k * 11, () -> play.opening.up());
                    int side = k;
                    at(1.4f + k * 11, () -> puts(play.town().map().headquarters().at(50 + side * 6, -14), 0, 0));
                    at(2 + k * 11, () -> play.dies("You fell."));
                }
                at(34, () -> play.opening.up());
                at(35, () -> puts(play.town().map().headquarters().at(56, -22), play.town().map().headquarters().facing(0, 1), -32));
                shot(37, "bodies");
                at(37.5f, () -> {
                    var wall = play.town().map().all(com.example.abyss.world.gen.island.TownPlan.Kind.WALL_OF_NAMES).getFirst();
                    puts(wall.at(wall.front() / 2.0, wall.deep() - 9 - 11), wall.facing(0, 1), 3);
                });
                shot(39.5f, "names");
                at(39.8f, () -> {
                    var wall = play.town().map().all(com.example.abyss.world.gen.island.TownPlan.Kind.WALL_OF_NAMES).getFirst();
                    puts(wall.at(wall.front() / 2.0 + 8, wall.deep() - 9 - 34), wall.facing(0, 1), -4);
                });
                shot(42, "names-far");
                ends = 43;
            }
            case "first" -> {
                // Goes on with the first world there is, in the folder given with -Dhome: for a save of an older game.
                at(2, () -> System.out.println("   has " + play.own.all().stream().map(i -> i.kind() + " " + i.count()).toList() + " at " + player.x + " " + player.y + " " + player.z
                        + (play.own.bagless() ? " without a bag" : "") + (play.fate.linked() ? " linked" : "") + (play.fate.hard() ? " hard" : "")));
                shot(3, "world");
                ends = 6;
            }
            default -> throw new IllegalArgumentException("No such way: " + way);
        }
        script.sort(java.util.Comparator.comparingDouble(Then::at));
    }

    private void out() {
        goal = play.town().map().headquarters().at(55.5, 14);
        then = play.town().map().headquarters().at(47, -17);
    }

    private void in() {
        goal = play.town().map().headquarters().at(55.5, 4);
        then = play.town().map().headquarters().at(64, 40);
    }

    /** Which way one sees the door from there, well to the left, so that they don't stand in the way of what comes out of it. */
    private float back() {
        double[] d = play.town().map().headquarters().at(42, 9);
        return (float) Math.toDegrees(Math.atan2(d[1] - player.z, d[0] - player.x));
    }

    private void turns(float by, float pitch) {
        turned = player.yaw + by;
        tipped = pitch;
    }

    private void puts(double[] at, double yaw, float pitch) {
        player.teleport(at[0], play.town().map().headquarters().y() + 0.5, at[1]);
        double y = play.town().map().headquarters().y();
        for (double up = 12; up > -12; up -= 0.5) {
            double g = play.town().ground(at[0], y + up, at[1]);
            if (!Double.isNaN(g)) {
                player.teleport(at[0], g + 0.05, at[1]);
                break;
            }
        }
        player.yaw = (float) Math.toDegrees(yaw);
        player.pitch = pitch;
    }

    private void takesBag() {
        play.opening.gets();
    }

    private void bleeds() {
        play.bleeds();
    }

    private void faces() {
        Person p = play.town().fitter();
        player.yaw = (float) Math.toDegrees(Math.atan2(p.z() - player.z, p.x() - player.x));
        player.pitch = -2;
    }

    private void drive(PlayerInput in, Player p) {
        if (way.equals("clip")) {
            // As somebody turns who has a hand on a mouse.
            float to = goal == null ? turned : (float) Math.toDegrees(Math.atan2(goal[1] - p.z, goal[0] - p.x));
            float by = (float) Math.IEEEremainder(to - p.yaw, 360);
            p.yaw += by * 0.075f;
            p.pitch += ((goal == null ? tipped : -6) - p.pitch) * 0.06f;
            turned = goal == null ? turned : p.yaw;
            in.forward = goal != null && Math.abs(by) < 50 ? 1 : 0;
            if (goal != null && Math.hypot(goal[0] - p.x, goal[1] - p.z) < 0.6) {
                goal = then;
                then = null;
                if (goal == null) {
                    turns(back() - p.yaw, -5); // to see what they make of it
                }
            }
            return;
        }
        if (goal == null) {
            return;
        }
        double dx = goal[0] - p.x;
        double dz = goal[1] - p.z;
        if (Math.hypot(dx, dz) < 0.4) {
            goal = then;
            then = null;
            if (goal == null && play.opening.state().contains("LEFT")) {
                p.yaw = back();
                p.pitch = -5;
            }
            return;
        }
        p.yaw = (float) Math.toDegrees(Math.atan2(dz, dx));
        p.pitch = -8;
        in.forward = 1;
    }

    // ------------------------------------------------------------------ the run

    @Override
    public void render() {
        start.render();
        if (nr < 0) {
            next();
            return;
        }
        if (!began) {
            if (!start.settled() || !play.arrived() || !play.opening.begun()) {
                return;
            }
            began = true;
            t = 0;
            System.out.println("== " + way + ": " + play.fate.name());
        }
        t += BEAT;
        if (films > 0 && (int) (t * 60) % 2 == 0) {
            save(dir.resolve("film-" + way), String.format("%05d.png", film++));
        }
        String now = String.join(" | ", play.town().spoken());
        if (!now.equals(heard) && !now.isEmpty()) {
            System.out.printf(Locale.ROOT, "%6.1f  %s   [%s]%n", t, now, play.opening.state());
        }
        heard = now;
        while (!script.isEmpty() && script.getFirst().at <= t) {
            script.removeFirst().act.go();
        }
        if (reopens) {
            // In the middle of having it put on; and then in the middle of a sentence.
            reopens = false;
            System.out.println("   put away: " + play.opening.state());
            start.back();
            start.again(0);
            joins();
            boolean first = ends < 13;
            began = false;
            at(1, () -> picture(way + (first ? "-again" : "-later")));
            at(5, () -> picture(way + (first ? "-again-on" : "-later-on")));
            if (first) {
                at(16, () -> reopens = true);
                ends = 20;
            } else {
                ends = 9;
            }
            return;
        }
        if (t > (films > 0 ? films : ends)) {
            System.out.println("   ends: " + play.opening.state() + ", " + play.town().standing().mood() + ", nr " + play.fate.nr());
            start.back();
            next();
        }
    }

    private void next() {
        if (++nr >= ways.size()) {
            Gdx.app.exit();
            return;
        }
        way = ways.get(nr);
        film = 0;
        if (way.equals("first")) {
            start.again(0);
        } else {
            start.makes("Run " + way, seed, way.equals("hard") || way.equals("wall"), com.example.abyss.item.Party.ALONE);
        }
        joins();
        writes();
    }

    private void joins() {
        began = false;
        goal = null;
        play = start.drives(this::drive, BEAT);
        player = play.player();
        turned = player.yaw;
        script.clear();
    }

    private void picture(String name) {
        save(dir, name + ".png");
    }

    private static void save(Path dir, String name) {
        Pixmap p = Pixmap.createFromFrameBuffer(0, 0, Gdx.graphics.getBackBufferWidth(), Gdx.graphics.getBackBufferHeight());
        PixmapIO.writePNG(Gdx.files.absolute(dir.toAbsolutePath().resolve(name).toString()), p, 1, true);
        p.dispose();
    }

    @Override
    public void dispose() {
        start.dispose();
    }
}
