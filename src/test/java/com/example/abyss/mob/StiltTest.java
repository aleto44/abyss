package com.example.abyss.mob;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.example.abyss.world.gen.Layer;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** How a Stiltwalker gets over the torn land under the clouds. */
class StiltTest {

    /** Along long stretches of its round: what stands stays where it is, every leg reaches its foot, the feet stand on the ground, and its body rides over all that without a jerk. */
    @ParameterizedTest
    @ValueSource(ints = {0, 1, 2, 3})
    void itsFeetStandAndItsBodyRides(int nr) {
        Wilds w = new Wilds(42);
        Home home = w.homes(Layer.CLOUD_FLOOR).get(Home.Kind.STILTWALKER).get(nr);
        float dt = 1 / 20f;
        int looks = 0;
        int stands = 0;
        double longest = 0;
        double slips = 0;
        double jerk = 0;
        double turns = 0;
        double steepest = 0;
        double lowest = 1e9;
        double over = 1e9;
        double highest = 0;
        double tall = 0;
        double crouches = 0;
        int ticks = 0;
        int many = 0;
        int up = 0;
        for (int part = 0; part < 6; part++) {
            w.pit.age = 400 + part * 700;
            Stilt s = new Stilt(w.pit, w.pit.dens.now(home), 0);
            assertTrue(s.place());
            double[][] was = s.legs();
            double wasY = s.y;
            double wasV = Double.NaN;
            for (double sec = 0; sec < 150; sec += dt) {
                w.pit.age += dt;
                s.wasX = s.x;
                s.wasY = s.y;
                s.wasZ = s.z;
                s.wasYaw = s.yaw;
                s.lives(dt);
                double[][] now = s.legs();
                int air = 0;
                for (int i = 0; i < 6; i++) {
                    looks++;
                    if (now[i][3] < 1e-6 && was[i][3] < 1e-6) {
                        stands++;
                        slips = Math.max(slips, Deep.far(now[i][0] - was[i][0], now[i][1] - was[i][1], now[i][2] - was[i][2]));
                    }
                    air += now[i][3] > 0.05 ? 1 : 0;
                    longest = Math.max(longest, now[i][4]);
                    over = Math.min(over, s.y + s.belly() - now[i][1]);
                    if (now[i][3] < 1e-6) {
                        highest = Math.max(highest, s.y - now[i][1]);
                        lowest = Math.min(lowest, s.y - now[i][1]);
                    }
                }
                up = Math.max(up, air);
                many += air > 3 ? 1 : 0;
                double feet = java.util.Arrays.stream(now).filter(f -> f[3] < 1e-6).mapToDouble(f -> f[1]).average().orElse(s.y);
                ticks++;
                tall += s.y - feet;
                crouches += s.y - feet < -25 ? 1 : 0;
                double v = (s.y - wasY) / dt;
                jerk = Double.isNaN(wasV) ? jerk : Math.max(jerk, Math.abs(v - wasV) / dt);
                steepest = Math.max(steepest, Math.abs(v));
                turns = Math.max(turns, Math.abs(Math.IEEEremainder(s.yaw - s.wasYaw, 2 * Math.PI)) / dt);
                wasV = v;
                wasY = s.y;
                was = now;
            }
        }
        System.out.printf("[stilt] %d: legs at most %.2f of their length, feet slip %.4f, body goes up or down at most %.2f a second, by %.2f more in one, turns %.3f, %.0f%% stand, %d up at once (more than three %.2f%%), body from %.0f to %.0f over a foot, belly at least %.0f over any; on average %.1f lower than on straight legs, crouched %.1f%%%n",
                nr, longest, slips, steepest, jerk, turns, 100.0 * stands / looks, up, 100.0 * many / ticks, lowest, highest, over, -tall / ticks, 100 * crouches / ticks);
        assertTrue(slips < 1e-6, "a foot slid by " + slips);
        assertTrue(longest < 1.0, "a leg was too short: " + longest);
        assertTrue(steepest < 6, "it goes up and down like a lift: " + steepest);
        assertTrue(jerk < 12, "its body jerked: " + jerk);
        // Two or three step at once; over a gorge one or two more find nothing to stand on.
        assertTrue(up <= 4 && many < 0.01 * ticks, up + " feet in the air, more than three for " + many + " of " + ticks);
    }

    /** Where somebody stands on its back is where that is drawn, however it leans. */
    @Test
    void itsBackIsWhereItIsDrawn() {
        Wilds w = new Wilds(42);
        List<Home> all = w.homes(Layer.CLOUD_FLOOR).get(Home.Kind.STILTWALKER);
        double most = 0;
        for (int n = 0; n < 160; n++) {
            w.pit.age = 300 + n * 37;
            Stilt s = new Stilt(w.pit, w.pit.dens.now(all.get(n % 4)), 0);
            s.place();
            Rig r = s.pose(s.x, s.y, s.z, 1);
            for (float[] at : new float[][]{{-40, -20}, {-35, -30}, {30, -45}, {0, -60}, {0, 56}}) {
                float[] p = r.where(CloudBodies.STILT_BODY, at[0], CloudBodies.BACK, at[1]);
                double left = Math.sin(s.yaw) * p[0] - Math.cos(s.yaw) * p[2];
                double ahead = Math.cos(s.yaw) * p[0] + Math.sin(s.yaw) * p[2];
                double h = s.back(left, ahead);
                if (!Double.isNaN(h)) {
                    most = Math.max(most, Math.abs(h - p[1]));
                }
            }
        }
        System.out.printf("[stilt] its back is at most %.2f off%n", most);
        assertTrue(most < 1, "off by " + most);
    }
}
