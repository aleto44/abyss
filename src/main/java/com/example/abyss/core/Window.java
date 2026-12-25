package com.example.abyss.core;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** Whether the game fills the screen or is a window on it: F11 goes from one to the other, and the next time it is as it was left. */
public final class Window {

    public static final int WIDE = 1600;
    public static final int HIGH = 900;
    private static final String SETTINGS = "window.properties";

    private final Path folder;
    private int wide = WIDE;
    private int high = HIGH;

    /** @param folder the game's folder */
    Window(Path folder) {
        this.folder = folder;
    }

    /** Whether it filled the screen the last time. */
    public static boolean filled(Path folder) {
        Path file = folder.resolve(SETTINGS);
        if (!Files.isRegularFile(file)) {
            return false;
        }
        Properties p = new Properties();
        try (InputStream in = Files.newInputStream(file)) {
            p.load(in);
        } catch (IOException | IllegalArgumentException e) {
            System.err.println("[Abyss] What the window was like can't be read: " + e.getMessage());
        }
        return Boolean.parseBoolean(p.getProperty("fills", "false"));
    }

    /** Each frame; says whether the window has just changed. */
    boolean frame() {
        if (!Gdx.input.isKeyJustPressed(Input.Keys.F11)) {
            return false;
        }
        boolean fills = !Gdx.graphics.isFullscreen();
        if (fills) {
            wide = Gdx.graphics.getWidth();
            high = Gdx.graphics.getHeight();
            Gdx.graphics.setFullscreenMode(Gdx.graphics.getDisplayMode(Gdx.graphics.getMonitor()));
        } else {
            Gdx.graphics.setWindowedMode(wide, high);
        }
        keep(fills);
        return true;
    }

    private void keep(boolean fills) {
        Properties p = new Properties();
        p.setProperty("fills", String.valueOf(fills));
        try {
            Files.createDirectories(folder);
            try (OutputStream to = Files.newOutputStream(folder.resolve(SETTINGS))) {
                p.store(to, "Whether the game fills the screen: F11");
            }
        } catch (IOException e) {
            Gdx.app.error("Abyss", "What the window is like can't be kept: " + e.getMessage());
        }
    }
}
