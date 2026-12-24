package com.example.abyss.play;

import com.badlogic.gdx.math.Vector3;
import com.example.abyss.life.Affine;
import com.example.abyss.life.Figure;
import com.example.abyss.life.Fitter;
import com.example.abyss.life.Helmet;
import com.example.abyss.life.Life;
import com.example.abyss.life.Puppet;
import com.example.abyss.life.Stage;
import com.example.abyss.render.Camera;
import com.example.abyss.world.gen.island.TownMap.Building;

/** What there is to see of an {@link Opening} besides the people: the helmet on its way onto somebody, and from within; those nobody has come for yet; and the bag. */
final class OpeningView {

    private static final double SEEN = 40;
    /** The helmets at the end of the long table, in the house's quarter blocks, and how they are turned. The first is the one that is being cleaned. */
    private static final double[][] SPARE = {{80.6, 43.8, 0.4}, {82.9, 42.3, -0.7}, {79.6, 41, 2.6}, {82.2, 39.4, 0.2}};
    private static final double TABLE = 1;

    private final Play play;
    private final Affine[] one = {new Affine()};
    private int[] dark;
    /** How open the sky is over the table, and when that was last asked. */
    private float open;
    private int asked;

    OpeningView(Play play) {
        this.play = play;
    }

    /**
     * @param eye   where their eyes are
     * @param alpha how far it is from the last tick to the next
     * @param third whether they are seen from outside
     */
    void show(Stage stage, Camera from, Vector3 eye, float alpha, boolean third) {
        Vector3 camera = from.position;
        Opening o = play.opening;
        Building b = play.town == null ? null : play.town.home();
        if (b == null) {
            return;
        }
        double[] table = b.at(81, 42);
        if (Math.hypot(table[0] - camera.x, table[1] - camera.z) < SEEN && Math.abs(b.y() - camera.y) < SEEN) {
            if (asked-- <= 0) {
                asked = 60;
                open = Life.open(play.world, table[0], b.y() + 1.6, table[1]);
            }
            for (int i = o.wipes() ? 1 : 0; i < SPARE.length; i++) {
                double[] at = b.at(SPARE[i][0], SPARE[i][1]);
                helmet(stage, at[0] - camera.x, b.y() + TABLE - camera.y, at[1] - camera.z, b.facing(0, 1) + SPARE[i][2], 0);
            }
            Fitter f = o.fitter();
            if (f != null && o.wipes()) {
                float[] w = Fitter.wiped();
                double yaw = f.yaw(alpha);
                double u = f.unit();
                double x = f.x(alpha) + (Math.sin(yaw) * w[0] + Math.cos(yaw) * w[2]) * u;
                double z = f.z(alpha) + (-Math.cos(yaw) * w[0] + Math.sin(yaw) * w[2]) * u;
                helmet(stage, x - camera.x, f.y(alpha) + w[1] * u - camera.y, z - camera.z, yaw + 0.35, 0.3f);
            }
        }
        if (o.bagAbout()) {
            double[] at = o.bagAt();
            float x = (float) (at[0] - camera.x);
            float y = (float) (at[1] - camera.y);
            float z = (float) (at[2] - camera.z);
            float away = (float) Math.sqrt(x * x + y * y + z * z);
            if (away < SEEN) {
                Figure f = Helmet.bag();
                one[0].stand(x, y, z, (float) at[3], Puppet.UNIT);
                stage.add(f, f.colours(), PlayView.lod(away), one, Life.open(play.world, at[0], at[1] + 0.5, at[2]), x, y + 0.3f, z, 0.7f);
            }
        }
        if (third) {
            return;
        }
        if (o.fits() && o.raised()) {
            float[] h = o.helmet();
            double yaw = o.facing();
            helmet(stage, eye.x + Math.cos(yaw) * h[0] - camera.x, eye.y + h[1] - camera.y, eye.z + Math.sin(yaw) * h[0] - camera.z, yaw + h[2], 0);
        } else if (o.within()) {
            float[] h = o.helmet();
            Figure f = Helmet.within();
            float yaw = (float) Math.toRadians(play.player.yaw);
            float pitch = (float) Math.toRadians(play.player.pitch);
            float on = Math.clamp(1 - (h[1] + Helmet.EYES * Puppet.UNIT) / 0.3f, 0f, 1f); // it turns with their head once it is on it
            one[0].stand(eye.x - camera.x, eye.y - camera.y, eye.z - camera.z, yaw, Puppet.UNIT).pitch(-pitch * on);
            one[0].move(0, h[1] / Puppet.UNIT, h[0] / Puppet.UNIT);
            stage.add(f, f.colours(), 0, one, open, 0, 0, 0, 0.6f);
        }
    }

    /** One with nobody in it, tipped so far forward. */
    private void helmet(Stage stage, double x, double y, double z, double yaw, float tipped) {
        Figure f = Helmet.figure();
        if (dark == null) {
            dark = Helmet.dark(f);
        }
        float away = (float) Math.sqrt(x * x + y * y + z * z);
        one[0].stand((float) x, (float) y, (float) z, (float) yaw, Puppet.UNIT).pitch(tipped);
        stage.add(f, dark, PlayView.lod(away), one, open, (float) x, (float) y + 0.2f, (float) z, 0.5f);
    }
}
