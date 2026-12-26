package com.example.abyss.render;

import com.example.abyss.world.air.Air;
import com.example.abyss.world.water.Drift;
import com.example.abyss.world.water.OceaniaSea;
import com.example.abyss.world.water.Rafts;

import java.util.ArrayList;
import java.util.List;


/**
 * Oceania's driftwood ({@link Rafts}), riding the waves: every frame each log in reach
 * is set at the water's height under it and tipped along its length with the swell
 * ({@link Rafts#pose}), and drawn as models ({@link ModelRenderer}) in the world's light.
 * <p>
 * They are drawn from the few shapes that {@link Drift} grows, so the wood of a whole sea costs a handful of meshes.
 * Near the camera (within {@value #NEAR} blocks) a log is in quarter
 * cubes like the terrain's fine blocks, in lengths of 40 blocks, every piece turned about the log's middle so they move as one.
 * Further off it is one model in whole-block cubes, as distant terrain would draw it.
 */
final class RaftRenderer {

    /** Logs closer than this (to their nearest point) are drawn in quarter cubes. */
    static final float NEAR = 160f;
    /** Logs further than this are not drawn. */
    static final float FAR = 1500f;
    /** How close to the height of their sea one comes before their shapes are made. */
    private static final float SOON = 6000f;

    private final Rafts rafts;
    private final ModelRenderer models;
    private boolean making;
    private final List<Rafts.Log> logs = new ArrayList<>();
    private final float[] pose = new float[2];
    private float gatheredX = Float.NaN;
    private float gatheredZ = Float.NaN;
    private float updatedTime = Float.NaN;
    private float updatedX;
    private float updatedY;
    private float updatedZ;

    RaftRenderer(long seed, Movers movers) {
        rafts = new Rafts(seed);
        models = new ModelRenderer(movers);
    }

    /** What pushes them about. */
    void wake(Rafts.Wake wake) {
        rafts.wake = wake;
    }

    /** Places the rafts for this frame, and adds them to its movers. */
    void gather(Camera camera, Air air) {
        update(camera, air);
        models.gather(camera);
    }

    private void update(Camera camera, Air air) {
        float cx = camera.position.x;
        float cy = camera.position.y;
        float cz = camera.position.z;
        float seconds = air.drawTime();
        if (seconds == updatedTime && cx == updatedX && cy == updatedY && cz == updatedZ) {
            return;
        }
        updatedTime = seconds;
        updatedX = cx;
        updatedY = cy;
        updatedZ = cz;
        List<ModelRenderer.Instance> out = models.instances();
        out.clear();
        if (!making && Math.abs(cy - OceaniaSea.LEVEL) < SOON) {
            making = true;
            // Meshed by a thread of their own when one comes near their sea, or here if one is wanted before.
            Thread maker = new Thread(() -> {
                for (int i = 0; i < Drift.SHAPES; i++) {
                    Drift.shape(i).pieces();
                }
            }, "rafts");
            maker.setDaemon(true);
            maker.setPriority(Thread.MIN_PRIORITY);
            maker.start();
        }
        if (Math.abs(cy - OceaniaSea.LEVEL) > FAR) {
            return;
        }
        // Gathered by where they rest: the tide moves them all.
        float k = Rafts.rests(cx, cz, seconds);
        if (Float.isNaN(gatheredX) || Math.abs(cx * k - gatheredX) > 150f || Math.abs(cz * k - gatheredZ) > 150f) {
            logs.clear();
            gatheredX = cx * k;
            gatheredZ = cz * k;
            rafts.floatingNear(gatheredX, gatheredZ, FAR * 1.12f + 300f, logs);
        }
        float strength = OceaniaSea.strength(air.wind, seconds);
        for (Rafts.Log place : logs) {
            Rafts.Log log = rafts.now(place, seconds);
            float dx = log.x() - cx;
            float dz = log.z() - cz;
            float centre = (float) Math.sqrt(dx * dx + dz * dz);
            float half = 0.5f * log.length();
            Drift.Shape looks = log.looks();
            float reach = looks.kind == Drift.Kind.UPRIGHT ? 48f : looks.reach + looks.beam;
            if (centre - reach > FAR) {
                continue;
            }
            Rafts.pose(log, seconds, strength, pose);
            if (!camera.frustum.sphereInFrustum(dx, pose[0] - cy, dz, reach)) {
                continue;
            }
            float along = Math.max(-half, Math.min(half, -(dx * log.dirX() + dz * log.dirZ())));
            float nx = log.x() + along * log.dirX() - cx;
            float nz = log.z() + along * log.dirZ() - cz;
            float ny = pose[0] + pose[1] * along - cy;
            boolean near = nx * nx + ny * ny + nz * nz < NEAR * NEAR;
            float yaw = (float) Math.toDegrees(log.angle());
            float tilt = (float) Math.toDegrees(Math.atan(pose[1]));
            if (near) {
                for (Drift.Piece p : looks.pieces()) {
                    place(out, p, log, pose[0], yaw, tilt, 0.25f);
                }
            } else {
                place(out, looks.far(), log, pose[0], yaw, tilt, 1f);
            }
        }
    }

    /** Has them drawn. */
    void show(Camera camera) {
        models.show(camera, FAR + 120f);
    }

    /** Has those within so many blocks cast their shadows into a cascade. */
    void cast(ShadowMap shadows, int cascade, float distance) {
        models.cast(shadows, cascade, distance);
    }

    private static void place(List<ModelRenderer.Instance> out, Drift.Piece piece, Rafts.Log log, float y, float yaw, float tilt, float scale) {
        ModelRenderer.Instance in = new ModelRenderer.Instance(piece.model(), log.x(), y, log.z(), yaw);
        in.tilt = tilt;
        in.pivotX = -piece.x();
        in.pivotY = -piece.y();
        in.pivotZ = -piece.z();
        in.scale = scale;
        out.add(in);
    }
}
