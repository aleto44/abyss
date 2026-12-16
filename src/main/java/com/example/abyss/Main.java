package com.example.abyss;

import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import com.example.abyss.core.AbyssGame;

/**
 * Desktop entry point.
 * <ul>
 *   <li>{@code --flythrough}: scripted dive benchmark.</li>
 *   <li>{@code --pose=x,y,z,yaw,pitch}: start there instead of at spawn, flying without
 *       collision (handy for checking a view).</li>
 * </ul>
 */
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
        boolean flythrough = false;
        float[] pose = null;
        for (String arg : args) {
            if (arg.equals("--flythrough")) {
                flythrough = true;
            } else if (arg.startsWith("--pose=")) {
                String[] parts = arg.substring("--pose=".length()).split(",");
                pose = new float[5];
                for (int i = 0; i < parts.length && i < 5; i++) {
                    pose[i] = Float.parseFloat(parts[i].trim());
                }
            }
        }
        new Lwjgl3Application(new AbyssGame(flythrough, pose), config);
    }
}
