package com.example.abyss.core;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.InputAdapter;
import com.example.abyss.item.Party;
import com.example.abyss.engine.Failures;
import com.example.abyss.life.Life;
import com.example.abyss.life.Stage;
import com.example.abyss.play.Shelf;
import com.example.abyss.play.Shelf.Book;
import com.example.abyss.render.Atmosphere;
import com.example.abyss.render.Camera;
import com.example.abyss.render.Sheets;
import com.example.abyss.render.Tableau;
import com.example.abyss.settings.Settings;
import com.example.abyss.world.gen.Kept;
import com.example.abyss.world.gen.PerSeed;
import com.example.abyss.world.gen.island.Town;
import com.example.abyss.world.gen.island.TownMap;
import com.example.abyss.world.gen.island.Waterfalls;

import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * The game as it is played: the {@link Shelf} of all {@link Worlds}, then the {@link AbyssGame} of the one that was chosen, and the shelf again when it is
 * put away. Of a game nothing is kept but what it saved: the next one is made anew.
 */
public final class Start extends ApplicationAdapter implements Shelf.Keeper {

    private final Path home;
    /** The world to go into at once, or null; and where in it, or null. */
    private final String first;
    private final float[] pose;
    private final Party party;
    private final double hour;
    private final Settings settings;
    private final Window window;
    private Worlds worlds;
    private Shelf shelf;
    private Tableau tableau;
    private final Stage stage = new Stage();
    private final Sheets sheets = new Sheets();
    private final Camera camera = new Camera();
    private final Atmosphere air = new Atmosphere();
    private float time;
    private AbyssGame game;
    private Worlds.World in;
    private boolean leaving;
    /** Whether the world that is open has been drawn once: before that, what was saved isn't all put back, and nothing may be saved over it. */
    private boolean played;
    private boolean broken;
    /** The seed the next world gets that is left to chance. */
    private long chance;
    private final Map<Long, Ahead> ahead = new HashMap<>();

    /** What is worked out of a world before anybody goes into it: whether it has a town to begin in, and those who live there. */
    private record Ahead(CompletableFuture<Boolean> town, Life life) {
    }

    /**
     * @param home  the game's folder; worlds are in {@code saves} there
     * @param first the world to go into at once, made if there is none of that name; or null for the shelf
     * @param party how many that one is for, if it is made
     * @param pose  where to be in it, or null
     * @param hour  the hour it always is, or NaN: time goes by
     */
    public Start(Path home, String first, Party party, float[] pose, double hour) {
        this(home, new Settings(home), first, party, pose, hour);
    }

    /** The same, with settings that have been read already. */
    public Start(Path home, Settings settings, String first, Party party, float[] pose, double hour) {
        this.home = home;
        this.first = first;
        this.party = party;
        this.pose = pose;
        this.hour = hour;
        this.settings = settings;
        window = new Window(settings);
    }

    @Override
    public void create() {
        Failures.in(home.resolve("crashes"), this::stands);
        guarded(this::begins);
    }

    private void begins() {
        worlds = new Worlds(home.resolve("saves"));
        Kept.in(home.resolve("kept"));
        if (first == null) {
            shows();
        } else {
            enter(worlds.named(first, party));
        }
    }

    // ------------------------------------------------------------------ the shelf

    private void shows() {
        tableau = new Tableau(air);
        sets();
        camera.reversedZ = tableau.isReversedZ();
        List<Book> books = books();
        shelf = new Shelf(books, settings, this);
        if (books.size() < 2) {
            near(books.isEmpty() ? null : books.getFirst()); // it can hardly be another
        }
        Gdx.input.setCursorCatched(false);
        Gdx.input.setInputProcessor(new InputAdapter() {
            @Override
            public boolean keyTyped(char c) {
                if (c == '\b') {
                    key(com.badlogic.gdx.Input.Keys.BACKSPACE); // held down it comes again and again, as other letters do
                } else {
                    shelf.typed(c);
                }
                return true;
            }

            @Override
            public boolean keyDown(int key) {
                return key != com.badlogic.gdx.Input.Keys.BACKSPACE && key(key);
            }

            @Override
            public boolean touchDown(int x, int y, int pointer, int button) {
                shelf.button(button);
                return true;
            }

            @Override
            public boolean scrolled(float x, float y) {
                shelf.wheel(y > 0 ? 1 : -1);
                return true;
            }

            private boolean key(int key) {
                shelf.key(key);
                return true;
            }
        });
    }

    private List<Book> books() {
        return worlds.all().stream().map(w -> new Book(w.id, w.name(), w.seed(), w.hard(), w.party, w.days(), Files.exists(worlds.save(w)), w.delver(), w.dead())).toList();
    }

    private void putAway() {
        shelf.dispose();
        tableau.dispose();
        shelf = null;
        tableau = null;
        stage.clear();
        sheets.clear();
    }

    private Worlds.World of(Book b) {
        return worlds.all().stream().filter(w -> w.id.equals(b.id())).findFirst().orElseThrow();
    }

    /** The island of a seed, its water, its town and its people, which take some seconds: begins with them if nobody has. */
    private Ahead ahead(long seed) {
        return ahead.computeIfAbsent(seed, s -> {
            Town.prepare(s);
            return new Ahead(CompletableFuture.supplyAsync(() -> {
                Waterfalls.forSeed(s);
                return TownMap.of(s).start() != null;
            }, work -> Thread.ofPlatform().name("next world").daemon().start(work)), new Life(s));
        });
    }

    @Override
    public void near(Book b) {
        ahead(b == null ? next() : b.seed());
    }

    private long next() {
        Ahead a = ahead.get(chance);
        if (chance == 0 || a != null && a.town.isDone() && !a.town.join()) {
            chance = Worlds.chance(); // or one with nowhere to begin
        }
        return chance;
    }

    @Override
    public boolean ready(Book b, String seed) {
        if (b == null && seed.isBlank()) {
            Ahead a = ahead(next());
            return a.town.getNow(false) && a.life.ready();
        }
        Ahead a = ahead(b == null ? Worlds.seed(seed.strip()) : b.seed());
        return a.town.isDone() && (b != null && b.begun() && !of(b).sits || a.life.ready()); // somebody has to be there when it begins
    }

    @Override
    public void opens(Book b) {
        putAway();
        enter(of(b));
    }

    @Override
    public void makes(String name, String seed, boolean hard, Party party) {
        putAway();
        enter(worlds.make(name, seed.isBlank() ? String.valueOf(next()) : seed, hard, party));
    }

    @Override
    public void renames(Book b, String name) {
        worlds.rename(of(b), name);
        shelf.stand(books());
    }

    @Override
    public void tears(Book b) {
        try {
            worlds.delete(of(b));
        } catch (UncheckedIOException e) {
            Gdx.app.error("Abyss", "It is still there", e);
        }
        shelf.stand(books());
    }

    /** What the shelf itself shows of the settings; a world looks at them when it is opened. */
    @Override
    public void sets() {
        Gdx.graphics.setVSync(settings.on(Settings.Switch.WAITS));
        tableau.smooth(settings.on(Settings.Switch.SMOOTH), settings.on(Settings.Switch.GLOW));
    }

    @Override
    public void leaves() {
        Gdx.app.exit();
    }

    // ------------------------------------------------------------------ a world

    private void enter(Worlds.World w) {
        Gdx.app.log("Abyss", "World \"" + w.name() + "\", seed " + w.seed() + (w.hard() ? ", hard" : ""));
        in = w;
        played = false;
        chance = 0;
        Ahead a = ahead.remove(w.seed());
        ahead.clear();
        PerSeed.keepOnly(w.seed());
        game = new AbyssGame(pose).at(home).likes(settings).atHour(hour).savedAt(worlds.save(w)).world(w.seed(), w.hard(), this::tells, () -> leaving = true).expects(w.party).lived(a == null ? null : a.life);
        game.create();
        game.resize(Gdx.graphics.getWidth(), Gdx.graphics.getHeight());
        if (game.seed() != w.seed) {
            w.seed = game.seed(); // the save knows better
        }
        Gdx.input.setCursorCatched(true);
    }

    /** What the book of the world that is open says of it now. */
    private Book tells() {
        return new Book(in.id, in.name(), game.seed(), in.hard(), in.party, game.age() / WorldSaver.DAY, true, game.delver(), game.dead());
    }

    /** Leaves the world: it is saved, and all that was made for it is let go. */
    private void leave() {
        AbyssGame g = game;
        game = null;
        g.dispose();
        worlds.left(in, g.age(), g.delver(), g.dead(), g.sits());
        in = null;
    }

    @Override
    public void render() {
        guarded(this::frame);
    }

    /** Does something, and if the game breaks over it saves the world and writes down what happened before it ends. */
    private void guarded(Runnable does) {
        try {
            does.run();
        } catch (Throwable t) {
            crashed(t);
            throw t;
        }
    }

    /** The game ends with this: saves the world and writes a report, the first time it is told. Works without a window too, for what breaks outside a frame, as a key press can. */
    public void crashed(Throwable t) {
        if (broken) {
            return;
        }
        broken = true;
        List<String> more = new ArrayList<>();
        AbyssGame g = game;
        if (g != null && played) {
            more.add(g.rescue());
            try {
                worlds.left(in, g.age(), g.delver(), g.dead(), g.sits());
            } catch (RuntimeException e) {
                more.add("What the shelf says of the world couldn't be written: " + e);
            }
        } else if (in != null) {
            more.add("The world was being opened or put away, and its save was left alone: " + worlds.save(in));
        }
        Failures.crashed(t, more);
    }

    /** How things stand, for the report of something that went wrong. */
    private List<String> stands() {
        AbyssGame g = game;
        Worlds.World w = in;
        List<String> out = new ArrayList<>();
        out.add(w == null ? "At the shelf of worlds" : "In the world \"" + w.name() + "\" (" + w.id + ")");
        if (g != null && played) {
            out.addAll(g.stands());
        }
        return out;
    }

    private void frame() {
        boolean changed = window.frame();
        if (changed && game == null) {
            sets(); // whether frames wait for the screen has been set anew
        }
        if (game != null) {
            if (changed) {
                game.windowChanged();
            }
            game.render();
            played = true;
            if (leaving) {
                leaving = false;
                back();
            }
            return;
        }
        float dt = Math.min(Gdx.graphics.getDeltaTime(), 0.1f);
        time += dt;
        camera.viewportWidth = Gdx.graphics.getBackBufferWidth();
        camera.viewportHeight = Gdx.graphics.getBackBufferHeight();
        shelf.mouse(2f * Gdx.input.getX() / Math.max(1, Gdx.graphics.getWidth()) - 1, 1 - 2f * Gdx.input.getY() / Math.max(1, Gdx.graphics.getHeight()),
                Gdx.input.justTouched(), Gdx.input.isTouched());
        stage.clear();
        sheets.clear();
        shelf.show(stage, sheets, camera, air, dt);
        if (shelf != null) { // it may have been left
            tableau.draw(stage, sheets, camera, air, time, camera.viewportWidth, camera.viewportHeight);
        }
    }

    /** For checks: puts the world away, as its book does; goes into one again by its place on the shelf; and what can be told of the one that is open. */
    public void back() {
        leave();
        shows();
    }

    public void again(int nr) {
        putAway();
        enter(worlds.all().get(nr));
    }

    /** For checks: whether the page would let one in now, to a new world of a seed or to one by its place on the shelf. */
    public boolean lets(String seed, int nr) {
        return ready(seed != null ? null : books().get(nr), seed);
    }

    public boolean settled() {
        return game != null && game.settled();
    }

    public String told() {
        return game.told();
    }

    /** The world that is open, or null; and its save. */
    AbyssGame game() {
        return game;
    }

    Path save() {
        return worlds.save(in);
    }

    /** Whether the dark a world begins with is over, and there is something to see. */
    public boolean seen() {
        return game != null && game.play().opening.dark() < 1;
    }

    /** For checks: the world that is open is played by {@code by} from now on, every frame {@code beat} seconds of the game long. */
    public com.example.abyss.play.Play drives(java.util.function.BiConsumer<com.example.abyss.entity.PlayerInput, com.example.abyss.entity.Player> by, float beat) {
        game.driven(by, beat);
        return game.play();
    }

    @Override
    public void resize(int width, int height) {
        if (game != null) {
            game.resize(width, height);
        }
    }

    @Override
    public void pause() {
        if (game != null) {
            game.pause();
        }
    }

    @Override
    public void resume() {
        if (game != null) {
            game.resume();
        }
    }

    @Override
    public void dispose() {
        guarded(() -> {
            if (game != null) {
                leave();
            } else if (shelf != null) {
                putAway();
            }
        });
    }
}
