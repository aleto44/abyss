package com.example.abyss.debug;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.PixmapIO;
import com.example.abyss.item.Party;
import com.example.abyss.life.Stage;
import com.example.abyss.play.Shelf;
import com.example.abyss.play.Shelf.Book;
import com.example.abyss.render.Atmosphere;
import com.example.abyss.render.Camera;
import com.example.abyss.render.Sheets;
import com.example.abyss.render.Tableau;
import com.example.abyss.settings.Settings;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Pictures of the shelf the game begins with, in a hidden window: with one book, with several, with many, and with books open. Run by {@code gradlew shelfViews}. */
public final class ShelfPictures extends ApplicationAdapter {

    private static final Book FIRST = new Book("world", "The first way down", 42, false, Party.ALONE, 3.4, true, "", 0);
    private static final Book HARD = new Book("w4", "No way back", 77120993, true, Party.ALONE, 12, true, "Marla Keel", 2);

    private final Path dir;
    /** Which of them, or null for all. */
    private final String only;
    private int nr;

    private ShelfPictures(Path dir, String only) {
        this.dir = dir;
        this.only = only;
    }

    public static void main(String[] args) throws Exception {
        Path dir = Files.createDirectories(Path.of(args[0]));
        Lwjgl3ApplicationConfiguration config = new Lwjgl3ApplicationConfiguration();
        config.setWindowedMode(1600, 900);
        config.setInitialVisible(false);
        config.disableAudio(true);
        new Lwjgl3Application(new ShelfPictures(dir, args.length > 1 ? args[1] : null), config);
    }

    private static List<Book> some() {
        return List.of(FIRST, new Book("w2", "Moss and rain", 918273645, false, Party.ALONE, 0.4, true, "", 0), new Book("w3", "With Sam", 5550123, false, Party.FEW, 31, true, "", 0), HARD,
                new Book("w5", "Abyss 440187", 440187, false, Party.ALONE, 0, false, "", 0));
    }

    @Override
    public void render() {
        List<Book> many = new ArrayList<>(some());
        for (int i = 0; i < 16; i++) {
            many.add(new Book("m" + i, "Way down " + (i + 6), i * 7919L + 3, i % 5 == 2, Party.ALONE, i * 1.7, true, "", 0));
        }
        switch (nr++) {
            case 0 -> take("none", List.of(), 0, 0, -1, false);
            case 1 -> take("one", List.of(FIRST), 0, 0, -1, false);
            case 2 -> take("several", some(), 0, 0, -1, false);
            case 3 -> take("pointed", some(), -0.13f, 0.1f, -1, false);
            case 4 -> take("many-left", many, -1, 0, -1, false);
            case 5 -> take("many-right", many, 1, 0, -1, false);
            case 6 -> take("open", some(), 0.42f, 0.18f, 0, false);
            case 7 -> take("open-hard", some(), 0, -0.9f, 3, false);
            case 8 -> take("tear", some(), 0, -0.9f, 0, true);
            case 9 -> take("new", some(), 0, -0.9f, 5, false);
            case 10 -> take("new-hard", some(), 0, -0.9f, 5, true);
            case 11 -> take("settings", some(), 0, -0.9f, 6, false);
            case 12 -> take("settings-keys", some(), 0, -0.9f, 6, true);
            case 13 -> take("settings-pointed", some(), -0.72f, 0.1f, -1, false);
            case 14 -> take("settings-ui", some(), 0, -0.9f, 6, false);
            default -> Gdx.app.exit();
        }
    }

    private void take(String name, List<Book> books, float x, float y, int open, boolean other) {
        if (only != null && !List.of(only.split(",")).contains(name)) {
            return;
        }
        Shelf shelf = new Shelf(books, new Settings(), null);
        Camera camera = new Camera();
        Stage stage = new Stage();
        Sheets sheets = new Sheets();
        Atmosphere air = new Atmosphere();
        Tableau tableau = new Tableau(air);
        camera.reversedZ = tableau.isReversedZ();
        int w = camera.viewportWidth = Gdx.graphics.getBackBufferWidth();
        int h = camera.viewportHeight = Gdx.graphics.getBackBufferHeight();
        if (open >= 0) {
            shelf.show(open, name.endsWith("-ui") ? "ui" : null, other, other ? "Nobody's way" : "", other ? "wet boots" : "", other, other ? Party.FEW : Party.ALONE);
        }
        shelf.mouse(x, y, false, false);
        for (int i = 0; i < 12; i++) { // until all that is made on other threads is there
            stage.clear();
            sheets.clear();
            shelf.show(stage, sheets, camera, air, 0);
            tableau.draw(stage, sheets, camera, air, 3, w, h);
            Gdx.gl.glFinish();
            if (i < 11) {
                try {
                    Thread.sleep(40);
                } catch (InterruptedException e) {
                    throw new IllegalStateException(e);
                }
            }
        }
        Pixmap p = Pixmap.createFromFrameBuffer(0, 0, w, h);
        PixmapIO.writePNG(Gdx.files.absolute(dir.toAbsolutePath().resolve("shelf-" + name + ".png").toString()), p, -1, true);
        p.dispose();
        shelf.dispose();
        tableau.dispose();
    }
}
