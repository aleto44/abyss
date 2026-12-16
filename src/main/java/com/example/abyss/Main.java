package com.example.abyss;

import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import com.example.abyss.core.AbyssGame;

/** Desktop entry point. */
public final class Main {

    private Main() {
    }

    public static void main(String[] args) {
        Lwjgl3ApplicationConfiguration config = new Lwjgl3ApplicationConfiguration();
        config.setTitle("Abyss");
        config.setWindowedMode(1600, 900);
        config.setBackBufferConfig(8, 8, 8, 8, 24, 0, 0);
        config.useVsync(true);
        config.setForegroundFPS(0);
        config.setIdleFPS(30);
        boolean flythrough = java.util.Arrays.asList(args).contains("--flythrough");
        new Lwjgl3Application(new AbyssGame(flythrough), config);
    }
}
