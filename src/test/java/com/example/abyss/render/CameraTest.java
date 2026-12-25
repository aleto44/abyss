package com.example.abyss.render;

import com.badlogic.gdx.utils.GdxNativesLoader;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CameraTest {

    /** Who looks straight down and is jolted on top of that looks straight down, neither at nothing nor over backwards. */
    @Test
    void looksStraightUpAndDown() {
        GdxNativesLoader.load();
        Camera camera = new Camera();
        camera.viewportWidth = 1600;
        camera.viewportHeight = 900;
        camera.yawDegrees = 0;
        for (int i = -11500; i <= 11500; i++) {
            float tilt = i / 100f;
            camera.pitchDegrees = tilt;
            camera.update();
            assertEquals(1, camera.direction.len(), 1e-3f, "at " + tilt);
            assertTrue(camera.direction.x > 0, "over backwards at " + tilt);
            if (Math.abs(tilt) > 85) {
                assertEquals(Math.signum(tilt), camera.direction.y, 0.01f, "at " + tilt);
            }
        }
    }
}
