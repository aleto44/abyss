package com.example.abyss.core;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.InputAdapter;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Vector3;
import com.example.abyss.entity.Player;
import com.example.abyss.item.Belongings;
import com.example.abyss.item.Injuries;
import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import com.example.abyss.item.Numbers;
import com.example.abyss.life.Life;
import com.example.abyss.life.Stage;
import com.example.abyss.play.Play;
import com.example.abyss.play.PlayView;
import com.example.abyss.render.Camera;
import com.example.abyss.render.DarkBall;
import com.example.abyss.render.SmallCubes;
import com.example.abyss.settings.Keys;
import com.example.abyss.settings.Keys.Action;
import com.example.abyss.world.World;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Plays with hands ({@link Play}) in the running game: which key does what, what of it is drawn when, and what is saved. With
 * H the hands put blocks down and break them instead, as they did before there was anything to hold: for building and testing.
 */
final class PlayMode {

    final Play play;
    final PlayView view;
    /** Whether the hands build with blocks. */
    boolean blocks;
    /** Ticks since the people were made. */
    private int made;

    private final SmallCubes cubes = new SmallCubes();
    /** How the scene was last shown: from outside or through their eyes, how far between two ticks, and when. */
    private boolean third;
    private float shownAlpha = 1;
    private double shownTime;
    private final float[] dark = new float[4];

    /** What was saved of the town, until its people are there. */
    private byte[] town;

    PlayMode(Play play) {
        this.play = play;
        view = new PlayView(play);
    }

    /** Each tick until the people are there. They are met a few ticks after they are made, so that no one frame has all the work. */
    void meet(Life life, World world, long seed) {
        if (!play.arrived() && life.ready()) {
            life.folk(world);
            if (++made > 4) {
                arrive(life, world, seed);
            }
        }
    }

    /** Once the people of the town are there they can be met. */
    void arrive(Life life, World world, long seed) {
        if (play.arrived() || !life.ready()) {
            return;
        }
        play.arrive(life.folk(world), seed);
        play.live(life);
        if (town != null) {
            try {
                play.readTown(new DataInputStream(new ByteArrayInputStream(town)));
            } catch (IOException e) {
                throw new UncheckedIOException("What happened in the town can't be read", e);
            }
            town = null;
        }
    }

    /** The keys; call each frame the game has them. */
    void keys(Vector3 eye, Vector3 look) {
        Keys keys = Keys.current();
        if (play.down()) {
            blocks = false;
            wakes();
            return;
        }
        if (keys.spare(Input.Keys.H)) {
            blocks = !blocks;
            play.close();
        }
        if (blocks) {
            return;
        }
        if (keys.pressed(Action.BOOK)) {
            play.read();
        }
        if (play.reading.open()) {
            if (Gdx.input.isKeyJustPressed(Input.Keys.RIGHT) || Gdx.input.isKeyJustPressed(Input.Keys.LEFT)) {
                play.reading.leaf(Gdx.input.isKeyJustPressed(Input.Keys.RIGHT) ? 1 : -1);
            }
            if (keys.pressed(Action.BAG)) {
                play.layOut();
            }
            return; // both hands hold it
        }
        if (keys.pressed(Action.BUILD)) {
            play.pouch();
        }
        if (keys.pressed(Action.BAG)) {
            if (play.builds()) {
                play.pouch();
            }
            play.layOut();
        }
        play.examine(keys.down(Action.LOOK));
        if (keys.pressed(Action.TAKE)) {
            play.interact();
        }
        for (int k = 0; k < 9; k++) {
            if (Gdx.input.isKeyJustPressed(Input.Keys.NUM_1 + k)) {
                if (play.builds()) {
                    play.builds(k);
                } else {
                    play.choose(k);
                }
            }
        }
        play.aiming.key(keys.down(Action.DROP));
        if (keys.pressed(Action.SHOVE)) {
            play.shoves();
        }
        if (keys.pressed(Action.COVER)) {
            play.cover();
        }
        if (keys.pressed(Action.SLEEP)) {
            play.sleep();
        }
        play.grown.key(keys.down(Action.GROWN) && !play.isOpen() && !play.builds());
        if (keys.pressed(Action.GROWN)) {
            if (play.overBody() && play.own.lifted == null) {
                play.takeAll();
            } else if (play.isOpen()) {
                play.turn();
            } else if (play.builds()) {
                play.tint();
            } else {
                play.gift(eye.x, eye.y, eye.z, look.x, look.y, look.z);
            }
        }
        if (keys.down(Action.GROWN) && !play.isOpen() && !play.builds()) {
            play.holds();
        }
    }

    /** Somebody who died chooses where to wake. */
    private void wakes() {
        if (!play.choosing()) {
            return;
        }
        Keys keys = Keys.current();
        if (Gdx.input.isKeyJustPressed(Input.Keys.LEFT) || keys.pressed(Action.LEFT)) {
            play.turnTo(-1);
        }
        if (Gdx.input.isKeyJustPressed(Input.Keys.RIGHT) || keys.pressed(Action.RIGHT)) {
            play.turnTo(1);
        }
        boolean moved = Gdx.input.getDeltaX() != 0 || Gdx.input.getDeltaY() != 0;
        boolean clicked = Gdx.input.isButtonJustPressed(Input.Buttons.LEFT);
        boolean on = (moved || clicked) && view.wakes(Gdx.input.getX(), Gdx.input.getY());
        if (clicked && on || keys.pressed(Action.TAKE) || Gdx.input.isKeyJustPressed(Input.Keys.ENTER)) {
            play.wake();
        }
    }

    /** Where the mouse is on what is open. */
    void point() {
        double half = Gdx.graphics.getHeight() / 2.0;
        view.point((Gdx.input.getX() - Gdx.graphics.getWidth() / 2.0) / half, (Gdx.input.getY() - half) / half);
    }

    /** The mouse's buttons, while something is open. */
    void mouse() {
        if (play.reading.open()) {
            view.reads(Gdx.input.getX(), Gdx.input.getY(), Gdx.input.isButtonJustPressed(Input.Buttons.LEFT), Gdx.input.isButtonPressed(Input.Buttons.LEFT));
            return;
        }
        boolean shift = Gdx.input.isKeyPressed(Input.Keys.SHIFT_LEFT) || Gdx.input.isKeyPressed(Input.Keys.SHIFT_RIGHT);
        play.mouse(true, Gdx.input.isButtonPressed(Input.Buttons.LEFT), Gdx.input.isButtonJustPressed(Input.Buttons.LEFT), shift);
        play.mouse(false, Gdx.input.isButtonPressed(Input.Buttons.RIGHT), Gdx.input.isButtonJustPressed(Input.Buttons.RIGHT), shift);
    }

    /** The buttons, once it is known what is looked at. {@code left} is false when the left one does something else. */
    void buttons(Vector3 eye, Vector3 look, float dt, boolean left) {
        play.looks(dt);
        if (left) {
            play.press(Keys.current().down(Action.STRIKE));
        }
        play.use(Keys.current().down(Action.USE), Keys.current().pressed(Action.USE), eye.x, eye.y, eye.z, look.x, look.y, look.z, dt);
    }

    void show(Stage stage, Camera camera, double time, Vector3 eye, Player player, float alpha, float dt, boolean third, float fade) {
        this.third = third;
        shownAlpha = alpha;
        shownTime = time;
        view.show(stage, camera, time, eye, player.lerpX(alpha), player.lerpY(alpha), player.lerpZ(alpha), alpha, dt, third, fade);
    }

    /** What is drawn after the scene: the edge of a dark round the player and what a map shows, the slots of what is open, right before the camera, and what is being built. */
    void through(ShapeRenderer shapes, Camera camera) {
        over(camera);
        float dark = view.behindWorldBook();
        if (dark > 0) {
            Gdx.gl.glEnable(GL20.GL_DEPTH_TEST);
            Gdx.gl.glDepthFunc(camera.depthFunc());
            Gdx.gl.glDepthMask(dark >= 1); // then nothing that goes by depth gets at what it hides
            Gdx.gl.glEnable(GL20.GL_BLEND);
            Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
            shapes.setProjectionMatrix(camera.viewProjection);
            view.behindWorldBook(shapes, camera);
            Gdx.gl.glDepthMask(true);
            Gdx.gl.glDisable(GL20.GL_BLEND);
        }
        if (!blocks && view.plates()) {
            Gdx.gl.glEnable(GL20.GL_DEPTH_TEST);
            Gdx.gl.glDepthFunc(camera.depthFunc());
            Gdx.gl.glDepthMask(false);
            Gdx.gl.glEnable(GL20.GL_BLEND);
            Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
            shapes.setProjectionMatrix(camera.viewProjection);
            view.plates(shapes);
            Gdx.gl.glDepthMask(true);
            Gdx.gl.glDisable(GL20.GL_BLEND);
        }
        if (!blocks && play.builds()) {
            Gdx.gl.glEnable(GL20.GL_DEPTH_TEST);
            Gdx.gl.glDepthFunc(camera.depthFunc());
            Gdx.gl.glDepthMask(false);
            Gdx.gl.glEnable(GL20.GL_BLEND);
            Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
            shapes.setProjectionMatrix(camera.viewProjection);
            view.building(shapes, camera.position);
            Gdx.gl.glDepthMask(true);
            Gdx.gl.glDisable(GL20.GL_BLEND);
        }
    }

    /** Small cubes over the scene: round whoever carries a Dark Lantern, seen from outside, and what the Early Map says will be there. */
    private void over(Camera camera) {
        cubes.clear();
        play.darkness(dark, shownAlpha);
        if (third && dark[3] > 0) {
            DarkBall.fill(cubes, dark[0], dark[1], dark[2], dark[3], camera.position.x, camera.position.y, camera.position.z, shownTime);
        }
        play.ahead(cubes, camera.position.x, camera.position.y, camera.position.z);
        cubes.draw(camera);
    }

    void dispose() {
        cubes.dispose();
    }

    void hud(ShapeRenderer shapes, SpriteBatch batch, BitmapFont font, Matrix4 screen, Camera camera, int width, int height) {
        if (!play.worldBook.isOpen()) {
            batch.setProjectionMatrix(screen);
            batch.begin();
            view.voices(batch, font, camera, width, height);
            batch.end();
        }
        boolean wakes = view.wakes(play.worldBook.paused() ? 0 : Gdx.graphics.getDeltaTime());
        if (play.worldBook.isOpen()) {
            return; // it is before all that
        }
        if (wakes) {
            Gdx.gl.glEnable(GL20.GL_BLEND);
            Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
            if (!play.choosing()) { // the view falls into the dark there
                shapes.setProjectionMatrix(screen);
                shapes.begin(ShapeRenderer.ShapeType.Filled);
                view.bars(shapes, width, height);
                shapes.end();
            }
            shapes.setProjectionMatrix(screen);
            batch.setProjectionMatrix(screen);
            view.wakes(batch, shapes, font, width, height);
            return;
        }
        if (blocks) {
            return;
        }
        Gdx.gl.glEnable(GL20.GL_BLEND); // a batch that ends turns it off
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        shapes.setProjectionMatrix(screen);
        shapes.begin(ShapeRenderer.ShapeType.Filled);
        view.bars(shapes, width, height);
        shapes.end();
        batch.setProjectionMatrix(screen);
        batch.begin();
        view.labels(batch, font, width, height);
        view.text(batch, font, width, height);
        batch.end();
        Gdx.gl.glEnable(GL20.GL_BLEND);
        view.tip(shapes, batch, font, width, height);
    }

    /** Puts in the player's hands what a picture is to show: the last word of its name says what. */
    void scene(String name) {
        Belongings own = play.own;
        play.close();
        play.examine(false);
        view.close(false);
        if (name.startsWith("book-")) {
            BookScenes.set(play, name);
            return;
        }
        play.lit("");
        if (name.startsWith("light-")) {
            own.hooks.clear();
            play.lit(name.split("-")[1]);
            return;
        }
        own.hand = null;
        if (name.startsWith("cold-")) {
            own.hooks.clear();
            own.shed();
            switch (name.split("-")[1]) {
                case "breath" -> play.chills(0.2f, 0);
                case "shakes" -> play.chills(0.6f, 0.2f);
                case "freezing" -> play.chills(0.95f, 0.3f);
                case "torch" -> {
                    play.lit("torch");
                    play.chills(0.5f, 0);
                }
                case "wet" -> play.chills(0.6f, 0.9f);
                default -> throw new IllegalArgumentException("Nothing to show called " + name);
            }
            play.stands();
            return;
        }
        play.chills(0, 0);
        play.tends(false);
        own.injuries.clear();
        if (name.startsWith("mend-")) {
            own.hooks.clear();
            own.shed();
            Injuries.Part arm = Injuries.Part.LEFT_ARM;
            Injuries.Part leg = Injuries.Part.RIGHT_LEG;
            switch (name.split("-")[1]) {
                case "spool" -> own.hand = new Item(Kind.MENDING_THREAD);
                case "glove" -> own.hand = new Item(Kind.MENDING_HANDS);
                case "wound" -> {
                    own.injuries.harm(leg, 2);
                    own.injuries.wind(leg);
                    own.injuries.harm(arm, 1);
                    own.injuries.wind(arm);
                }
                case "splint" -> {
                    own.pouch.back(Numbers.FIRST_STUFF);
                    play.pouch();
                    play.builds(0);
                    play.cycle(-1);
                }
                case "winding" -> {
                    own.injuries.harm(arm, 2);
                    own.injuries.wind(arm);
                    play.stands();
                    play.winding(arm);
                    return;
                }
                case "hands", "early" -> {
                    own.putOn(Kind.MENDING_HANDS, name.contains("early") ? -0.4 * Numbers.GROWS_DAYS * WorldSaver.DAY : -1e9);
                    own.injuries.harm(arm, 1);
                }
                case "leg" -> {
                    own.putOn(Kind.MENDING_HANDS, -1e9);
                    own.injuries.harm(leg, 1);
                }
                default -> throw new IllegalArgumentException("Nothing to show called " + name);
            }
            play.stands();
            play.tends(name.contains("hands") || name.contains("leg"));
            return;
        }
        String what = name.substring(name.lastIndexOf('-') + 1);
        switch (what) {
            case "lantern" -> own.hand = new Item(Kind.ROCKSIGHT_LANTERN);
            case "lamp" -> own.hand = new Item(Kind.LAMP);
            case "dark" -> { // the same place without it
            }
            case "rope" -> {
                own.hand = new Item(Kind.HAMMER);
                play.ropeBy();
            }
            case "pick" -> own.hand = new Item(Kind.JOINT_PICK);
            case "crate" -> own.hand = new Item(Kind.CRATE);
            case "close" -> {
                own.hand = new Item(Kind.DEPTH_METER);
                play.examine(true);
                view.close(true);
            }
            case "bag", "behind" -> {
                for (Kind k : new Kind[]{Kind.BREATH_ANCHOR, Kind.UPWARD_BUCKET, Kind.GLIDER_MEMBRANE, Kind.DRESSING, Kind.DRESSING, Kind.GREATCOAT, Kind.HALF_DOOR, Kind.FIND}) {
                    if (own.all().stream().noneMatch(i -> i.kind() == k)) {
                        own.bag.put(new Item(k));
                    }
                }
                if (own.hooks.isEmpty()) {
                    own.hooks.add(new Item(Kind.ENDLESS_ROPE));
                }
                if (name.contains("-chest-")) {
                    play.layChest(java.util.List.of(new Item(Kind.LAMP), new Item(Kind.DRESSING), new Item(Kind.HAMMER)));
                } else {
                    play.layOut();
                }
            }
            default -> throw new IllegalArgumentException("Nothing to show called " + what);
        }
    }

    /** The mouse on the book of the world, while that is open. */
    void turns() {
        double x = 2.0 * Gdx.input.getX() / Math.max(1, Gdx.graphics.getWidth()) - 1;
        double y = 1 - 2.0 * Gdx.input.getY() / Math.max(1, Gdx.graphics.getHeight());
        if (view.turns(x, y, Gdx.input.isButtonJustPressed(Input.Buttons.LEFT), Gdx.input.isButtonPressed(Input.Buttons.LEFT))) {
            play.spend(); // that click is no blow as well
        }
    }

    /** While the book of the world is open every key and the wheel are its own; the game doesn't see them. */
    static final class Turner extends InputAdapter {
        private final PlayMode mode;

        Turner(PlayMode mode) {
            this.mode = mode;
        }

        @Override
        public boolean keyDown(int key) {
            boolean open = mode.play.worldBook.isOpen();
            if (open) {
                mode.play.worldBook.key(key);
            }
            return open;
        }

        @Override
        public boolean keyTyped(char c) {
            return mode.play.worldBook.isOpen();
        }

        @Override
        public boolean touchDown(int x, int y, int pointer, int button) {
            boolean open = mode.play.worldBook.isOpen();
            if (open) {
                mode.play.worldBook.button(button);
            }
            return open;
        }

        @Override
        public boolean scrolled(float x, float y) {
            boolean open = mode.play.worldBook.isOpen();
            if (open && y != 0) {
                mode.play.worldBook.wheel(y > 0 ? 1 : -1);
            }
            return open;
        }
    }

    /** What is typed goes into the knowledge book for as long as the pen writes in it; the game doesn't see those keys. */
    static final class Pen extends InputAdapter {
        private final PlayMode mode;
        /** Whether the pen was put down by a key of this frame, which means nothing else then. */
        private boolean lifted;

        Pen(PlayMode mode) {
            this.mode = mode;
        }

        /** Whether the keys are the pen's in this frame. Ask once a frame. */
        boolean writes() {
            boolean was = lifted;
            lifted = false;
            return was || mode.play.reading.writes();
        }

        @Override
        public boolean keyDown(int key) {
            if (!mode.play.reading.writes()) {
                return false;
            }
            if (key == Input.Keys.ENTER || key == Input.Keys.NUMPAD_ENTER) {
                mode.play.reading.done();
                lifted = true;
            } else if (key == Input.Keys.ESCAPE) {
                mode.play.reading.forget();
                lifted = true;
            }
            return true;
        }

        @Override
        public boolean keyUp(int key) {
            return mode.play.reading.writes();
        }

        @Override
        public boolean keyTyped(char c) {
            if (!mode.play.reading.writes()) {
                return lifted; // the letter that belongs to the key that put it down
            }
            mode.play.reading.type(c);
            return true;
        }
    }

    // ------------------------------------------------------------------ keeping

    /** Writes something. */
    private interface Writes {
        void to(DataOutputStream out) throws IOException;
    }

    /** What is to be saved, by name: the world's things, and the player's own apart from them. */
    Map<String, byte[]> keep() {
        Map<String, byte[]> all = new LinkedHashMap<>();
        all.put("party", play.party.kept());
        all.put("things", bytes(play::writeWorld));
        all.put("player", bytes(play::writePlayer));
        if (play.knowsBelow()) {
            all.put("below", bytes(play::writeBelow));
            all.put("doorways", bytes(play.ways::write));
        }
        if (play.pit() != null) {
            all.put("pit", bytes(play::writePit));
        }
        all.put("others", bytes(play.others::write));
        all.put("keepers", bytes(play.keepers::write));
        all.put("fallen", bytes(play::writeFallen));
        all.put("body", bytes(play::writeBody));
        all.put("bases", bytes(play::writeWorks));
        all.put("dealings", bytes(play.dealings::write));
        all.put("delver", bytes(play::writeDelver));
        all.put("opening", bytes(play::writeOpening));
        all.put("book", bytes(play::writeBook));
        if (play.arrived()) {
            all.put("town", bytes(play::writeTown));
        } else if (town != null) {
            all.put("town", town); // nobody is there yet, so nothing has happened since
        }
        return all;
    }

    private static byte[] bytes(Writes w) {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (DataOutputStream out = new DataOutputStream(bytes)) {
            w.to(out);
        } catch (IOException e) {
            throw new UncheckedIOException(e); // memory doesn't fail
        }
        return bytes.toByteArray();
    }

    /** Takes up what was saved. A save from before there were things has none. */
    void restore(Map<String, byte[]> saved, long seed) {
        try {
            if (saved.containsKey("things")) {
                play.readWorld(new DataInputStream(new ByteArrayInputStream(saved.get("things"))));
            }
            if (saved.containsKey("below")) {
                play.readBelow(new DataInputStream(new ByteArrayInputStream(saved.get("below"))));
            }
            if (saved.containsKey("doorways") && play.ways != null) { // one from before there were huts whose doors lead elsewhere has none
                play.ways.read(new DataInputStream(new ByteArrayInputStream(saved.get("doorways"))));
            }
            if (saved.containsKey("pit") && play.pit() != null) { // one from before anything lived there has none
                play.readPit(new DataInputStream(new ByteArrayInputStream(saved.get("pit"))));
            }
            if (saved.containsKey("others")) { // one from before there were other delvers has none
                play.others.read(new DataInputStream(new ByteArrayInputStream(saved.get("others"))));
            }
            if (saved.containsKey("keepers")) { // one from before anybody lived in the shelters has none
                play.keepers.read(new DataInputStream(new ByteArrayInputStream(saved.get("keepers"))));
            }
            if (saved.containsKey("fallen")) {
                play.readFallen(new DataInputStream(new ByteArrayInputStream(saved.get("fallen"))));
            }
            if (saved.containsKey("bases")) {
                play.readWorks(new DataInputStream(new ByteArrayInputStream(saved.get("bases"))));
            }
            if (saved.containsKey("dealings")) { // a save from before there was a smuggler has none
                play.dealings.read(new DataInputStream(new ByteArrayInputStream(saved.get("dealings"))));
            }
            if (saved.containsKey("delver")) { // one from before there were worlds to choose from is a Normal one, and they gave blood long ago
                play.readDelver(new DataInputStream(new ByteArrayInputStream(saved.get("delver"))));
            }
            if (saved.containsKey("opening")) {
                play.readOpening(new DataInputStream(new ByteArrayInputStream(saved.get("opening"))), com.example.abyss.world.gen.island.TownMap.of(seed));
            }
            town = saved.get("town");
            if (saved.containsKey("player")) {
                play.readPlayer(new DataInputStream(new ByteArrayInputStream(saved.get("player"))));
            }
            if (saved.containsKey("body")) { // one from before there was cold has none
                play.readBody(new DataInputStream(new ByteArrayInputStream(saved.get("body"))));
            }
            if (saved.containsKey("book")) {
                play.readBook(new DataInputStream(new ByteArrayInputStream(saved.get("book"))));
            } else {
                play.rememberBook();
            }
        } catch (IOException e) {
            throw new UncheckedIOException("The saved things can't be read", e);
        }
    }
}
