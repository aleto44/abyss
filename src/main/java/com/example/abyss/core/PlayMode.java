package com.example.abyss.core;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Vector3;
import com.example.abyss.entity.Player;
import com.example.abyss.item.Belongings;
import com.example.abyss.item.Item;
import com.example.abyss.item.Kind;
import com.example.abyss.life.Life;
import com.example.abyss.life.Stage;
import com.example.abyss.play.Play;
import com.example.abyss.play.PlayView;
import com.example.abyss.render.Camera;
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
        if (Gdx.input.isKeyJustPressed(Input.Keys.H)) {
            blocks = !blocks;
            play.close();
        }
        if (blocks) {
            return;
        }
        if (Gdx.input.isKeyJustPressed(Input.Keys.TAB)) {
            play.layOut();
        }
        play.examine(Gdx.input.isKeyPressed(Input.Keys.X));
        if (Gdx.input.isKeyJustPressed(Input.Keys.E)) {
            play.interact();
        }
        for (int k = 0; k < 9; k++) {
            if (Gdx.input.isKeyJustPressed(Input.Keys.NUM_1 + k)) {
                play.choose(k);
            }
        }
        if (Gdx.input.isKeyJustPressed(Input.Keys.G)) {
            play.drop();
        }
        if (Gdx.input.isKeyJustPressed(Input.Keys.R)) {
            if (play.isOpen()) {
                play.turn();
            } else {
                play.gift(eye.x, eye.y, eye.z, look.x, look.y, look.z);
            }
        }
    }

    /** Where the mouse is on what is open. */
    void point() {
        double half = Gdx.graphics.getHeight() / 2.0;
        view.point((Gdx.input.getX() - Gdx.graphics.getWidth() / 2.0) / half, (Gdx.input.getY() - half) / half);
    }

    /** The mouse's buttons, while something is open. */
    void mouse() {
        boolean shift = Gdx.input.isKeyPressed(Input.Keys.SHIFT_LEFT) || Gdx.input.isKeyPressed(Input.Keys.SHIFT_RIGHT);
        play.mouse(true, Gdx.input.isButtonPressed(Input.Buttons.LEFT), Gdx.input.isButtonJustPressed(Input.Buttons.LEFT), shift);
        play.mouse(false, Gdx.input.isButtonPressed(Input.Buttons.RIGHT), Gdx.input.isButtonJustPressed(Input.Buttons.RIGHT), shift);
    }

    /** The buttons, once it is known what is looked at. {@code left} is false when the left one does something else. */
    void buttons(Vector3 eye, Vector3 look, float dt, boolean left) {
        if (left) {
            play.press(Gdx.input.isButtonPressed(Input.Buttons.LEFT));
        }
        play.use(Gdx.input.isButtonPressed(Input.Buttons.RIGHT), Gdx.input.isButtonJustPressed(Input.Buttons.RIGHT), eye.x, eye.y, eye.z, look.x, look.y, look.z, dt);
    }

    void show(Stage stage, Camera camera, double time, Vector3 eye, Player player, float alpha, float dt, boolean third, float fade) {
        view.show(stage, camera, time, eye, player.lerpX(alpha), player.lerpY(alpha), player.lerpZ(alpha), alpha, dt, third, fade);
    }

    /** What is drawn after the scene: the slots of what is open, right before the camera; and what is seen through rock, over it. */
    void through(ShapeRenderer shapes, Camera camera) {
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
        if (blocks || !view.lit()) {
            return;
        }
        Gdx.gl.glDisable(GL20.GL_DEPTH_TEST);
        Gdx.gl.glEnable(GL20.GL_BLEND);
        shapes.setProjectionMatrix(camera.viewProjection);
        shapes.begin(ShapeRenderer.ShapeType.Filled);
        view.through(shapes, camera.position);
        shapes.end();
        Gdx.gl.glEnable(GL20.GL_DEPTH_TEST);
        Gdx.gl.glDisable(GL20.GL_BLEND);
    }

    void hud(ShapeRenderer shapes, SpriteBatch batch, BitmapFont font, Matrix4 screen, Camera camera, int width, int height) {
        batch.setProjectionMatrix(screen);
        batch.begin();
        view.voices(batch, font, camera, width, height);
        batch.end();
        if (blocks) {
            return;
        }
        Gdx.gl.glEnable(GL20.GL_BLEND); // a batch that ends turns it off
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
        own.hand = null;
        String what = name.substring(name.lastIndexOf('-') + 1);
        switch (what) {
            case "lantern" -> own.hand = new Item(Kind.ROCKSIGHT_LANTERN);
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
                play.layOut();
            }
            default -> throw new IllegalArgumentException("Nothing to show called " + what);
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
        all.put("things", bytes(play::writeWorld));
        all.put("player", bytes(play::writePlayer));
        if (play.knowsBelow()) {
            all.put("below", bytes(play::writeBelow));
        }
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
    void restore(Map<String, byte[]> saved) {
        try {
            if (saved.containsKey("things")) {
                play.readWorld(new DataInputStream(new ByteArrayInputStream(saved.get("things"))));
            }
            if (saved.containsKey("below")) {
                play.readBelow(new DataInputStream(new ByteArrayInputStream(saved.get("below"))));
            }
            town = saved.get("town");
            if (saved.containsKey("player")) {
                play.readPlayer(new DataInputStream(new ByteArrayInputStream(saved.get("player"))));
            }
        } catch (IOException e) {
            throw new UncheckedIOException("The saved things can't be read", e);
        }
    }
}
