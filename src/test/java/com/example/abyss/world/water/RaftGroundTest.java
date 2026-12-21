package com.example.abyss.world.water;

import com.example.abyss.world.MovingGround;
import com.example.abyss.world.air.Air;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RaftGroundTest {

    private static final double HW = 0.3;
    private final Air air = new Air(42L);
    private final RaftGround ground = new RaftGround(new Rafts(42L), air.wind);

    private static Rafts.Log aLog() {
        List<Rafts.Log> logs = new ArrayList<>();
        new Rafts(42L).floatingNear(0f, -3000f, 1500f, logs);
        return logs.getFirst();
    }

    private float pose(Rafts.Log log, float t) {
        float[] pose = new float[2];
        Rafts.pose(log, t, OceaniaSea.strength(air.wind, t), pose);
        return pose[0];
    }

    @Test
    void theTopIsTheDrawnCubesTop() {
        Rafts.Log log = aLog();
        float t = 50f;
        double top = ground.top(log, log.x(), log.z(), HW, t);
        // The quarter cubes' top over the axis: within a quarter cube of the ideal rod's.
        assertEquals(pose(log, t) + log.radius(), top, 0.26);
        // On whole quarters, as the cubes are (the log tips a little, so allow a hair).
        double up = (top - pose(log, t)) * 4;
        assertEquals(Math.round(up), up, 0.05);
    }

    @Test
    void floorFindsOnlyWhatIsInReach() {
        Rafts.Log log = aLog();
        float t = 50f;
        double top = ground.top(log, log.x(), log.z(), HW, t);
        MovingGround.Contact c = new MovingGround.Contact();
        assertTrue(ground.floor(log.x(), log.z(), HW, top - 0.3, top + 0.3, t, c));
        assertEquals(log, c.piece);
        assertEquals(top, c.top, 1e-9);
        assertFalse(ground.floor(log.x(), log.z(), HW, top + 0.5, top + 2, t, c), "nothing above the top");
        assertFalse(ground.floor(log.x(), log.z(), HW, top - 3, top - 1, t, c), "too high to step onto");
    }

    @Test
    void theFlanksAreTooSteepToStandOn() {
        Rafts.Log log = aLog();
        float t = 50f;
        double r = log.radius();
        double nx = -Math.sin(log.angle());
        double nz = Math.cos(log.angle());
        // Footprint well onto the round top: stands. Footprint only touching the flank: doesn't.
        assertFalse(Double.isNaN(ground.top(log, log.x() + nx * 0.5 * r, log.z() + nz * 0.5 * r, HW, t)));
        double flank = r * 0.95 + HW * 1.5;
        assertTrue(Double.isNaN(ground.top(log, log.x() + nx * flank, log.z() + nz * flank, HW, t)));
        assertTrue(Double.isNaN(ground.top(log, log.x() + nx * (r + 2), log.z() + nz * (r + 2), HW, t)), "beside it");
    }

    @Test
    void aBoxInTheFlankIsPushedOutSideways() {
        Rafts.Log log = aLog();
        float t = 50f;
        double r = log.radius();
        double nx = -Math.sin(log.angle());
        double nz = Math.cos(log.angle());
        double axis = pose(log, t);
        double x = log.x() + nx * (r + 0.1); // its middle beside the log, its side in the wood
        double z = log.z() + nz * (r + 0.1);
        double[] out = new double[3];
        assertTrue(ground.pushOut(x, axis - 0.9, z, HW, 1.8, null, t, out));
        assertEquals(0, out[1], 1e-9, "not up or down");
        double away = out[0] * nx + out[2] * nz;
        assertTrue(away > 0.15, "out the way it came: " + away);
        assertFalse(ground.pushOut(x + out[0], axis - 0.9, z + out[2], HW, 1.8, null, t, out), "clear after");
    }

    @Test
    void aBoxUnderALogIsPushedDown() {
        Rafts.Log log = aLog();
        float t = 50f;
        double axis = pose(log, t);
        double[] out = new double[3];
        double feet = axis - log.radius() - 1.8 + 0.2; // head 0.2 into its underside
        assertTrue(ground.pushOut(log.x(), feet, log.z(), HW, 1.8, null, t, out));
        assertEquals(-0.2, out[1], 0.02);
        assertEquals(0, out[0], 1e-9);
    }

    @Test
    void whatABodyStandsOnIsNotPushed() {
        Rafts.Log log = aLog();
        float t = 50f;
        double top = ground.top(log, log.x(), log.z(), HW, t);
        double[] out = new double[3];
        assertFalse(ground.pushOut(log.x(), top - 0.01, log.z(), HW, 1.8, log, t, out));
    }
}
