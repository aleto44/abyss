package com.example.abyss.core;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.InputAdapter;
import com.badlogic.gdx.InputMultiplexer;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Vector3;
import com.example.abyss.WorldConstants;
import com.example.abyss.console.Commands;
import com.example.abyss.console.Console;
import com.example.abyss.debug.DebugOverlay;
import com.example.abyss.engine.jobs.JobSystem;
import com.example.abyss.engine.profile.FrameProfiler;
import com.example.abyss.engine.profile.GpuTimer;
import com.example.abyss.engine.profile.Part;
import com.example.abyss.entity.BlockRaycast;
import com.example.abyss.entity.Body;
import com.example.abyss.entity.CameraHeight;
import com.example.abyss.entity.CameraRig;
import com.example.abyss.entity.DoubleTap;
import com.example.abyss.entity.Course;
import com.example.abyss.entity.Player;
import com.example.abyss.entity.PlayerInput;
import com.example.abyss.entity.Swimming;
import com.example.abyss.world.water.WaterFlow;
import com.example.abyss.model.FineModel;
import com.example.abyss.model.Models;
import com.example.abyss.play.Play;
import com.example.abyss.render.Atmosphere;
import com.example.abyss.render.Camera;
import com.example.abyss.render.ModelRenderer;
import com.example.abyss.render.OceanRenderer;
import com.example.abyss.render.RenderStats;
import com.example.abyss.render.SceneTarget;
import com.example.abyss.render.SkyRenderer;
import com.example.abyss.render.WorldRenderer;
import com.example.abyss.settings.Keys;
import com.example.abyss.settings.Keys.Action;
import com.example.abyss.settings.Settings;
import com.example.abyss.settings.Settings.Level;
import com.example.abyss.settings.Settings.Switch;
import com.example.abyss.sound.Soundscape;
import com.example.abyss.world.World;
import com.example.abyss.light.Lights;
import com.example.abyss.render.LampTextures;
import com.example.abyss.world.air.Air;
import com.example.abyss.world.air.Day;
import com.example.abyss.world.air.Breath;
import com.example.abyss.world.chunk.Chunk;
import com.example.abyss.world.edit.DistantEdits;
import com.example.abyss.world.edit.Regrowth;
import com.example.abyss.world.edit.SaveFile;
import com.example.abyss.world.edit.WorldEdits;
import com.example.abyss.world.gen.ProceduralGenerator;
import com.example.abyss.world.gen.island.Town;
import com.example.abyss.world.gen.island.Waterfalls;
import com.example.abyss.world.lod.LodLayout;
import com.example.abyss.world.lod.LodStats;
import com.example.abyss.world.lod.LodStreamer;
import com.example.abyss.world.stream.ChunkStreamer;
import com.example.abyss.world.stream.StreamerStats;
import com.example.abyss.world.voxel.FineBlocks;
import com.example.abyss.world.power.FarBlocks;
import com.example.abyss.world.power.Powers;
import com.example.abyss.world.voxel.VoxelType;

import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.util.ArrayList;
import java.util.List;

/**
 * The game: owns the world, streaming, rendering and the player, and runs the frame.
 * Simulation runs at a fixed 60 ticks per second; rendering interpolates between ticks.
 */
public final class AbyssGame extends ApplicationAdapter {

    /** The world all checks, pictures, clips and measurements are made in, and the first one there was. */
    public static final long SEED = 42L;
    private static final float TICK_SECONDS = 1f / 60f;
    private static final int MAX_TICKS_PER_FRAME = 5;
    private static final float REACH = 7f;
    private static final float MOUSE_SENSITIVITY = 0.12f;
    /** How much of that is gone while they aim at something far off, seen from outside. */
    private static final float SLOWED = 0.42f;
    /** Through one's own eyes a roll takes the view so far down, in blocks, and has it nod so far, in degrees. */
    private static final float ROLL_DIPS = 0.4f;
    private static final float ROLL_NODS = 24;
    private static final double SPAWN_X = 1250.5;
    private static final double SPAWN_Y = 160;
    private static final double SPAWN_Z = 0.5;

    private final VoxelType[] hotbar = {
            VoxelType.STONE, VoxelType.DIRT, VoxelType.GRASS, VoxelType.WOOD, VoxelType.MUSHROOM,
            VoxelType.CORAL, VoxelType.CRYSTAL, VoxelType.OBSIDIAN, VoxelType.WATER
    };

    /** Set when measuring frame times ({@link #forFlythrough}). */
    private FlythroughBenchmark flythrough;
    private final SwapRecorder swaps;
    private final ViewCapture capture;
    private TownScenes townScenes;
    private BaseScenes baseScenes;
    private WildScenes wildScenes;
    private LampScenes lampScenes;
    private KeeperScenes keeperScenes;
    private HandyScenes handyScenes;
    private GrownScenes grownScenes;
    private GraveScenes graveScenes;
    private AroundScenes aroundScenes;
    private DeepScenes deepScenes;
    private Scenes scenes;
    private DistantCapture distant;
    /** Set when recording a scripted clip ({@link #forClip}). */
    private ClipRecorder clip;
    /** The clip goes without what is far off. */
    private boolean near;
    /** Where its sound goes, or null for a silent one. */
    private com.example.abyss.sound.SoundFilm film;

    private World world;
    /** Water let loose where the player opens a way for it. */
    private WaterFlow waterFlow;
    /** Every block changed since the world was made. */
    private WorldEdits edits;
    /** The world growing back over them. */
    private Regrowth regrowth;
    /** Where this world is saved, or null when nothing is (checks, recordings, --pose). */
    private WorldSaver saver;
    private java.nio.file.Path savePath;
    private com.example.abyss.item.Party party = com.example.abyss.item.Party.ALONE;
    private JobSystem jobs;
    private ChunkStreamer streamer;
    private LodStreamer lodStreamer;
    /** The people, what they work, and the animals. */
    private com.example.abyss.life.Life life;
    /** What moves and who lies in the shelters and abandoned places down there. */
    private com.example.abyss.life.Below below;
    /** All that is heard. */
    private Soundscape sound;
    /** Every light but the sky's. */
    private Lights lights;
    private WorldRenderer renderer;
    private SceneTarget sceneTarget;
    private SkyRenderer sky;
    private OceanRenderer ocean;
    /** The world's clock and wind: water, waves, plants and the breath all run on it. */
    private Air air = new Air(SEED);
    private final float[] wind = new float[3];
    private final Camera camera = new Camera();
    private final Atmosphere atmosphere = new Atmosphere();
    private Player player;
    private final PlayerInput input = new PlayerInput();
    /** Double tap of Space: a roll. */
    private final DoubleTap spaceTap = new DoubleTap();
    /** They want to roll, at the next tick. */
    private boolean rolls;
    /** F5: the camera stands behind the player, who is drawn as a figure. */
    private boolean thirdPerson;
    /** Whether the view is outside the player whether they like it or not: they are dead. */
    private boolean outside;
    /** Whether they are in their book. */
    private boolean reads;
    private final CameraRig rig = new CameraRig();
    /** Whether this frame is seen with it. */
    private boolean behind;
    /** The height a clip's camera follows. */
    private final CameraHeight followHeight = new CameraHeight();
    /** What the player does with their hands, and how they and what they have look. */
    private PlayMode hands;
    /** Whether the mouse is a pointer on what is open. */
    private boolean pointing;
    /** Takes the keys while something is being written in the knowledge book. */
    private PlayMode.Pen pen;
    /** Camera head bob while walking (/bob). */
    private boolean headBob = true;
    /** The player's eyes this frame: where blocks are aimed from, whichever view is on. */
    private final Vector3 eye = new Vector3();
    /** The way from the eyes to what is under the middle of the screen; through their own eyes, the way the camera looks. */
    private final Vector3 aim = new Vector3(1, 0, 0);
    /** Where looking at things starts: the eyes, or beside them where the middle of the screen passes them ({@link CameraRig#aim}). */
    private final Vector3 aimFrom = new Vector3();
    /** Models put in the world, each with a body that gravity pulls down. */
    private final List<Thing> things = new ArrayList<>();

    /** A model in the world, the body that moves it, and since when it has been lying still. */
    private static final class Thing {
        final ModelRenderer.Instance model;
        final Body body;
        boolean lies;
        /** The world's age when it came to rest; kept from the save until it moves. */
        double since;
        double x;
        double y;
        double z;

        Thing(ModelRenderer.Instance model, Body body, double since) {
            this.model = model;
            this.body = body;
            this.since = since;
        }
    }

    /** What a click does to the world, instead of mining one block; null for mining. */
    private Powers.Power power;
    private Powers powers;
    private DistantEdits distantEdits;

    private final FrameProfiler profiler = new FrameProfiler();
    private final FrameProfiler.Scope tickScope = profiler.scope("tick");
    private final FrameProfiler.Scope streamScope = profiler.scope("stream");
    private final FrameProfiler.Scope uploadScope = profiler.scope("upload");
    private final FrameProfiler.Scope renderScope = profiler.scope("render");
    private final FrameProfiler.Scope hudScope = profiler.scope("hud");
    private GpuTimer gpuTimer;

    private SpriteBatch batch;
    private BitmapFont font;
    private ShapeRenderer shapes;
    private DebugOverlay overlay;
    private Console console;
    private final Matrix4 screenMatrix = new Matrix4();

    private float accumulator;
    private int radiusH = WorldConstants.DEFAULT_RENDER_RADIUS_H;
    private int radiusV = WorldConstants.DEFAULT_RENDER_RADIUS_V;
    private boolean showDebug = true;
    /** How often a second the debug overlay's text is worked out again. */
    private static final int DEBUG_TEXT_HZ = 8;
    private List<String> debugText = List.of();
    private int framesToDebugText;
    private boolean vsync = true;
    /** Frames yet in which the mouse doesn't turn the view. */
    private int unmoved;
    private int hotbarIndex;
    /** When the player last could move, for the HUD's note that terrain is loading. */
    private long waitingSince = System.nanoTime();
    /** When the wheel last changed the flying speed: the HUD shows it for a moment. */
    /** Where the player is heading, for the chunks on the way. */
    private final Course course = new Course();
    private long flySpeedShownAt = System.nanoTime() - FLY_SPEED_SHOWN_NANOS;
    private static final long FLY_SPEED_SHOWN_NANOS = 2_000_000_000L;
    /** The longest a frame waits for the lamps round somebody who has just come through a door that leads somewhere else, in nanoseconds. */
    private static final long ARRIVES = 60_000_000L;
    private BlockRaycast.Hit target;

    private final float[] startPose;
    /** The hour it always is, for pictures, films and timings, or NaN in play, where time goes by. */
    private double hour = Double.NaN;
    /** Which abyss this is. */
    private long seed = SEED;
    /** Where the game keeps what isn't a world's: sounds of one's own. */
    private java.nio.file.Path home = java.nio.file.Path.of(System.getProperty("user.home"), ".abyss");
    private Settings settings = new Settings();
    /** For checks: what is pressed at every tick in place of the keys, and how long every frame takes in the game; or null, and 0. */
    private java.util.function.BiConsumer<PlayerInput, Player> driver;
    private float beat;
    /** Whether this is a world somebody made to play in, from its first minutes on; and whether who dies in a new one is gone. */
    private boolean played;
    private boolean hard;
    /** What to do when the player puts this world away; null when there is nowhere to go back to. */
    private Runnable leaves;
    /** What the shelf says of this world, for its book; null if it isn't on one. */
    private java.util.function.Supplier<com.example.abyss.play.Shelf.Book> tells;
    /** Whether everything stands still. */
    private boolean stands;

    /** @param startPose x, y, z, yaw, pitch to start at (flying, no collision), or null for spawn */
    public AbyssGame(float[] startPose) {
        this(startPose, null, null);
    }

    private AbyssGame(float[] startPose, ViewCapture capture, SwapRecorder swaps) {
        this.startPose = startPose;
        this.capture = capture;
        this.swaps = swaps;
    }

    /**
     * A game that plays through scenes measuring how long its frames take, then exits; see {@link FlythroughBenchmark}.
     *
     * @param gpu    whether to measure what drawing costs the graphics card instead
     * @param frames where to write a table of every frame of each scene, or null
     */
    public static AbyssGame forFlythrough(String route, boolean gpu, java.nio.file.Path frames) {
        AbyssGame game = new AbyssGame(null, null, null);
        game.flythrough = new FlythroughBenchmark(route, gpu, frames);
        return game;
    }

    /**
     * A game that flies fixed paths measuring how much swaps between levels of detail change
     * the picture, writes its report to {@code outDir} and exits; see {@link SwapRecorder}.
     */
    public static AbyssGame forSwaps(java.nio.file.Path outDir, boolean fades, java.util.List<String> only) {
        return new AbyssGame(null, null, new SwapRecorder(outDir, fades, only));
    }

    /**
     * A game that renders each view to {@code outDir/<name>.png} once its terrain has loaded,
     * then exits; see {@link ViewCapture}.
     *
     * @param views name, x, y, z, yaw, pitch per view; null for the standard set
     * @param only   if not null, keep only the standard views whose names contain one of these
     * @param baselineDir pictures to compare against, or null
     */
    public static AbyssGame forCapture(List<String[]> views, List<String> only,
                                       java.nio.file.Path outDir, java.nio.file.Path baselineDir) {
        List<ViewCapture.View> list = new ArrayList<>();
        if (views == null) {
            for (ViewCapture.View view : ViewCapture.standardViews()) {
                if (only == null) {
                    list.add(view);
                    continue;
                }
                for (String word : only) { // crater@22: those with crater in their names, at ten in the evening
                    String[] parts = word.trim().split("@");
                    if (view.name().contains(parts[0])) {
                        list.add(parts.length > 1 ? view.at(parts[1]) : view);
                        if (parts.length == 1) {
                            break;
                        }
                    }
                }
            }
        } else {
            for (String[] v : views) {
                list.add(new ViewCapture.View(v[0], Float.parseFloat(v[1]), Float.parseFloat(v[2]),
                        Float.parseFloat(v[3]), Float.parseFloat(v[4]), Float.parseFloat(v[5])));
            }
        }
        return new AbyssGame(null, new ViewCapture(list, outDir, baselineDir), null);
    }

    /**
     * A game that plays a scripted clip at a fixed step and saves every frame to
     * {@code outDir/<name>/}, then exits; see {@link ClipRecorder}.
     */
    public static AbyssGame forClip(String name, java.nio.file.Path outDir, boolean near) {
        AbyssGame game = new AbyssGame(null, null, null);
        game.clip = new ClipRecorder(name, outDir);
        game.near = near;
        return game;
    }

    /** A game that compares pictures of places in blocks and in distant terrain, then exits; see {@link DistantCapture}. */
    public static AbyssGame forDistant(java.nio.file.Path outDir, java.util.List<String> only) {
        AbyssGame game = new AbyssGame(null, null, null);
        game.distant = new DistantCapture(outDir, only);
        return game;
    }

    /** Has it always be this hour of the day; else pictures, films and timings are of a late afternoon, and play begins in the morning. */
    public AbyssGame atHour(double hour) {
        this.hour = hour;
        return this;
    }

    /** Loads the world saved at {@code file} when it starts, if there is one, and keeps it saved. */
    public AbyssGame savedAt(java.nio.file.Path file) {
        savePath = file;
        return this;
    }

    /**
     * How many people the world is for, if it is a new one: what lies in it goes by that, for good. A world that has been saved knows it already, and
     * that is what counts. Without this it is for one.
     */
    public AbyssGame expects(com.example.abyss.item.Party people) {
        party = people;
        return this;
    }

    /** How whoever plays it likes it; else all is as usual. */
    public AbyssGame likes(Settings settings) {
        this.settings = settings;
        Keys.use(settings.keys);
        return this;
    }

    private static Keys keys() {
        return Keys.current();
    }

    /** The game's folder, if it isn't {@code .abyss} in the home folder. */
    public AbyssGame at(java.nio.file.Path home) {
        this.home = home;
        return this;
    }

    /** For checks: played by {@code by} from now on, every frame {@code beat} seconds of the game long. */
    AbyssGame driven(java.util.function.BiConsumer<PlayerInput, Player> by, float beat) {
        driver = by;
        this.beat = beat;
        return this;
    }

    com.example.abyss.play.Play play() {
        return hands.play;
    }

    /**
     * One of the {@link Worlds}: a new one begins with its first minutes.
     *
     * @param hard   for a new one, whether who dies there is gone; an old one knows that itself
     * @param tells  what its book says of it
     * @param leaves is told when the player puts it away
     */
    AbyssGame world(long seed, boolean hard, java.util.function.Supplier<com.example.abyss.play.Shelf.Book> tells, Runnable leaves) {
        this.tells = tells;
        this.seed = seed;
        this.hard = hard;
        this.leaves = leaves;
        played = true;
        return this;
    }

    /** With those who live there, if they have been found out already; else null. */
    AbyssGame lived(com.example.abyss.life.Life life) {
        this.life = life;
        return this;
    }

    long seed() {
        return seed;
    }

    /** How old the world is, in seconds of play. */
    double age() {
        return air.age();
    }

    /** What the delver who is down there now is called, or empty; and how many before them are dead. */
    String delver() {
        return hands.play.fate.name();
    }

    int dead() {
        return hands.play.fate.gone().size();
    }

    /** Whether they sit in the delvers' house, or are dead and somebody may soon sit there. */
    boolean sits() {
        return hands.play.opening.seated() || hands.play.down();
    }

    /** Whether the terrain round them is there, and everybody who lives here. */
    boolean settled() {
        return loaded() && life.ready();
    }

    /** The game has crashed: saves the world if it can still be saved, and says what became of it. */
    String rescue() {
        return saver == null ? "This run keeps no save." : saver.rescue(this::save);
    }

    /** How things stand, for the report of something that went wrong. */
    List<String> stands() {
        return List.of(String.format(java.util.Locale.ROOT, "World: seed %d%s, %.0f s old, the hour %.1f", seed, hard ? ", hard" : "", air.age(), air.day.hour(air.age())),
                String.format(java.util.Locale.ROOT, "Player: /tp %.1f %.1f %.1f, turned %.1f, looking %.1f up, %s, in %s, %s", player.x, player.y, player.z, player.yaw, player.pitch,
                        player.flying ? "flying" : "on foot", com.example.abyss.world.gen.Layer.forY((int) Math.floor(player.y)).name(), thirdPerson ? "seen from behind" : "through their eyes"));
    }

    /** For checks: where they are, and what is round them. */
    String told() {
        com.example.abyss.world.gen.island.TownMap map = com.example.abyss.world.gen.island.TownMap.of(seed);
        return String.format(java.util.Locale.ROOT, "seed %d%s, age %.1f, at %.1f %.1f %.1f, town %s", seed, hard ? " hard" : "", air.age(), player.x, player.y, player.z,
                map.headquarters() == null ? "none" : "there");
    }

    /** Process exit code after the window closes: non-zero when a capture failed. */
    public int exitCode() {
        return capture != null ? capture.exitCode() : distant != null ? distant.exitCode() : 0;
    }

    @Override
    public void create() {
        if (Double.isNaN(hour) && (capture != null || swaps != null || distant != null || clip != null || flythrough != null)) {
            hour = Day.AFTERNOON;
        } else if (hour < 0) {
            hour = Double.NaN; // time goes on, in a timing too
        }
        world = new World();
        waterFlow = new WaterFlow(world);
        if (savePath != null) {
            saver = new WorldSaver(savePath, capture != null);
            seed = saver.load(seed);
            if (!saver.isNew()) {
                party = com.example.abyss.item.Party.of(saver.sections().get("party"));
            }
        }
        air = new Air(seed);
        air.day.hold(hour, false);
        edits = saver == null ? new WorldEdits() : saver.edits();
        world.keepEdits(edits, air::age);
        distantEdits = new DistantEdits(edits);
        regrowth = new Regrowth(world, edits, this::isOccupied, (x, y, z) -> {
            waterFlow.wake(x, y, z);
            if (hands != null) {
                hands.play.grown(x, y, z);
            }
        });
        powers = new Powers(world, air, regrowth, (x, y, z) -> isOccupied(x, y, z) || hands.play.lies(x, y, z), this::blockEdited);
        world.setLoadListener(regrowth::chunkLoaded);
        jobs = new JobSystem(WorldConstants.WORKER_THREADS);
        powers.setFar(new FarBlocks(world, edits, jobs, () -> new ProceduralGenerator(seed)));
        lights = new Lights(world, jobs, () -> new ProceduralGenerator(seed));
        atmosphere.lamps = new LampTextures(lights);
        Town.prepare(seed);
        if (life == null) {
            life = new com.example.abyss.life.Life(seed, air.day);
        } else {
            life.livesBy(air.day);
        }
        below = new com.example.abyss.life.Below(seed);
        renderer = new WorldRenderer(world);
        radiusH = Math.round(settings.get(Level.FAR));
        radiusV = radiusV(radiusH);
        streamer = new ChunkStreamer(world, jobs, renderer, () -> new ProceduralGenerator(seed), radiusH, radiusV);
        streamer.setEdits(distantEdits);
        renderer.setPowers(powers);
        renderer.setNearMeshedQuery(streamer::isMeshedInRange);
        lodStreamer = new LodStreamer(jobs, renderer, () -> new ProceduralGenerator(seed));
        lodStreamer.setEdits(distantEdits);
        sceneTarget = new SceneTarget();
        sky = new SkyRenderer();
        ocean = new OceanRenderer();
        renderer.setOcean(ocean, sceneTarget);
        sceneTarget.setSmooth(settings.on(Switch.SMOOTH));
        sceneTarget.setBloom(settings.on(Switch.GLOW));
        renderer.setShadows(settings.on(Switch.SHADOWS));
        renderer.setPlants(settings.on(Switch.PLANTS));
        vsync = settings.on(Switch.WAITS);
        Gdx.graphics.setVSync(vsync);
        renderer.setWaterfalls(Waterfalls.forSeed(seed));
        renderer.setSteam(seed);
        renderer.setRafts(seed);
        renderer.setIsles(seed);
        renderer.setAir(air);
        renderer.setStage(life.stage(), capture == null);
        life.stage().watch(renderer.sight(camera));
        camera.reversedZ = sceneTarget.isReversedZ();
        Gdx.app.log("Abyss", "Depth: " + (camera.reversedZ ? "reversed float (clip control)" : "standard"));
        player = new Player(SPAWN_X, SPAWN_Y, SPAWN_Z);
        player.air = air;
        com.example.abyss.world.water.Rafts rafts = new com.example.abyss.world.water.Rafts(seed);
        player.ground = below.ground(life.ground(new com.example.abyss.world.water.RaftGround(rafts, air.wind)));
        player.yaw = 180f;
        player.flying = true; // start in fly mode for exploring; a double tap of Space or F toggles walking
        hands = new PlayMode(new Play(world, player, air, powers, seed, party));
        hands.play.below(below);
        renderer.setSheets(hands.view.pages());
        if (clip != null) {
            film = com.example.abyss.sound.SoundFilm.open(clip.folder());
        }
        boolean audible = capture == null && swaps == null && distant == null && (clip == null || film != null);
        sound = new Soundscape(seed, audible, flythrough != null || clip != null ? null : home, settings, line -> Gdx.app.log("Abyss", line), film);
        if (flythrough != null) {
            sound.silence(); // it is played, so that it is measured, but nobody has to listen
        }
        com.example.abyss.mob.Pit.shapes();
        hands.play.meets(new com.example.abyss.mob.Pit(seed, sound.noises()));
        renderer.swarms = hands.play.pit().swarms();
        rafts.wake = hands.play.pit().wake();
        renderer.wake(rafts.wake);
        air.wash = hands.play.pit().wash();
        renderer.sown = to -> hands.play.pit().tufts(to, camera.position.x, camera.position.y, camera.position.z);
        player.ground = hands.play.pit().ground(player.ground);
        powers.setHeard(sound::struck, sound::dug);
        powers.setCrash((what, type, x, y, z, big) -> sound.crash().heard(what, type, x, y, z, big));
        // What lives near by hears it too: whatever is louder than a step makes it run, from a third of as far as we would hear it.
        sound.tell((x, y, z, carries) -> {
            if (carries > 20) {
                life.startles(x, y, z, Math.min(160, carries * 0.35)); // powder rolls for miles, but they only run from what is near
            }
        });
        hands.play.hears((cue, x, y, z) -> sound.made(switch (cue) {
            case LIGHTS -> com.example.abyss.sound.Sound.KINDLE;
            case HISS -> com.example.abyss.sound.Sound.HISS;
            case FLARE -> com.example.abyss.sound.Sound.FLARE_CATCHES;
            case SHUTTER -> com.example.abyss.sound.Sound.SHUTTER;
            case UNCORKS -> com.example.abyss.sound.Sound.NOON_OPENS;
            case DARKENS -> com.example.abyss.sound.Sound.DARK_FALLS;
            case LIES -> com.example.abyss.sound.Sound.LIE_DOWN;
            case WHISTLES -> com.example.abyss.sound.Sound.TAKE_CLOTH;
        }, x, y, z));
        hands.play.ears = sound::heard;
        boolean fresh = saver == null || saver.isNew(); // asked now: once it is restored, it says it is
        if (capture == null && swaps == null && clip == null && flythrough == null && startPose == null && fresh) {
            toSpawn(); // in the delvers' house, on their feet
        }
        if (saver != null) {
            hands.restore(saver.sections(), seed);
            for (SaveFile.Lying l : saver.restore(air, player, waterFlow, powers)) {
                addThing(l.x(), l.y(), l.z(), l.yaw(), l.since());
            }
        }
        if (played) {
            showDebug = false; // F3 brings it
            hands.play.opening.built = this::built;
            if (fresh) {
                hands.play.begins(hard, com.example.abyss.world.gen.island.TownMap.of(seed));
            } else {
                setThirdPerson(hands.play.opening.third);
            }
        }
        if (startPose != null) {
            player.teleport(startPose[0], startPose[1], startPose[2]);
            player.yaw = startPose[3];
            player.pitch = startPose[4];
            player.noclip = true;
        }
        gpuTimer = new GpuTimer();

        batch = new SpriteBatch();
        font = new BitmapFont();
        shapes = new ShapeRenderer();
        overlay = new DebugOverlay(batch, font, shapes);

        hands.play.worldBook.kept(settings, new com.example.abyss.play.WorldBook.Keeper() {
            @Override
            public com.example.abyss.play.Shelf.Book tells() {
                return tells != null ? tells.get() : new com.example.abyss.play.Shelf.Book("", "Abyss " + seed, seed, hard, com.example.abyss.item.Party.ALONE, air.age() / WorldSaver.DAY, true, delver(), dead());
            }

            @Override
            public void leaves() {
                if (leaves != null) {
                    leaves.run();
                } else {
                    Gdx.app.exit();
                }
            }

            @Override
            public void sets() {
                takesUp();
            }
        });
        pen = new PlayMode.Pen(hands);
        Commands commands = new Commands();
        console = new Console(commands);
        GameCommands.register(commands, this, console);
        Gdx.input.setInputProcessor(new InputMultiplexer(new PlayMode.Turner(hands), pen, console, new InputAdapter() {
            @Override
            public boolean scrolled(float amountX, float amountY) {
                int step = amountY > 0 ? 1 : -1;
                if (hands.play.reading.open()) {
                    hands.play.reading.leaf(step);
                    return true;
                }
                if (amountY == 0) {
                    return true;
                }
                boolean other = keys().down(Action.NEXT);
                if (!other && hands.play.grown.wheel(step)) {
                    return true;
                }
                if (!other && !hands.play.builds()) {
                    zoom(step);
                    return true;
                }
                if (other && (player.flying || player.noclip)) {
                    player.stepFlySpeed(-step); // wheel up: faster
                    flySpeedShownAt = System.nanoTime();
                    return true;
                }
                if (!hands.blocks) {
                    hands.play.cycle(step);
                    return true;
                }
                hotbarIndex = Math.floorMod(hotbarIndex + step, hotbar.length);
                return true;
            }
        }));
        if (distant != null) {
            vsync = false;
            Gdx.graphics.setVSync(false);
            showDebug = false;
            renderer.setFades(false);
            distant.begin(seed);
        }
        if (swaps != null) {
            vsync = false;
            Gdx.graphics.setVSync(false);
            player.noclip = true;
            showDebug = false;
            renderer.setFades(swaps.fades());
        }
        if (flythrough != null || capture != null) {
            vsync = false;
            Gdx.graphics.setVSync(false);
            player.noclip = true;
        }
        if (clip != null) {
            vsync = false;
            Gdx.graphics.setVSync(false);
            showDebug = false;
            thirdPerson = !clip.firstPerson(); // the figure is drawn in third person
            if (near) {
                setRenderDistance(4);
                lodStreamer.setEnabled(false);
            }
        }
        if (capture != null) {
            showDebug = false;
            // A picture must not catch a swap between levels of detail halfway.
            renderer.setFades(false);
            capture.useGenerator(new ProceduralGenerator(seed));
            capture.useLife(life);
            capture.useFinds(hands.play.finds);
        }
    }

    /** The window fills the screen now, or no longer. The mouse is somewhere else in it for that, but nobody has moved it; and whether frames wait for the screen has been set anew. */
    void windowChanged() {
        unmoved = 5;
        Gdx.graphics.setVSync(vsync);
    }

    @Override
    public void resize(int width, int height) {
        camera.viewportWidth = width;
        camera.viewportHeight = height;
    }

    @Override
    public void render() {
        profiler.beginFrame();
        if (flythrough != null) {
            flythrough.frame();
        }
        float dt = beat > 0 ? beat : Math.min(Gdx.graphics.getDeltaTime(), 0.25f);
        float real = dt;
        if (hands.play.worldBook.paused() != stands) {
            stands = !stands;
            sound.hush(stands);
        }
        if (stands) {
            dt = 1e-6f; // no time goes by; 0 would be a picture, which has everything in its place at once
        }
        if (clip != null) {
            dt = ClipRecorder.FRAME; // game time per frame, however long the frame takes
            hands.view.dressed();
            clip.noises = sound.noises();
            clip.beforeFrame(player, air, player.ground,
                    streamer.isSettled() && lodStreamer.isSettled() && !renderer.hasPendingUploads() && life.ready(), world, hands.play);
            clip.acts(world, air, player, hands.play, powers, life);
            if (film != null) {
                film.keeps(clip.recording());
            }
        }
        if (distant != null) {
            distantStep(dt);
            return;
        }
        if (swaps != null) {
            swapStep(dt);
            return;
        }

        // While the console is open the keyboard is its own; the game reads keys by polling.
        boolean typing = capture == null && (console.capturesKeys() | pen.writes());
        if (capture == null && !typing) {
            handleFrameInput();
        }

        tickScope.begin();
        if (capture != null) {
            capture.placePlayer(player);
            accumulator = 0;
        }
        accumulator += stands ? 0 : dt;
        int ticks = 0;
        while (accumulator >= TICK_SECONDS && ticks < MAX_TICKS_PER_FRAME) {
            Part.BODIES.begins();
            if (clip != null) {
                clip.input(input, player, TICK_SECONDS);
            } else if (flythrough != null) {
                flythrough.input(input, player, TICK_SECONDS);
            } else if (typing || hands.play.down() || hands.play.worldBook.asks()) {
                input.clear();
            } else if (driver != null) {
                input.clear();
                driver.accept(input, player);
            } else {
                readMovementInput();
                input.roll = rolls;
            }
            rolls = false;
            if (hands.play.opening.seated()) {
                if (input.forward != 0 || input.strafe != 0 || input.jump) {
                    hands.play.opening.up();
                } else {
                    input.clear();
                }
            }
            air.tick(TICK_SECONDS); // the waves move with the bodies, tick for tick
            player.tick(world, input, TICK_SECONDS);
            for (Thing thing : things) {
                thing.body.tick(world, TICK_SECONDS);
                noticeRest(thing);
            }
            powers.tick(TICK_SECONDS);
            if (capture == null) {
                Part.PLAY.begins();
                hands.meet(life, world, seed);
                hands.play.tick(TICK_SECONDS);
                Part.SOUND.begins();
                sound.tick(world, player, air, TICK_SECONDS);
            }
            accumulator -= TICK_SECONDS;
            ticks++;
        }
        if (ticks == MAX_TICKS_PER_FRAME) {
            accumulator = 0;
        }
        Part.CAMERA.begins();
        air.frame(accumulator / TICK_SECONDS);
        if (flythrough != null) {
            boolean finished = flythrough.update(this, dt, loaded() && life.ready());
            if (finished) {
                Gdx.app.exit();
            }
        }
        updateCamera(accumulator / TICK_SECONDS, dt);
        placeThings(accumulator / TICK_SECONDS);
        Part.SOUND.begins();
        sound.listen(life, camera.position.x, camera.position.y, camera.position.z);
        Part.LIFE.begins();
        if (capture == null && (flythrough == null || flythrough.peopled)) {
            float a = accumulator / TICK_SECONDS;
            life.frame(world, camera.position, renderer.movingModels(), air.drawTime(), air.age(), dt, player.lerpX(a), player.lerpY(a), player.lerpZ(a), a);
            below.at(player.x, player.y, player.z, Math.hypot(Math.hypot(player.vx, player.vz), player.vy));
            below.frame(world, camera.position, life.stage(), renderer.movingModels(), air.drawTime());
            hands.play.pit().frame(camera.position.x, camera.position.y, camera.position.z, life.stage(), renderer.movingModels(), a, hands.play.glare());
        } else if (capture == null) {
            life.stage().clear();
        }
        Part.HANDS.begins();
        if (capture == null && (flythrough == null || flythrough.peopled)) {
            hands.play.look(aimFrom.x, aimFrom.y, aimFrom.z, camera.direction.x, camera.direction.y, camera.direction.z);
            float fade = behind ? rig.fade : 0;
            if (behind && hands.play.opening.view() < 1) {
                fade = Math.max(fade, MathUtils.clamp(1.25f - camera.position.dst(eye) / 1.6f, 0, 1));
            }
            hands.show(life.stage(), camera, air.drawTime(), eye, player, accumulator / TICK_SECONDS, dt, thirdPerson && !reads || outside, fade);
            hands.view.worldBook(life.stage(), camera, accumulator / TICK_SECONDS, real);
        }
        target = capture != null ? null : BlockRaycast.cast(world, eye.x, eye.y, eye.z, aim.x, aim.y, aim.z, REACH);
        powers.hold(eye.x, eye.y, eye.z, camera.direction.x, camera.direction.y, camera.direction.z);
        Powers.Power scripted = clip != null ? clip.takeUse() : flythrough != null ? flythrough.use() : null;
        if (scripted != null && !powers.use(scripted, eye.x, eye.y, eye.z, aim.x, aim.y, aim.z, player.y)) {
            Gdx.app.log("Clip", scripted + " found nothing");
        }
        if (!typing && !hands.play.worldBook.isOpen()) {
            handleBlockInteraction(dt);
        }
        Part.SOUND.begins();
        hands.play.burning((flare, which, x, y, z) -> sound.burns(flare ? com.example.abyss.sound.Sound.FLARE : com.example.abyss.sound.Sound.TORCH, which, x, y, z));
        sound.deafen(hands.play.dulled());
        hands.play.goesOn(sound::burns);
        sound.still(hands.play.still(), player.x, player.y, player.z);
        sound.passes(powers.debris());
        sound.hush(hands.play.pit().dread(camera.position.x, camera.position.y, camera.position.z));
        sound.frame(air, camera.direction.x, camera.direction.y, camera.direction.z, camera.up.x, camera.up.y, camera.up.z, cameraInSea(), dt);
        Part.EDITS.begins();
        if (capture == null) {
            faceModels(dt);
            waterFlow.update(dt);
            regrowth.update(air.age());
            // A boulder in the air is in no block: the save waits until it is put down.
            if (saver != null && saver.isDue(dt, edits) && powers.carried().isEmpty()) {
                save();
            }
        }
        tickScope.end();

        streamScope.begin();
        Part.STREAM_NEAR.begins();
        // Behind a door that leads somewhere else, the world stays loaded round the door; and near one, what is behind it is there already.
        var ways = capture == null ? hands.play.ways : null;
        double[] middle = ways == null ? new double[]{player.x, player.y, player.z} : ways.middle();
        int[] also = ways == null ? null : ways.also();
        streamer.also(also);
        lodStreamer.layout().also(also);
        streamer.update((float) middle[0], (float) middle[1], (float) middle[2], player.vx, player.vy, player.vz,
                course.from(player));
        if (clip != null) {
            streamer.awaitChanges();
        }
        Part.STREAM_FAR.begins();
        lodStreamer.update((float) middle[0], (float) middle[1], (float) middle[2], player.vx, player.vy, player.vz,
                radiusH, radiusV);
        streamScope.end();

        uploadScope.begin();
        renderer.uploadPending();
        uploadScope.end();

        if (capture != null) {
            captureStep(dt);
            return;
        }

        renderScope.begin();
        Part.OTHER.begins();
        applyAir();
        atmosphere.risers = renderer.swarms.light();
        atmosphere.update(air.now(), camera.position.x, camera.position.y, camera.position.z, reachBlocks(), cameraInSea(), cameraWater.surface, cameraInCloud());
        Part.LIGHTS.begins();
        lights.begin();
        hands.play.lights(lights, accumulator / TICK_SECONDS);
        hands.play.darkness(atmosphere.dark, accumulator / TICK_SECONDS);
        atmosphere.glasses = hands.play.glass(atmosphere.glass, accumulator / TICK_SECONDS);
        below.lights(lights);
        hands.play.pit().lights(lights);
        life.lights(world, lights);
        life.sparks(lights, camera.position);
        atmosphere.lamps.update(camera.position.x, camera.position.y, camera.position.z);
        if (hands.play.ways != null && hands.play.ways.passed()) {
            arrives();
        }
        Part.OTHER.begins();
        // GPU time from the shadow pass to the end of post-processing.
        gpuTimer.begin();
        renderer.renderShadows(camera, atmosphere, lodStreamer.layout());
        sceneTarget.begin(Gdx.graphics.getBackBufferWidth(), Gdx.graphics.getBackBufferHeight(),
                atmosphere.fogColor.r, atmosphere.fogColor.g, atmosphere.fogColor.b);
        Part.SKY.begins();
        sky.render(camera, atmosphere);
        renderer.render(camera, atmosphere, lodStreamer.layout(), lodStreamer.isEnabled());
        drawTargetOutline();
        hands.through(shapes, camera);
        sceneTarget.end(atmosphere);
        gpuTimer.end();
        renderScope.end();

        if (clip != null) {
            if (clip.recording() && clip.reads()) {
                BookScenes.film(hands, clip.frame());
            }
            if (clip.recording() && clip.feels()) {
                drawHud();
            }
            Gdx.gl.glFinish();
            if (clip.recording() && clip.save(Gdx.graphics.getBackBufferWidth(), Gdx.graphics.getBackBufferHeight())) {
                Gdx.app.exit();
            }
            return; // no HUD in the film
        }

        hudScope.begin();
        Part.HUD.begins();
        if (showDebug) {
            if (--framesToDebugText <= 0) { // formatting it costs more than the rest of the HUD
                debugText = debugLines();
                framesToDebugText = Math.max(1, Gdx.graphics.getFramesPerSecond() / DEBUG_TEXT_HZ);
            }
            overlay.render(debugText, profiler);
        }
        drawHud();
        hudScope.end();
        if (flythrough != null) {
            flythrough.drew(renderer.stats());
        }
        Part.SWAP.begins();
    }

    /** Whether all of the terrain in reach is there and on the graphics card. */
    boolean loaded() {
        return streamer.isSettled() && lodStreamer.isSettled() && !renderer.hasPendingUploads();
    }

    /** Whether what is round the player can be seen: two chunks to each side, one over and one under them. */
    boolean built() {
        int cx = Math.floorDiv((int) Math.floor(player.x), WorldConstants.CHUNK_SIZE);
        int cy = Math.floorDiv((int) Math.floor(player.y), WorldConstants.CHUNK_SIZE);
        int cz = Math.floorDiv((int) Math.floor(player.z), WorldConstants.CHUNK_SIZE);
        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 2; z++) {
                for (int y = -1; y <= 1; y++) {
                    long pos = com.example.abyss.world.chunk.ChunkPos.pack(cx + x, cy + y, cz + z);
                    if (!streamer.isMeshedInRange(pos) || renderer.uploads(pos)) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    /**
     * They have gone through a door that leads somewhere else. What burns there is worked out before they see it, or for as long as nobody notices, and not
     * lit a few frames later.
     */
    private void arrives() {
        long until = System.nanoTime() + ARRIVES;
        while (!lights.settled() && System.nanoTime() < until) {
            Thread.yield();
            atmosphere.lamps.update(camera.position.x, camera.position.y, camera.position.z);
        }
    }

    /** Hands the world's time to the sea (the world renderer reads it from {@code air} itself). */
    private void applyAir() {
        ocean.setTime(air.drawTime());
        air.wind(camera.position.x, camera.position.y, camera.position.z, wind);
    }

    /**
     * Swap recording's frame: draws the scene at this frame's camera before and after the
     * frame's streaming, uploads and fade progress, and lets {@link SwapRecorder} compare them.
     */
    private void swapStep(float dt) {
        boolean loaded = streamer.isSettled() && lodStreamer.isSettled() && !renderer.hasPendingUploads();
        boolean recording = swaps.place(player, loaded, dt);
        if (swaps.finished()) {
            swaps.write();
            Gdx.app.exit();
            return;
        }
        updateCamera(0, dt);
        if (recording) {
            drawSwapFrame();
            swaps.readBefore();
        }
        streamer.update((float) player.x, (float) player.y, (float) player.z);
        lodStreamer.update((float) player.x, (float) player.y, (float) player.z, radiusH, radiusV);
        renderer.setClock(swaps.clock());
        renderer.uploadPending();
        if (recording) {
            drawSwapFrame();
            swaps.readAfter(renderer.frameEvents());
            swaps.arrivals.addAll(renderer.arrivals);
        }
        renderer.arrivals.clear();
        if (!recording) {
            try {
                Thread.sleep(2);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }

    /** The frame of a {@link DistantCapture}: streams until the picture is complete, then takes it. */
    private void distantStep(float dt) {
        int radius = distant.renderDistance(WorldConstants.DEFAULT_RENDER_RADIUS_H);
        if (radiusH != radius) {
            setRenderDistance(radius);
        }
        distant.placePlayer(player);
        updateCamera(0, dt);
        streamer.update((float) player.x, (float) player.y, (float) player.z);
        lodStreamer.update((float) player.x, (float) player.y, (float) player.z, radiusH, radiusV);
        renderer.uploadPending();
        boolean loaded = streamer.isSettled() && lodStreamer.isSettled() && !renderer.hasPendingUploads();
        if (!distant.shouldCapture(dt, loaded)) {
            try {
                Thread.sleep(2);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            return;
        }
        drawSwapFrame();
        Pixmap frame = ViewCapture.readFrame(Gdx.graphics.getBackBufferWidth(), Gdx.graphics.getBackBufferHeight());
        boolean finished = distant.save(frame);
        frame.dispose();
        if (finished) {
            Gdx.app.exit();
        }
    }

    private void drawSwapFrame() {
        air.setTime(10f); // water and plants hold still, so only swaps change the picture
        applyAir();
        atmosphere.update(air.now(), camera.position.x, camera.position.y, camera.position.z, reachBlocks(), cameraInSea(), cameraWater.surface, cameraInCloud());
        renderer.renderShadows(camera, atmosphere, lodStreamer.layout());
        sceneTarget.begin(Gdx.graphics.getBackBufferWidth(), Gdx.graphics.getBackBufferHeight(),
                atmosphere.fogColor.r, atmosphere.fogColor.g, atmosphere.fogColor.b);
        sky.render(camera, atmosphere);
        renderer.render(camera, atmosphere, lodStreamer.layout(), lodStreamer.isEnabled());
        sceneTarget.end(atmosphere);
        Gdx.gl.glFinish();
    }

    /**
     * Capture mode's frame: streams without drawing until the view has finished loading, then
     * draws it once and saves it. Drawing only the finished frame keeps software rendering
     * (a server with no GPU) from spending minutes on frames nobody sees.
     */
    private void captureStep(float dt) {
        boolean loaded = streamer.isSettled() && lodStreamer.isSettled() && !renderer.hasPendingUploads() && life.ready()
                & hands.play.peek(player.x, player.y, player.z);
        below.at(player.x, player.y, player.z, 0);
        loaded &= below.ready();
        capture.view().hold(air.day, hour);
        ViewCapture.View meets = capture.meets();
        if (meets != null && life.ready() && (!capture.gone() || loaded)) {
            if (townScenes == null) {
                hands.arrive(life, world, seed);
                townScenes = new TownScenes(world, air, player, hands.play, powers, life);
                baseScenes = new BaseScenes(player, hands.play);
                wildScenes = new WildScenes(world, air, player, hands.play, sound.noises());
                lampScenes = new LampScenes(world, air, player, hands.play);
                keeperScenes = new KeeperScenes(world, air, player, hands.play);
                handyScenes = new HandyScenes(world, air, player, hands.play);
                grownScenes = new GrownScenes(world, air, player, hands.play, powers);
                graveScenes = new GraveScenes(world, air, player, hands.play, regrowth);
                aroundScenes = new AroundScenes(world, air, player, hands.play);
                deepScenes = new DeepScenes(world, air, player, hands.play, sound.noises());
            }
            scenes = meets.name().startsWith("base-") ? baseScenes : DeepScenes.has(meets.name()) ? deepScenes : meets.name().startsWith("wild-") ? wildScenes : LampScenes.has(meets.name()) ? lampScenes : KeeperScenes.has(meets.name()) ? keeperScenes : HandyScenes.has(meets.name()) ? handyScenes : GrownScenes.has(meets.name()) ? grownScenes : GraveScenes.has(meets.name()) ? graveScenes : AroundScenes.has(meets.name()) ? aroundScenes : townScenes;
            capture.put(capture.gone() ? scenes.play(meets) : scenes.approach(meets));
            loaded = false;
        }
        if (!capture.shouldCapture(meets != null && !life.ready() ? 0 : dt, loaded && meets == null)) {
            try {
                Thread.sleep(2); // leave the CPU to the workers
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            return;
        }
        int width = Gdx.graphics.getBackBufferWidth();
        int height = Gdx.graphics.getBackBufferHeight();
        float now = air.time();
        double age = air.age();
        // The same waves, water and plants in every run, so pictures can be compared.
        air.setTime(SeaScenes.timed(capture.view().name()) ? capture.time() : 10f);
        applyAir();
        atmosphere.risers = renderer.swarms.light();
        atmosphere.update(air.now(), camera.position.x, camera.position.y, camera.position.z, reachBlocks(), cameraInSea(), cameraWater.surface, cameraInCloud());
        renderer.models().clear();
        boolean stepsBack = capture.behind() || capture.scene() != null && (capture.scene().endsWith("-behind") || capture.scene().endsWith("-before")); // once all are in their places
        life.stage().watch(stepsBack ? com.example.abyss.life.Stage.ALL : renderer.sight(camera));
        life.lantern(capture.lantern() ? 48 : 0);
        if (capture.words()) {
            hands.play.look(eye.x, eye.y, eye.z, camera.direction.x, camera.direction.y, camera.direction.z);
            hands.view.settle();
            double[] films = scenes.films();
            if (films != null) {
                player.teleport(films[0], films[1], films[2]);
                player.yaw = (float) films[3];
                player.pitch = (float) films[4];
            } else if (scenes.behind()) {
                standBehind();
            }
            scenes.again();
            life.frame(world, camera.position, renderer.movingModels(), now, age, 0, player.x, player.y, player.z, 1);
        } else {
            life.frame(world, camera.position, renderer.movingModels(), capture.time(), capture.time(), 0, player.x, player.y, player.z);
        }
        below.frame(world, camera.position, life.stage(), renderer.movingModels(), capture.time());
        hands.play.pit().frame(camera.position.x, camera.position.y, camera.position.z, life.stage(), renderer.movingModels(), 1, hands.play.glare());
        float[] model = capture.model();
        if (model != null) {
            renderer.models().add(new ModelRenderer.Instance(Models.mushroomWalker(), model[0], model[1], model[2], model[3]));
        }
        String scene = capture.scene();
        if (capture.words()) {
            hands.show(life.stage(), camera, 10, eye, player, 1, 0, scenes.behind(), 0);
            if (hands.play.worldBook.isOpen()) {
                hands.view.worldBook(life.stage(), camera, 1, 0);
            }
        } else if (capture.behind()) {
            hands.play.close();
            hands.play.own.hand = null;
            hands.view.settle();
            standBehind();
            hands.show(life.stage(), camera, 10, eye, player, 1, 0, true, rig.fade);
        } else if (scene == null) {
            hands.view.world(life.stage(), camera.position, 10);
        } else {
            hands.scene(scene);
            hands.view.settle();
            boolean before = scene.endsWith("-before"); // face to face with them
            boolean outside = scene.endsWith("-behind") || before; // the bag or the book again, seen in third person
            if (outside) {
                standBehind();
            }
            if (before) {
                double yaw = Math.toRadians(player.yaw);
                camera.position.set((float) (player.x + 1.9 * Math.cos(yaw) - 0.8 * Math.sin(yaw)), (float) player.y + 1.6f, (float) (player.z + 1.9 * Math.sin(yaw) + 0.8 * Math.cos(yaw)));
                camera.yawDegrees = (float) Math.toDegrees(Math.atan2(player.z - camera.position.z, player.x - camera.position.x));
                camera.pitchDegrees = -14;
                camera.update();
            }
            hands.show(life.stage(), camera, 10, eye, player, 1, 0, outside, outside && !before ? rig.fade : 0);
        }
        lights.begin();
        lights.begin(); // twice: a light is only gone a frame after it was last said, and the one before was another picture
        atmosphere.glasses = 0;
        if (capture.lantern()) {
            lights.moving(camera.position.x, camera.position.y - 0.6, camera.position.z, 1.05f, 0.7f, 0.36f, 22, player);
        }
        if (capture.words() || scene != null) {
            hands.play.lights(lights, 1);
            hands.play.darkness(atmosphere.dark, 1);
            hands.play.settleGlass();
            atmosphere.glasses = hands.play.glass(atmosphere.glass, 1);
        }
        below.lights(lights);
        hands.play.pit().lights(lights);
        life.lights(world, lights);
        life.sparks(lights, camera.position);
        atmosphere.lamps.update(camera.position.x, camera.position.y, camera.position.z);
        for (int waited = 0; !lights.settled() && waited < 4000; waited++) { // a picture has all of it at once
            Thread.onSpinWait();
            java.util.concurrent.locks.LockSupport.parkNanos(1_000_000);
            atmosphere.lamps.update(camera.position.x, camera.position.y, camera.position.z);
        }
        float[] feet = capture.figure();
        if (feet != null) {
            hands.view.stand(life.stage(), camera.position, feet[0], feet[1], feet[2], (float) Math.toRadians(camera.yawDegrees), 10);
        }
        renderer.renderShadows(camera, atmosphere, lodStreamer.layout());
        sceneTarget.begin(width, height, atmosphere.fogColor.r, atmosphere.fogColor.g, atmosphere.fogColor.b);
        sky.render(camera, atmosphere);
        renderer.render(camera, atmosphere, lodStreamer.layout(), lodStreamer.isEnabled());
        if (capture.words() || scene != null) {
            hands.through(shapes, camera);
        }
        sceneTarget.end(atmosphere);
        if (capture.words() && scenes.films() == null || scene != null && (hands.play.isOpen() || scene.startsWith("cold-") || scene.equals("mend-splint")) && !scene.equals("book-behind")) { // who reads is seen there, not what
            drawHud();
            air.setTime(now);
        }
        Gdx.gl.glFinish();
        Pixmap frame = ViewCapture.readFrame(width, height);
        boolean finished;
        try {
            finished = capture.save(frame, renderer.stats());
        } finally {
            frame.dispose();
        }
        if (finished) {
            Gdx.app.exit();
        }
    }

    /** Puts a picture's camera behind the player, as in third person. */
    private void standBehind() {
        rig.reset();
        rig.update(world, player, 1, 0);
        camera.position.set((float) rig.x, (float) rig.y, (float) rig.z);
        camera.fovYDegrees = rig.fov;
        camera.update();
    }

    /** Whether the camera is in the sea or in still water (not a waterfall's thin sheet). */
    private boolean cameraInSea() {
        // The same surface swimming uses: in Oceania it is the moving one, waves and all.
        return Swimming.find(world, air, camera.position.x, camera.position.y,
                camera.position.z, 0.0, cameraWater) && camera.position.y < cameraWater.surface;
    }

    private final Swimming.Water cameraWater = new Swimming.Water();

    private boolean cameraInCloud() {
        return world.getBlock((int) Math.floor(camera.position.x), (int) Math.floor(camera.position.y),
                (int) Math.floor(camera.position.z)) == VoxelType.CLOUD.id();
    }

    /**
     * Puts the camera at the player's eyes between the last tick and this one. First person, it
     * bobs with their stride; third person, it stands behind them ({@link CameraRig}). Then
     * works out what they aim at.
     */
    private final double[] laidEyes = new double[3];

    private void updateCamera(float alpha, float dt) {
        eye.set((float) player.lerpX(alpha),
                (float) (player.lerpY(alpha) + player.eyes(alpha)
                        + MathUtils.lerp(player.prevStepOffset, player.stepOffset, alpha)),
                (float) player.lerpZ(alpha));
        com.example.abyss.play.Opening opening = hands.play.opening;
        if (opening.seat() > 0) {
            eye.add((float) opening.seatX(), (float) opening.seatY(), (float) opening.seatZ());
        }
        if (hands.play.laid() > 0) {
            hands.play.laidEyes(laidEyes);
            eye.add((float) laidEyes[0], (float) laidEyes[1], (float) laidEyes[2]);
        }
        if (opening.sat() && thirdPerson) {
            setThirdPerson(false); // somebody new, seen through their own eyes
        }
        if (opening.rose() && capture == null) {
            setThirdPerson(true);
        }
        if (hands.play.outside() != outside) {
            outside = !outside;
            if (outside && !thirdPerson) {
                rig.reset();
            }
            player.setTurnsWithMoves(thirdPerson && !reads || outside);
        }
        if (hands.play.reads() != reads) {
            // A book is read through one's own eyes, wherever the camera was.
            reads = !reads;
            if (thirdPerson) {
                rig.reset();
                player.setTurnsWithMoves(!reads);
            }
        }
        behind = (thirdPerson && !reads || outside) && capture == null && swaps == null && (clip == null || clip.behind());
        camera.fovYDegrees = Camera.FOV;
        camera.yawDegrees = player.yaw;
        camera.pitchDegrees = player.pitch;
        float yaw = player.yaw * MathUtils.degreesToRadians;
        if (clip != null && !behind && !clip.firstPerson()) {
            boolean airborne = !player.onGround && player.submerged < 0.25f;
            double feet = followHeight.update(player.lerpY(alpha), airborne, player.flying || player.noclip, dt);
            clip.placeCamera(new Vector3(eye.x, (float) (feet + Player.EYE_HEIGHT + (hands.play.laid() > 0 ? laidEyes[1] : 0)), eye.z), camera);
        } else if (behind) {
            rig.aims(hands.play.aims());
            rig.update(world, player, alpha, dt);
            camera.position.set((float) rig.x, (float) rig.y, (float) rig.z);
            camera.fovYDegrees = rig.fov;
            if (opening.view() < 1) { // they have just stood up: out of their own eyes, and back
                camera.position.lerp(eye, 1 - opening.view());
                camera.fovYDegrees = MathUtils.lerp(Camera.FOV, rig.fov, opening.view());
            }
        } else if (headBob && capture == null && swaps == null) {
            // Sideways is to the right of the view, level with the ground.
            float side = player.bobSide(alpha);
            camera.position.set(eye.x - MathUtils.sin(yaw) * side, eye.y + player.bobUp(alpha),
                    eye.z + MathUtils.cos(yaw) * side);
        } else {
            camera.position.set(eye);
        }
        if (!behind) {
            camera.pitchDegrees -= opening.jolt();
            if (headBob) {
                camera.pitchDegrees += hands.play.arts.jolts();
            }
            if (clip == null || clip.firstPerson()) {
                camera.position.y -= hands.play.crashDips(alpha);
                camera.pitchDegrees -= headBob ? hands.play.crashNods(alpha) : 0;
            }
            float rolled = capture == null && clip == null ? player.rolled(alpha) : -1;
            if (rolled >= 0) {
                // Head down and over: as much of it as an eye can take.
                float over = MathUtils.sin(MathUtils.PI * Math.min(1, rolled));
                camera.position.y -= ROLL_DIPS * over;
                camera.pitchDegrees -= (headBob ? ROLL_NODS : 0) * over;
            }
        }
        boolean watched = clip != null && clip.fromOutside(); // the camera isn't their head
        float twists = capture == null && !behind && !watched ? hands.play.twists() : 0;
        if (Math.abs(twists) > 0.01f) {
            float a = camera.yawDegrees * MathUtils.degreesToRadians;
            camera.position.x -= MathUtils.sin(a) * 0.09f * twists;
            camera.position.z += MathUtils.cos(a) * 0.09f * twists;
            camera.yawDegrees += 3.2f * twists;
            camera.pitchDegrees -= 1.2f * Math.abs(twists);
        }
        float sways = capture == null && !behind ? hands.play.sways() : 0;
        if (sways > 0) {
            float t = air.drawTime();
            camera.yawDegrees += sways * (3.4f * MathUtils.sin(t * 0.9f) + 1.6f * MathUtils.sin(t * 1.7f + 1));
            camera.pitchDegrees += sways * (2.2f * MathUtils.sin(t * 1.23f + 2) + MathUtils.sin(t * 2.1f));
        }
        camera.fovYDegrees *= settings.get(Level.WIDE) / Level.WIDE.usual;
        camera.far = Math.max(reachBlocks(), radiusH * Chunk.SIZE) * 1.3f;
        camera.update();
        if (behind) {
            rig.aim(world, eye, camera.direction, Powers.FAR, aimFrom, aim);
            player.aimAt(aim.x, aim.y, aim.z);
        } else {
            aimFrom.set(eye);
            aim.set(camera.direction);
            player.aimAhead();
        }
    }

    /** How far terrain is drawn: the end of distant terrain, or the normal range without it. */
    private float reachBlocks() {
        if (lodStreamer.isEnabled()) {
            return lodStreamer.layout().reachBlocks();
        }
        return radiusH * (float) Chunk.SIZE;
    }

    private void handleFrameInput() {
        boolean captured = Gdx.input.isCursorCatched();
        if (hands.play.worldBook.takes()) {
            if (hands.play.worldBook.isOpen()) {
                hands.turns();
            }
            pointer();
            return;
        }
        boolean open = hands.play.isOpen();
        if (open) {
            if (Gdx.input.isKeyJustPressed(Input.Keys.ESCAPE)) {
                hands.play.close();
            }
        } else if (!captured && !hands.play.choosing() && Gdx.input.isButtonJustPressed(Input.Buttons.LEFT)) {
            Gdx.input.setCursorCatched(true);
            hands.play.spend();
        } else if (captured && Gdx.input.isKeyJustPressed(Input.Keys.ESCAPE) && hands.play.unbuild()) {
            return; // it was meant for that
        } else if (Gdx.input.isKeyJustPressed(Input.Keys.ESCAPE)) {
            if (hands.play.opening.dark() < 1) { // before that there is nothing to be seen
                hands.play.worldBook.opens();
            }
            pointer();
            return;
        } else if (captured && unmoved > 0) {
            unmoved--;
        } else if (captured) {
            float turns = MOUSE_SENSITIVITY * settings.get(Level.MOUSE) * (behind ? 1 - SLOWED * rig.aimed() : 1);
            player.yaw += Gdx.input.getDeltaX() * turns;
            player.pitch = MathUtils.clamp(player.pitch - Gdx.input.getDeltaY() * turns, -89.5f, 89.5f);
        }
        if (Gdx.input.isCursorCatched() || open || hands.play.choosing()) {
            hands.keys(eye, aim);
        }
        pointer();
        if (keys().spare(Input.Keys.F3)) {
            showDebug = !showDebug;
        }
        if (keys().spare(Input.Keys.F4)) {
            sceneTarget.setSmooth(!sceneTarget.isSmooth());
        }
        if (keys().pressed(Action.BEHIND)) {
            setThirdPerson(!thirdPerson);
        }
        if ((Gdx.input.isCursorCatched() || pointing)
                && (keys().rollsTwice() ? keys().pressed(Action.JUMP) && spaceTap.press(System.nanoTime() * 1e-9) : keys().pressed(Action.ROLL))) {
            rolls = true;
        }
        if (keys().spare(Input.Keys.N)) {
            player.noclip = !player.noclip;
        }
        if (keys().spare(Input.Keys.L)) {
            lodStreamer.setEnabled(!lodStreamer.isEnabled());
        }
        if (keys().spare(Input.Keys.C)) {
            renderer.setCaveCulling(!renderer.isCaveCulling());
        }
        if (keys().spare(Input.Keys.K)) {
            renderer.setShadows(!renderer.isShadows());
        }
        if (keys().spare(Input.Keys.B)) {
            sceneTarget.setBloom(!sceneTarget.isBloom());
        }
        if (keys().spare(Input.Keys.P)) {
            renderer.setPlants(!renderer.isPlants());
        }
        if (keys().spare(Input.Keys.M)) {
            placeModel();
        }
        if (keys().spare(Input.Keys.V)) {
            vsync = !vsync;
            Gdx.graphics.setVSync(vsync);
        }
        if (keys().spare(Input.Keys.RIGHT_BRACKET)) {
            changeRenderDistance(1);
        }
        if (keys().spare(Input.Keys.LEFT_BRACKET)) {
            changeRenderDistance(-1);
        }
        if (keys().spare(Input.Keys.PAGE_DOWN)) {
            player.teleport(player.x, player.y - 256, player.z);
            player.flying = true;
        }
        if (keys().spare(Input.Keys.PAGE_UP)) {
            player.teleport(player.x, player.y + 256, player.z);
            player.flying = true;
        }
        if (keys().spare(Input.Keys.HOME)) {
            toSpawn();
        }
        for (int i = 0; i < hotbar.length; i++) {
            if (Gdx.input.isKeyJustPressed(Input.Keys.NUM_1 + i)) {
                hotbarIndex = i;
            }
        }
    }

    /** With something open the mouse is a pointer on it, and the view stays as it is; closed again, it turns the view. */
    private void pointer() {
        boolean choosing = hands.play.choosing();
        boolean open = hands.play.isOpen() || choosing;
        if (open != pointing) {
            pointing = open;
            Gdx.input.setCursorCatched(!open);
            if (open) {
                Gdx.input.setCursorPosition(Gdx.graphics.getWidth() / 2, Gdx.graphics.getHeight() / 2);
            }
        }
        if (open && !choosing && !hands.play.worldBook.isOpen()) {
            hands.point();
        }
    }

    /** The settings were changed while the world is open: what shows at once does. */
    private void takesUp() {
        sceneTarget.setSmooth(settings.on(Switch.SMOOTH));
        sceneTarget.setBloom(settings.on(Switch.GLOW));
        renderer.setShadows(settings.on(Switch.SHADOWS));
        renderer.setPlants(settings.on(Switch.PLANTS));
        if (vsync != settings.on(Switch.WAITS)) {
            vsync = !vsync;
            Gdx.graphics.setVSync(vsync);
        }
        int far = Math.round(settings.get(Level.FAR));
        if (far != radiusH) {
            setRenderDistance(far);
        }
    }

    private void changeRenderDistance(int delta) {
        setRenderDistance(radiusH + delta);
    }

    // For the console's commands (GameCommands) and the benchmark.

    Player player() {
        return player;
    }

    World world() {
        return world;
    }

    ChunkStreamer streamer() {
        return streamer;
    }

    WorldRenderer renderer() {
        return renderer;
    }

    com.example.abyss.life.Life life() {
        return life;
    }

    Air air() {
        return air;
    }

    /** Saves now. False if this run keeps no save. */
    boolean save() {
        if (saver != null) {
            powers.putBack();
            List<SaveFile.Lying> lying = new ArrayList<>();
            for (Thing t : things) {
                lying.add(new SaveFile.Lying(t.body.x, t.body.y, t.body.z, t.model.yaw, t.lies ? t.since : air.age()));
            }
            saver.save(seed, air, player, waterFlow, edits, lying, powers, hands.keep());
        }
        return saver != null;
    }

    boolean isThirdPerson() {
        return thirdPerson;
    }

    /** The mouse wheel: further back from the player, out of their own eyes first, or nearer and into them. */
    private void zoom(int notches) {
        if (thirdPerson) {
            if (!rig.zoom(notches)) {
                setThirdPerson(false);
            }
        } else if (notches > 0 && !reads) {
            setThirdPerson(true);
            rig.near();
        }
    }

    void setDebug(boolean on) {
        showDebug = on;
    }

    void setThirdPerson(boolean on) {
        if (on && !thirdPerson) {
            rig.reset();
        }
        thirdPerson = on;
        hands.play.opening.third = on;
        player.setTurnsWithMoves(on && !reads);
    }

    boolean isHeadBob() {
        return headBob;
    }

    void setHeadBob(boolean on) {
        headBob = on;
    }

    /** Where everybody begins: in the delvers' house. */
    void toSpawn() {
        double[] at = com.example.abyss.world.gen.island.TownMap.of(seed).start();
        if (at == null) {
            player.teleport(SPAWN_X, SPAWN_Y, SPAWN_Z);
            return;
        }
        player.teleport(at[0], at[1] + 0.05, at[2]);
        player.yaw = (float) Math.toDegrees(at[3]);
        player.pitch = -6;
        player.flying = false;
    }

    int renderDistance() {
        return radiusH;
    }

    Soundscape sound() {
        return sound;
    }

    PlayMode hands() {
        return hands;
    }

    Powers.Power power() {
        return power;
    }

    void setPower(Powers.Power power) {
        powers.putBack();
        this.power = power;
    }

    VoxelType hand() {
        return hotbar[hotbarIndex];
    }

    void setHand(VoxelType block) {
        hotbar[hotbarIndex] = block;
    }

    void setRenderDistance(int chunks) {
        radiusH = MathUtils.clamp(chunks, WorldConstants.MIN_RENDER_RADIUS, WorldConstants.MAX_RENDER_RADIUS);
        radiusV = radiusV(radiusH);
        streamer.setRenderRadius(radiusH, radiusV);
    }

    private static int radiusV(int radiusH) {
        return MathUtils.clamp(Math.round(radiusH * 0.6f), WorldConstants.MIN_RENDER_RADIUS, WorldConstants.MAX_RENDER_RADIUS);
    }

    private void readMovementInput() {
        input.clear();
        if (!Gdx.input.isCursorCatched() && !pointing) {
            return;
        }
        if (keys().down(Action.AHEAD)) {
            input.forward += 1;
        }
        if (keys().down(Action.BACK)) {
            input.forward -= 1;
        }
        if (keys().down(Action.RIGHT)) {
            input.strafe += 1;
        }
        if (keys().down(Action.LEFT)) {
            input.strafe -= 1;
        }
        input.jump = keys().down(Action.JUMP);
        input.descend = keys().down(Action.DOWN);
        input.sprint = keys().down(Action.RUN);
    }

    /**
     * Puts a mushroom walker ({@link Models#mushroomWalker}) on the ground four blocks in front
     * of the player, facing them. Shows what models built from small cubes look like. It has a
     * body as wide as the model's narrower side and as tall as the model, so it falls when there
     * is nothing under it; besides that only {@link #faceModels} moves it.
     */
    private void placeModel() {
        double yaw = Math.toRadians(player.yaw);
        double x = player.x + Math.cos(yaw) * 4;
        double z = player.z + Math.sin(yaw) * 4;
        int bx = (int) Math.floor(x);
        int bz = (int) Math.floor(z);
        int y = (int) Math.floor(player.y) + 3;
        for (int k = 0; k < 12; k++, y--) {
            int below = world.getBlock(bx, y - 1, bz);
            if (below == World.UNLOADED || VoxelType.isSolid(below) || below == VoxelType.FINE.ordinal()) {
                break;
            }
        }
        addThing(x, y, z, player.yaw + 180f, air.age());
    }

    private void addThing(double x, double y, double z, float yaw, double since) {
        FineModel shape = Models.mushroomWalker();
        ModelRenderer.Instance model = new ModelRenderer.Instance(shape, x, y, z, yaw);
        double halfWidth = Math.min(shape.sizeX, shape.sizeZ) * FineBlocks.CUBE * 0.5;
        Body body = new Body(halfWidth, shape.sizeY * FineBlocks.CUBE, x, y, z);
        things.add(new Thing(model, body, since));
        renderer.models().add(model);
    }

    /** Tells growth when a thing comes to rest, so it closes round it, and when it moves again. */
    private void noticeRest(Thing t) {
        Body b = t.body;
        boolean still = Math.abs(b.x - t.x) + Math.abs(b.y - t.y) + Math.abs(b.z - t.z) < 0.02;
        if (t.lies && !still) {
            regrowth.takeUp(t.x, t.y, t.z, 2 * b.halfWidth, b.height);
            t.lies = false;
            t.since = air.age();
        } else if (!t.lies && still && b.onGround) {
            t.lies = true;
            regrowth.lay(b.x, b.y, b.z, 2 * b.halfWidth, b.height, t.since);
        }
        if (!t.lies) {
            t.x = b.x;
            t.y = b.y;
            t.z = b.z;
        }
    }

    /** Moves each model to where its body is, between the last tick and this one. */
    private void placeThings(float alpha) {
        for (Thing thing : things) {
            thing.model.x = thing.body.lerpX(alpha);
            thing.model.y = thing.body.lerpY(alpha);
            thing.model.z = thing.body.lerpZ(alpha);
        }
    }

    /** Turns every model put in the world slowly to face the player. */
    private void faceModels(float dt) {
        for (Thing thing : things) {
            if (thing.lies && air.age() - thing.since > WorldSaver.DAY) {
                continue; // growth is closing round it
            }
            ModelRenderer.Instance m = thing.model;
            float want = (float) Math.toDegrees(Math.atan2(player.z - m.z, player.x - m.x));
            float turn = ((want - m.yaw) % 360f + 540f) % 360f - 180f;
            m.yaw += turn * Math.min(1f, dt * 2.5f);
        }
    }

    private void handleBlockInteraction(float dt) {
        boolean captured = Gdx.input.isCursorCatched();
        if (hands.play.down()) {
            return;
        }
        if (pointing) {
            hands.mouse();
            return;
        }
        if (captured && power != null && keys().pressed(Action.STRIKE)) {
            usePower();
            return;
        }
        if (captured && !hands.blocks) {
            hands.buttons(eye, aim, dt, power == null);
            return;
        }
        if (!captured || target == null) {
            return;
        }
        if (keys().pressed(Action.STRIKE)) {
            if (world.setBlock(target.x(), target.y(), target.z(), VoxelType.AIR)) {
                sound.dug(target.blockId(), target.x(), target.y(), target.z());
                blockEdited(target.x(), target.y(), target.z());
                player.faceAim(Play.FACES);
                hands.play.broke(target.x(), target.y(), target.z());
            }
        } else if (keys().pressed(Action.USE)) {
            int px = target.x() + target.normalX();
            int py = target.y() + target.normalY();
            int pz = target.z() + target.normalZ();
            VoxelType block = hotbar[hotbarIndex];
            boolean blocksPlayer = block.isSolid() && player.intersectsBlock(px, py, pz) && !player.noclip;
            boolean blocksThing = false;
            for (Thing thing : things) {
                blocksThing |= block.isSolid() && thing.body.intersectsBlock(px, py, pz);
            }
            if (!blocksPlayer && !blocksThing) {
                if (world.setBlock(px, py, pz, block)) {
                    sound.placed(block.id(), px, py, pz);
                    blockEdited(px, py, pz);
                    player.faceAim(Play.FACES);
                }
            }
        }
    }

    /** Uses the power in the hand where the player looks. False if it found nothing to act on. */
    private boolean usePower() {
        boolean done = powers.use(power, eye.x, eye.y, eye.z, aim.x, aim.y, aim.z, player.y);
        if (done) {
            player.faceAim(Play.FACES);
        }
        if (done && power == Powers.Power.BLAST && target != null) {
            hands.play.blown(target.x() + 0.5, target.y() + 0.5, target.z() + 0.5, 5);
        }
        return done;
    }

    private void blockEdited(int x, int y, int z) {
        waterFlow.wake(x, y, z);
        regrowth.changed(x, y, z);
        hands.play.changed(x, y, z);
    }

    /** Whether the player or a model stands in a block, so nothing may grow there yet. */
    private boolean isOccupied(int x, int y, int z) {
        if (player.intersectsBlock(x, y, z)) {
            return true;
        }
        for (Thing thing : things) {
            if (thing.body.intersectsBlock(x, y, z)) {
                return true;
            }
        }
        return hands.play.occupies(x, y, z);
    }

    private void drawTargetOutline() {
        if (target == null || !hands.blocks && power == null) {
            return;
        }
        Gdx.gl.glEnable(GL20.GL_DEPTH_TEST);
        Gdx.gl.glDepthFunc(camera.depthFunc());
        Gdx.gl.glLineWidth(2f);
        shapes.setProjectionMatrix(camera.viewProjection);
        shapes.begin(ShapeRenderer.ShapeType.Line);
        shapes.setColor(0f, 0f, 0f, 1f);
        float grow = 0.004f;
        shapes.box(
                target.x() - camera.position.x - grow,
                target.y() - camera.position.y - grow,
                target.z() - camera.position.z + 1 + grow,
                1 + 2 * grow, 1 + 2 * grow, 1 + 2 * grow);
        shapes.end();
        Gdx.gl.glLineWidth(1f);
    }

    private void drawHud() {
        int width = Gdx.graphics.getWidth();
        int height = Gdx.graphics.getHeight();
        screenMatrix.setToOrtho2D(0, 0, width, height);
        Gdx.gl.glDisable(GL20.GL_DEPTH_TEST);
        Gdx.gl.glEnable(GL20.GL_BLEND);
        if (!hands.play.isOpen()) { // then the mouse points
            shapes.setProjectionMatrix(screenMatrix);
            shapes.begin(ShapeRenderer.ShapeType.Filled);
            shapes.setColor(1f, 1f, 1f, 0.85f);
            shapes.rect(width / 2f - 9, height / 2f - 1, 18, 2);
            shapes.rect(width / 2f - 1, height / 2f - 9, 2, 18);
            shapes.end();
        }

        BitmapFont font = hands.view.letters(width, height);
        float k = hands.view.times(width, height);
        batch.setProjectionMatrix(screenMatrix);
        batch.begin();
        String hand = "[" + (hotbarIndex + 1) + "] " + hotbar[hotbarIndex] + (player.flying || player.noclip ? "   (1-9)" : "   (1-9 / Alt+wheel)")
                + (power == null ? "" : "   left click " + (powers.carried().isEmpty() ? power.does : "puts it down"));
        if (hands.blocks) {
            font.draw(batch, hand + "   (H: hands)", width / 2f - 80 * k, 40 * k);
        } else if (power != null) {
            font.draw(batch, "left click " + (powers.carried().isEmpty() ? power.does : "puts it down"), width / 2f - 80 * k, 72 * k);
        }
        if (System.nanoTime() - flySpeedShownAt < FLY_SPEED_SHOWN_NANOS) {
            font.draw(batch, String.format("Fly speed %.0f blocks/s", player.flySpeed()), width / 2f - 80 * k, (hands.blocks ? 64 : 154) * k);
        }
        if (!Gdx.input.isCursorCatched() && !hands.play.isOpen() && capture == null && clip == null) {
            font.draw(batch, "Click to play", width / 2f - 40 * k, height / 2f + 40 * k);
        }
        if (!player.waitingForChunks) {
            waitingSince = System.nanoTime();
        } else if (System.nanoTime() - waitingSince > 300_000_000L) { // not for a hitch at high speed
            font.draw(batch, "Loading terrain...", width / 2f - 55 * k, height / 2f - 30 * k);
        }
        batch.end();
        hands.hud(shapes, batch, screenMatrix, camera, width, height);
        console.draw(batch, shapes, this.font, showDebug ? DebugOverlay.graphLeft(width) - 10 : width, 50 * k);
        if (stands) {
            Gdx.gl.glEnable(GL20.GL_BLEND);
            Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
            shapes.setProjectionMatrix(screenMatrix);
            shapes.begin(ShapeRenderer.ShapeType.Filled);
            hands.view.still(shapes, width, height);
            shapes.end();
        }
    }

    private List<String> debugLines() {
        StreamerStats s = streamer.stats();
        RenderStats r = renderer.stats();
        Runtime rt = Runtime.getRuntime();
        long gcCount = 0;
        long gcMs = 0;
        for (GarbageCollectorMXBean gc : ManagementFactory.getGarbageCollectorMXBeans()) {
            gcCount += Math.max(0, gc.getCollectionCount());
            gcMs += Math.max(0, gc.getCollectionTime());
        }
        List<String> lines = new ArrayList<>();
        lines.add(String.format("Abyss engine   FPS %d   frame %.2f ms avg / %.1f ms worst (1s)   vsync %s",
                profiler.fps(), profiler.frameAverageMs(), profiler.frameMaxMs(), vsync ? "on" : "off"));
        StringBuilder cpu = new StringBuilder("CPU ms (avg/worst):");
        for (FrameProfiler.Scope scope : profiler.scopes()) {
            cpu.append(String.format("  %s %.2f/%.1f", scope.name(), scope.averageMs(), scope.maxMs()));
        }
        lines.add(cpu.toString());
        lines.add(String.format("GPU frame (shadows, world, post) %.2f ms", gpuTimer.averageMs()));
        lines.add(String.format("Position %.1f %.1f %.1f   chunk %d %d %d   layer %s",
                player.x, player.y, player.z,
                Math.floorDiv((int) Math.floor(player.x), 32), Math.floorDiv((int) Math.floor(player.y), 32),
                Math.floorDiv((int) Math.floor(player.z), 32), atmosphere.layer));
        float t = air.time();
        lines.add(String.format("Breath %s %+.2f, eruption in %.0f s   wind at camera %.1f %.1f %.1f",
                Breath.stage(t).name().toLowerCase(java.util.Locale.ROOT), Breath.flow(t), Breath.untilEruption(t),
                wind[0], wind[1], wind[2]));
        lines.add(String.format("Player %s%s%s%s  velocity %.1f %.1f %.1f",
                thirdPerson ? "third person  " : "", player.flying ? "flying " : "", player.noclip ? "noclip " : "",
                player.onGround ? (player.riding() ? "on a floating log" : "on ground") : "airborne", player.vx, player.vy, player.vz));
        lines.add(String.format("Chunks wanted %d  loaded %d  meshed %d   in flight: gen %d mesh %d   mesh backlog %d",
                s.wantedChunks(), s.loadedChunks(), s.meshedChunks(), s.genInFlight(), s.meshInFlight(), s.meshBacklog()));
        lines.add(String.format("Workers %d (busy %d, queued %d)   gen %.2f ms/chunk  mesh %.2f ms/chunk   totals %d / %d",
                jobs.threadCount(), jobs.busyCount(), jobs.queuedCount(), s.avgGenMs(), s.avgMeshMs(),
                s.totalGenerated(), s.totalMeshed()));
        lines.add(String.format("GPU chunks %d  %.1f MB   drawn %d of %d walked   draw calls %d   quads %,d",
                r.gpuChunks(), r.gpuBytes() / 1048576.0, r.drawnChunks(), r.visitedChunks(), r.drawCalls(), r.drawnQuads()));
        lines.add(String.format("Uploads pending %d (this frame %d)   cave culling %s   shadows (K) %s   bloom (B) %s   smooth edges (F4) %s   plants (P) %s",
                r.pendingUploads(), r.uploadsThisFrame(), r.caveCulling() ? "on" : "OFF",
                renderer.isShadows() ? "on" : "OFF", sceneTarget.isBloom() ? "on" : "OFF", sceneTarget.isSmooth() ? "on" : "OFF",
                renderer.isPlants() ? renderer.plantsDrawn() + " drawn" : "OFF"));
        lines.add(String.format("Models (M places one) %d placed, %d drawn",
                renderer.models().size(), renderer.modelsDrawn()));
        double h = air.hour();
        lines.add(String.format("%02d:%02d   sky light %.2f   moon %.0f%% lit", (int) h, (int) (h % 1 * 60), Day.light(air.now()), 100 * Day.moonLit(air.now())));
        lines.add(String.format("World age %.2f days   %,d blocks changed, %,d waiting to grow   %s",
                air.age() / WorldSaver.DAY, edits.size(), regrowth.waiting(),
                saver == null ? "not saved" : "saved to " + savePath.getFileName()));
        LodStats l = lodStreamer.stats();
        if (l.enabled()) {
            long[] lodBytes = renderer.lodBytesByLevel();
            StringBuilder levels = new StringBuilder("Distant terrain (L) built/loaded/GPU by level:");
            for (int level = 1; level <= LodLayout.LEVELS; level++) {
                levels.append(String.format("  %d: %d/%d %.0fMB", level, l.built()[level], l.loaded()[level],
                        lodBytes[level] / 1048576.0));
            }
            lines.add(levels.toString());
            lines.add(String.format("Distant: in flight %d  queued %d  build %.2f ms/chunk   GPU %d chunks %.1f MB"
                            + "   drawn %d  draw calls %d  quads %,d  uploads pending %d   reach %.0f blocks",
                    l.inFlight(), l.queued(), l.avgBuildMs(), r.lodGpuChunks(), r.lodGpuBytes() / 1048576.0,
                    r.lodDrawnChunks(), r.lodDrawCalls(), r.lodDrawnQuads(), r.lodPendingUploads(),
                    lodStreamer.layout().reachBlocks()));
        } else {
            lines.add("Distant terrain OFF (L)");
        }
        lines.add(String.format("Heap %d / %d MB   chunk blocks %.1f MB   GC %d runs, %d ms total",
                (rt.totalMemory() - rt.freeMemory()) / 1048576, rt.maxMemory() / 1048576,
                s.chunkBytes() / 1048576.0, gcCount, gcMs));
        lines.add(String.format("Render distance %d x %d chunks   ([ and ])", radiusH, radiusV));
        if (target != null) {
            lines.add(String.format("Target %d %d %d  %s", target.x(), target.y(), target.z(), VoxelType.byId(target.blockId())));
        }
        lines.add("WASD move  Space jump/up  Ctrl crouch/down  Shift sprint  Space x2 roll  F shove  Hold right guard  Hold G throw  Wheel camera distance  Alt+wheel fly speed  F5 third person  N noclip  PgUp/PgDn +-256  Home spawn");
        lines.add("E take  Tab bag  Alt+wheel in hand  LMB strike  RMB use  G drop  T cover light  Z sleep  X look closely  R gifts  H hands or blocks (then LMB mine, RMB place)");
        lines.add("L distant terrain  C cave culling  K shadows  B bloom  F4 smooth edges  P plants  M model  V vsync  F11 full screen  F3 overlay  Enter or / console  Esc this world's book");
        return lines;
    }

    /** The window is put away, or closes. */
    @Override
    public void pause() {
        sound.hush(true);
    }

    @Override
    public void resume() {
        sound.hush(stands);
    }

    @Override
    public void dispose() {
        if (saver != null) {
            save();
            saver.close();
        }
        hands.play.finds.close();
        hands.view.dispose();
        hands.dispose();
        life.close();
        below.close();
        sound.dispose();
        streamer.dispose();
        lodStreamer.dispose();
        jobs.shutdown();
        renderer.dispose();
        sceneTarget.dispose();
        sky.dispose();
        ocean.dispose();
        atmosphere.lamps.dispose();
        gpuTimer.dispose();
        batch.dispose();
        font.dispose();
        shapes.dispose();
    }
}
