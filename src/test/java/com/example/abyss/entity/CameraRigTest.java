package com.example.abyss.entity;

import com.badlogic.gdx.math.Vector3;
import com.example.abyss.world.World;
import com.example.abyss.world.chunk.Chunk;
import com.example.abyss.world.voxel.VoxelType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CameraRigTest {

    private static final float FRAME = 1f / 60f;
    /** How high the pivot is over the feet. */
    private static final double PIVOT = Player.EYE_HEIGHT + CameraRig.ABOVE_EYES;

    private final World world = world();
    private final Player player = new Player(0.5, 1, 0.5);
    private final PlayerInput input = new PlayerInput();
    private final CameraRig rig = new CameraRig();

    /** Air with a stone floor whose top is at y = 1. */
    private static World world() {
        World world = new World();
        for (int cx = -3; cx <= 3; cx++) {
            for (int cy = -1; cy <= 1; cy++) {
                for (int cz = -3; cz <= 3; cz++) {
                    world.putChunk(Chunk.uniform(cx, cy, cz, cy < 0 ? VoxelType.STONE : VoxelType.AIR));
                }
            }
        }
        for (int x = -96; x < 96; x++) {
            for (int z = -96; z < 96; z++) {
                world.setBlock(x, 0, z, VoxelType.STONE);
            }
        }
        return world;
    }

    private void wall(int x) {
        for (int y = 1; y < 12; y++) {
            for (int z = -12; z <= 12; z++) {
                world.setBlock(x, y, z, VoxelType.STONE);
            }
        }
    }

    private void frames(int n) {
        for (int i = 0; i < n; i++) {
            player.tick(world, input, FRAME);
            rig.update(world, player, 1, FRAME);
        }
    }

    private Vector3 dir() {
        double yaw = Math.toRadians(player.yaw);
        double pitch = Math.toRadians(player.pitch);
        return new Vector3((float) (Math.cos(pitch) * Math.cos(yaw)), (float) Math.sin(pitch), (float) (Math.cos(pitch) * Math.sin(yaw)));
    }

    private Vector3 eye() {
        return new Vector3((float) player.x, (float) (player.y + Player.EYE_HEIGHT), (float) player.z);
    }

    @Test
    void standsBehindAndOverTheHead() {
        frames(2);
        assertEquals(0.5 - CameraRig.LENGTH, rig.x, 1e-6);
        assertEquals(1 + PIVOT, rig.y, 1e-3);
        assertEquals(0.5, rig.z, 1e-6);
        assertEquals(0, rig.fade);
        assertEquals(CameraRig.FOV, rig.fov);
    }

    @Test
    void trailsALittleAndCatchesUp() {
        frames(2);
        input.forward = 1;
        input.sprint = true;
        frames(60);
        double behind = player.x - rig.x - CameraRig.LENGTH;
        assertEquals(Player.SPRINT_SPEED / CameraRig.FOLLOW, behind, 0.02);
        input.clear();
        frames(60);
        assertEquals(CameraRig.LENGTH, player.x - rig.x, 1e-3);
    }

    @Test
    void theWheelTakesItOutAsFarAsItGoesAndInToTheirEyes() {
        frames(2);
        for (int i = 0; i < 30; i++) {
            assertTrue(rig.zoom(1));
        }
        frames(120);
        assertEquals(CameraRig.FURTHEST, player.x - rig.x, 1e-3);
        int notches = 0;
        while (rig.zoom(-1)) {
            notches++;
        }
        assertTrue(notches > 5 && notches < 15, notches + " notches");
        frames(120);
        assertEquals(CameraRig.NEAREST, player.x - rig.x, 1e-3);
        assertEquals(0, rig.fade, "all of them is still seen");
    }

    @Test
    void trailsTheSameAtAnyFrameRate() {
        double[] behind = new double[2];
        for (int rate = 0; rate < 2; rate++) {
            CameraRig r = new CameraRig();
            Player p = new Player(0.5, 1, 0.5);
            p.onGround = true;
            int steps = rate == 0 ? 12 : 60;
            r.update(world, p, 1, 0);
            for (int i = 1; i <= steps; i++) {
                p.x = p.prevX = 0.5 + 3.0 * i / steps;
                r.update(world, p, 1, 0.4f / steps);
            }
            behind[rate] = p.x - r.x;
        }
        assertEquals(behind[0], behind[1], 1e-4);
    }

    @Test
    void neverFallsFarBehind() {
        frames(2);
        for (int i = 0; i < 20; i++) {
            player.x += 2;
            player.prevX = player.x;
            rig.update(world, player, 1, FRAME);
        }
        assertTrue(player.x - rig.x <= CameraRig.LENGTH + CameraRig.TRAILS_MOST + 1e-6);
    }

    @Test
    void aWallBehindPullsItInAndThePlayerFades() {
        frames(2);
        wall(-1); // its face is half a block behind their middle
        frames(1);
        assertTrue(rig.x > CameraBoom.RADIUS - 1e-6, "before the wall at once: " + rig.x);
        assertEquals(1, rig.fade, 0.05);
        for (int y = 1; y < 12; y++) {
            for (int z = -12; z <= 12; z++) {
                world.setBlock(-1, y, z, VoxelType.AIR);
            }
        }
        frames(120);
        assertEquals(0, rig.fade);
        assertEquals(0.5 - CameraRig.LENGTH, rig.x, 0.01);
    }

    @Test
    void theCameraIsNeverInRock() {
        wall(-3);
        for (int x = -12; x < 30; x++) {
            for (int z = -12; z <= 12; z++) {
                world.setBlock(x, 3, z, VoxelType.STONE); // a passage two blocks high
            }
        }
        input.forward = 1;
        for (int i = 0; i < 400; i++) {
            player.yaw += 3.7f;
            player.pitch = 80 * (float) Math.sin(i * 0.11);
            input.jump = i % 50 < 5;
            frames(1);
            assertFalse(Body.overlapsSolid(world, rig.x - 0.1, rig.y - 0.1, rig.z - 0.1, rig.x + 0.1, rig.y + 0.1, rig.z + 0.1), "frame " + i);
        }
    }

    @Test
    void theViewWidensWithSpeed() {
        input.forward = 1;
        frames(120);
        assertEquals(CameraRig.FOV, rig.fov, 0.1, "not at a walk");
        input.sprint = true;
        frames(120);
        assertEquals(CameraRig.FOV_FAST, rig.fov, 0.1, "at a sprint");
        input.clear();
        frames(120);
        assertEquals(CameraRig.FOV, rig.fov, 0.1);
        input.jump = true;
        for (int i = 0; i < 100; i++) {
            frames(1);
            assertEquals(CameraRig.FOV, rig.fov, 0.1, "not for a jump");
        }
        player.vy = -40;
        assertEquals(1, CameraRig.speed(player), "falling fast");
    }

    @Test
    void aimsAtWhatIsUnderTheMiddleOfTheScreen() {
        wall(4);
        player.pitch = -8;
        frames(2);
        Vector3 dir = dir();
        Vector3 from = new Vector3();
        Vector3 look = new Vector3();
        Vector3 eye = eye();
        rig.aim(world, eye, dir, 48, from, look);
        // Where the camera's own line meets the wall at x = 4.
        double t = (4 - rig.x) / dir.x;
        double s = (4 - eye.x) / look.x;
        assertEquals(rig.y + dir.y * t, eye.y + look.y * s, 1e-3);
        assertEquals(rig.z + dir.z * t, eye.z + look.z * s, 1e-3);
        assertEquals(1, look.len(), 1e-5);
        assertTrue(from.x > eye.x - 0.2f, "nothing behind them is in the way");
    }

    @Test
    void whatIsBetweenTheCameraAndThePlayerIsNotAimedAt() {
        frames(2);
        world.setBlock(-3, 3, 0, VoxelType.STONE); // the camera is past it: put there only now
        wall(4);
        Vector3 from = new Vector3();
        Vector3 look = new Vector3();
        rig.aim(world, eye(), dir(), 48, from, look);
        assertTrue(look.x > 0.9f, "past the block, at the wall");
        assertTrue(from.x > 0, "from beside them");
    }

    @Test
    void theBodyTurnsTheWayItGoesAndStaysSo() {
        player.setTurnsWithMoves(true);
        frames(2);
        input.forward = -1;
        frames(60);
        assertEquals(180, Math.abs(player.facing(1)), 0.5, "walking back, they face the camera");
        input.clear();
        player.yaw = 40;
        frames(60);
        assertEquals(180, Math.abs(player.facing(1)), 0.5, "standing, they stay as they were");
        input.strafe = 1;
        frames(60);
        assertEquals(0, Math.IEEEremainder(player.facing(1) - 130, 360), 0.5, "to the right of the view");
    }

    @Test
    void theBodyTurnsTheShortWayRound() {
        player.setTurnsWithMoves(true);
        input.forward = 1;
        player.yaw = 170;
        frames(60);
        player.yaw = 190;
        frames(1);
        float first = player.facing(1);
        assertTrue(first > 170 && first < 190, "not at once, and not through 0: " + first);
        player.yaw = 170 + 720; // turned round and round
        frames(1);
        assertTrue(Math.abs(player.facing(1) - first) < 20);
    }

    @Test
    void aBlowTurnsThemToWhatTheyAimAt() {
        player.setTurnsWithMoves(true);
        input.forward = -1;
        frames(60);
        Vector3 dir = dir();
        player.aimAt(dir.x, dir.y, dir.z);
        player.faceAim(0.5f);
        frames(28);
        assertEquals(0, Math.IEEEremainder(player.facing(1), 360), 2);
        frames(60);
        assertEquals(180, Math.abs(Math.IEEEremainder(player.facing(1), 360)), 1, "and back to where they go");
    }

    @Test
    void throughTheirOwnEyesTheBodyFacesTheLook() {
        input.strafe = 1;
        player.yaw = 33;
        frames(20);
        assertEquals(33, player.facing(0.5f));
        assertEquals(33, player.aimYaw());
    }
}
