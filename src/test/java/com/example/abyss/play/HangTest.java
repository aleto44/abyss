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
        double[] bounds = {-14, -6, 14.5, 6};
        for (float[] of : new float[][]{{0.6f, 0}, {0.6f, 50}, {1, 0}, {1, -14}, {1, 50}, {1, -85}, {1.5f, 0}, {1.5f, 50}, {1.5f, -85}}) {
            float size = of[0];
            float pitch = of[1];
            camera.pitchDegrees = pitch;
            double level = Math.cos(Math.toRadians(pitch));
            camera.direction.set((float) (level * -0.6), (float) Math.sin(Math.toRadians(pitch)), (float) (level * 0.8));
            Hang hang = new Hang();
            hang.place(camera, new Vector3(camera.direction).scl(4).add(0.2f, -0.1f, 0.1f), bounds, size, 1);
            hang.keep(camera, bounds, 1);
            for (double[] at : new double[][]{{-14, -6}, {-3.2, 5}, {0.1, 0}, {7.5, -5.4}, {14.5, 6}}) {
                Vector3 seen = hang.screen(new Vector3(), at[0], at[1], 1600, 900);
                assertTrue(seen.x > 0 && seen.x < 1600 && seen.y > 0 && seen.y < 900, "on the screen, looking " + pitch);
                double[] on = hang.point((seen.x - 800) / 450, (450 - seen.y) / 450);
                assertEquals(at[0], on[0], 0.01);
                assertEquals(at[1], on[1], 0.01);
            }
        }
    }

    @Test
    void itIsAllOnTheScreenWhereverTheyStand() {
        double[] bounds = {-13.2, -7, 14.6, 7.5};
        for (int width : new int[]{1200, 1600}) {
            Camera camera = new Camera();
            camera.viewportWidth = width;
            camera.viewportHeight = 900;
            camera.direction.set(1, 0, 0);
            for (float size : new float[]{0.6f, 1, 1.5f}) {
                for (float[] at : new float[][]{{6, -0.3f, 0}, {6, -1.2f, 0}, {2, -1.2f, 0.4f}, {0.3f, -1.3f, -0.2f}, {-0.5f, -1, 0}, {3, 2, 3}}) {
                    Hang hang = new Hang();
                    hang.place(camera, new Vector3(at[0], at[1], at[2]), bounds, size, 1);
                    Vector3 body = hang.screen(new Vector3(), 0, 0, width, 900);
                    hang.keep(camera, bounds, 1);
                    for (int k = 0; k < 4; k++) {
                        Vector3 seen = hang.screen(new Vector3(), bounds[k % 2 * 2], bounds[k / 2 * 2 + 1], width, 900);
                        assertTrue(seen.x >= 0 && seen.x <= width && seen.y >= 0 && seen.y <= 900, seen + " is off the screen");
                    }
                    double middle = hang.screen(new Vector3(), 0, 0.25, width, 900).y / 450 - 1;
                    assertTrue(Math.abs(middle) < Hang.STRAYS + 0.05, "near the middle: " + middle);
                    if (at[0] > 1) {
                        Vector3 there = hang.screen(new Vector3(), hang.bodyU, hang.bodyV, width, 900);
                        assertEquals(body.x, there.x, 1);
                        assertEquals(body.y, there.y, 1);
                    }
                }
            }
        }
    }
}
