package com.example.abyss.core;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.example.abyss.settings.Settings;
import com.example.abyss.settings.Settings.Switch;

/** Whether the game fills the screen or is a window on it: F11 goes from one to the other, and so does the settings book. The next time it is as it was left. */
public final class Window {

    public static final int WIDE = 1600;
    public static final int HIGH = 900;

    private final Settings settings;
    /** What the settings said when it was last looked at: a window whose size was asked for stays one, whatever they say, until they change. */
    private boolean said;
    private int wide = WIDE;
    private int high = HIGH;

    Window(Settings settings) {
        this.settings = settings;
        said = settings.on(Switch.FILLS);
    }

    /** Each frame; says whether the window has just changed. */
    boolean frame() {
        boolean fills = Gdx.graphics.isFullscreen();
        if (Gdx.input.isKeyJustPressed(Input.Keys.F11)) {
            settings.set(Switch.FILLS, !fills);
        } else if (settings.on(Switch.FILLS) == said) {
            return false;
        }
        said = settings.on(Switch.FILLS);
        if (said == fills) {
            return false;
        }
        if (said) {
            wide = Gdx.graphics.getWidth();
            high = Gdx.graphics.getHeight();
            Gdx.graphics.setFullscreenMode(Gdx.graphics.getDisplayMode(Gdx.graphics.getMonitor()));
        } else {
            Gdx.graphics.setWindowedMode(wide, high);
        }
        return true;
    }
}
