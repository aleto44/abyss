package com.example.abyss.play;

import com.badlogic.gdx.math.Vector3;
import com.example.abyss.render.Camera;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HangTest {

    @Test
    void theMouseIsOnWhatIsSeenUnderIt() {
        Camera camera = new Camera();
        camera.viewportWidth = 1600;
        camera.viewportHeight = 900;
        for (float pitch : new float[]{0, -14, 50, -85}) {
            camera.pitchDegrees = pitch;
            double level = Math.cos(Math.toRadians(pitch));
            camera.direction.set((float) (level * -0.6), (float) Math.sin(Math.toRadians(pitch)), (float) (level * 0.8));
            Hang hang = new Hang();
            hang.place(camera, new Vector3(camera.direction).scl(4).add(0.2f, -0.1f, 0.1f), 1);
            for (double[] at : new double[][]{{-14, -6}, {-3.2, 5}, {0.1, 0}, {7.5, -5.4}, {14.5, 6}}) {
                Vector3 seen = hang.screen(new Vector3(), at[0], at[1], 1600, 900);
                assertTrue(seen.x > 0 && seen.x < 1600 && seen.y > 0 && seen.y < 900, "on the screen, looking " + pitch);
                double[] on = hang.point((seen.x - 800) / 450, (450 - seen.y) / 450);
                assertEquals(at[0], on[0], 0.01);
                assertEquals(at[1], on[1], 0.01);
            }
        }
    }
}
