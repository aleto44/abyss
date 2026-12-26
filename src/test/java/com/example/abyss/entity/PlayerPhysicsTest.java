package com.example.abyss.entity;

import com.example.abyss.world.World;
import com.example.abyss.world.chunk.Chunk;
import com.example.abyss.world.voxel.FineBlocks;
import com.example.abyss.world.voxel.VoxelType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PlayerPhysicsTest {

    /** Air world around the origin with a stone floor at y = 0 (top surface at y = 1). */
    private static World flatWorld() {
        World world = new World();
        for (int cx = -1; cx <= 1; cx++) {
            for (int cy = -1; cy <= 1; cy++) {
                for (int cz = -1; cz <= 1; cz++) {
                    world.putChunk(Chunk.uniform(cx, cy, cz, VoxelType.AIR));
                }
            }
        }
        for (int x = -20; x < 20; x++) {
            for (int z = -20; z < 20; z++) {
                world.setBlock(x, 0, z, VoxelType.STONE);
            }
        }
        return world;
    }

    private static void run(Player player, World world, PlayerInput input, int ticks) {
        for (int i = 0; i < ticks; i++) {
            player.tick(world, input, 1f / 60f);
        }
    }

    @Test
    void fallsAndLandsOnFloor() {
        World world = flatWorld();
        Player player = new Player(0.5, 10, 0.5);
        run(player, world, new PlayerInput(), 180);
        assertEquals(1.0, player.y, 1e-6);
        assertTrue(player.onGround);
    }

    @Test
    void wallStopsHorizontalMovement() {
        World world = flatWorld();
        for (int y = 1; y <= 3; y++) {
            for (int z = -5; z <= 5; z++) {
                world.setBlock(3, y, z, VoxelType.STONE);
            }
        }
        Player player = new Player(0.5, 1, 0.5);
        player.yaw = 0;
        PlayerInput input = new PlayerInput();
        input.forward = 1;
        run(player, world, input, 120);
        assertEquals(3 - Player.HALF_WIDTH, player.x, 1e-6);
    }

    @Test
    void walksUpOneBlockStepsWithoutJumping() {
        World world = flatWorld();
        for (int z = -5; z <= 5; z++) {
            for (int x = 2; x < 15; x++) {
                world.setBlock(x, 1, z, VoxelType.STONE);
            }
            for (int x = 5; x < 15; x++) {
                world.setBlock(x, 2, z, VoxelType.STONE);
            }
        }
        Player player = new Player(0.5, 1, 0.5);
        PlayerInput input = new PlayerInput();
        input.forward = 1;
        run(player, world, input, 120);
        assertEquals(3.0, player.y, 1e-6, "on top of the second step");
        assertTrue(player.x > 6);
        run(player, world, new PlayerInput(), 60);
        assertEquals(0f, player.stepOffset, 1e-3f, "the camera has caught up");
    }

    @Test
    void doesNotWalkUpTwoBlockWall() {
        World world = flatWorld();
        for (int z = -5; z <= 5; z++) {
            for (int y = 1; y <= 2; y++) {
                world.setBlock(3, y, z, VoxelType.STONE);
            }
        }
        Player player = new Player(0.5, 1, 0.5);
        PlayerInput input = new PlayerInput();
        input.forward = 1;
        run(player, world, input, 120);
        assertEquals(1.0, player.y, 1e-6);
        assertEquals(3 - Player.HALF_WIDTH, player.x, 1e-6);
    }

    @Test
    void canJumpOntoOneBlockStep() {
        World world = flatWorld();
        for (int z = -5; z <= 5; z++) {
            for (int x = 2; x < 10; x++) {
                world.setBlock(x, 1, z, VoxelType.STONE);
            }
        }
        Player player = new Player(0.5, 1, 0.5);
        PlayerInput input = new PlayerInput();
        input.forward = 1;
        input.jump = true;
        run(player, world, input, 10);
        input.jump = false;
        run(player, world, input, 80);
        assertEquals(2.0, player.y, 1e-6, "standing on top of the step");
        assertTrue(player.x > 2);
    }

    @Test
    void doesNotMoveWhileChunksAreMissing() {
        World world = new World();
        Player player = new Player(0.5, 10, 0.5);
        run(player, world, new PlayerInput(), 60);
        assertEquals(10.0, player.y, 1e-9);
        assertTrue(player.waitingForChunks);
    }

    @Test
    void raycastHitsFloorFromAbove() {
        World world = flatWorld();
        BlockRaycast.Hit hit = BlockRaycast.cast(world, 0.5, 2.6, 0.5, 0, -1, 0, 7);
        assertNotNull(hit);
        assertEquals(0, hit.y());
        assertEquals(1, hit.normalY());
        assertNull(BlockRaycast.cast(world, 0.5, 2.6, 0.5, 0, 1, 0, 7), "nothing above");
    }

    @Test
    void thingsFallAndLand() {
        World world = flatWorld();
        Body thing = new Body(0.4, 1.5, 0.5, 8, 0.5);
        for (int i = 0; i < 120; i++) {
            thing.tick(world, 1f / 60f);
        }
        assertEquals(1.0, thing.y, 1e-6);
        assertTrue(thing.onGround);
    }

    @Test
    void thingFallsWhenGroundIsDugOut() {
        World world = flatWorld();
        world.setBlock(0, -5, 0, VoxelType.STONE);
        Body thing = new Body(0.4, 1.5, 0.5, 1, 0.5);
        for (int i = 0; i < 30; i++) {
            thing.tick(world, 1f / 60f);
        }
        assertEquals(1.0, thing.y, 1e-6);
        world.setBlock(0, 0, 0, VoxelType.AIR);
        for (int i = 0; i < 120; i++) {
            thing.tick(world, 1f / 60f);
        }
        assertEquals(-4.0, thing.y, 1e-6, "on the stone further down");
    }

    @Test
    void flyingHoldsHeightAndWalkingFalls() {
        World world = flatWorld();
        Player player = new Player(0.5, 10, 0.5);
        player.flying = true;
        run(player, world, new PlayerInput(), 60);
        assertEquals(10.0, player.y, 1e-6);
        player.toggleFlying();
        assertFalse(player.flying);
        run(player, world, new PlayerInput(), 180);
        assertEquals(1.0, player.y, 1e-6);
        player.toggleFlying();
        assertTrue(player.flying);
    }

    @Test
    void walkingTurnsNoclipOff() {
        Player player = new Player(0.5, 10, 0.5);
        player.noclip = true;
        player.toggleFlying();
        assertFalse(player.flying);
        assertFalse(player.noclip);
    }

    @Test
    void doubleTapNeedsTwoQuickPresses() {
        DoubleTap tap = new DoubleTap();
        assertFalse(tap.press(1.0));
        assertTrue(tap.press(1.2));
        assertFalse(tap.press(1.3), "a third press starts a new pair");
        assertFalse(tap.press(2.0), "too slow");
        assertTrue(tap.press(2.25));
    }

    @Test
    void crouchingGoesUnderWhatIsLowAndStaysDownThere() {
        World world = flatWorld();
        byte[] roof = new byte[FineBlocks.CUBES];
        for (int sub = 0; sub < roof.length; sub++) {
            roof[sub] = sub >> 4 >= 1 ? VoxelType.STONE.id() : VoxelType.AIR.id(); // five quarters over the floor
        }
        for (int x = 3; x <= 8; x++) {
            for (int z = -5; z <= 5; z++) {
                world.restore(x, 2, z, VoxelType.FINE, roof);
            }
        }
        Player player = new Player(0.5, 1, 0.5);
        PlayerInput input = new PlayerInput();
        input.forward = 1;
        run(player, world, input, 90);
        assertTrue(player.x < 3, "too tall: " + player.x);
        input.descend = true;
        run(player, world, input, 120);
        assertTrue(player.x > 4 && player.soft, "under it: " + player.x);
        assertEquals(Player.LOW_HEIGHT, player.height, 1e-6);
        assertEquals(Player.LOW_EYES, player.eyes(), 1e-4);
        input.clear();
        run(player, world, input, 60);
        assertTrue(player.height <= 1.25 + 1e-6, "no room to stand up: " + player.height);
        input.forward = 1;
        run(player, world, input, 240);
        assertTrue(player.x > 9, "out: " + player.x);
        assertEquals(Player.HEIGHT, player.height, 1e-6);
        assertFalse(player.soft);
    }

    private static void roll(Player player, World world, PlayerInput input) {
        input.roll = true;
        run(player, world, input, 1);
        input.roll = false;
    }

    @Test
    void aRollGoesTheWayTheySteerAndNothingTouchesThemAtFirst() {
        World world = flatWorld();
        Player player = new Player(0.5, 1, 0.5);
        PlayerInput input = new PlayerInput();
        run(player, world, input, 5);
        input.strafe = 1; // along +z
        roll(player, world, input);
        input.clear();
        int safe = 0;
        int ticks = 1;
        while (player.rolling() && ticks < 200) {
            safe += player.untouchable() ? 1 : 0;
            run(player, world, input, 1);
            ticks++;
        }
        assertEquals(Player.ROLL, ticks / 60f, 0.05);
        assertEquals(Player.SAFE_TO - Player.SAFE_FROM, safe / 60f, 0.04);
        assertEquals(0.5, player.x, 0.01);
        assertTrue(player.z > 3.5 && player.z < 5.5, "so far: " + player.z);
        run(player, world, input, 60);
        assertEquals(Player.HEIGHT, player.height, 1e-6, "on their feet again");
    }

    @Test
    void inIronARollIsShortAndSlow() {
        World world = flatWorld();
        float[] far = new float[2];
        int[] ticks = new int[2];
        int[] safe = new int[2];
        for (int i = 0; i < 2; i++) {
            Player player = new Player(0.5, 1, 0.5);
            player.gifts.heavy = i;
            PlayerInput input = new PlayerInput();
            run(player, world, input, 5);
            input.strafe = 1;
            roll(player, world, input);
            input.clear();
            while (player.rolling() && ticks[i] < 200) {
                safe[i] += player.untouchable() ? 1 : 0;
                run(player, world, input, 1);
                ticks[i]++;
            }
            far[i] = (float) player.z - 0.5f;
        }
        assertTrue(far[1] < 0.8f * far[0] && far[1] > 0.5f * far[0], far[1] + " of " + far[0]);
        assertTrue(ticks[1] > ticks[0] + 4, ticks[1] + " of " + ticks[0]);
        assertTrue(safe[1] > 0 && safe[1] < safe[0], safe[1] + " of " + safe[0]);
    }

    @Test
    void theFirstTapsHopTurnsIntoTheRollAndTheKeyHeldIsNoOtherJump() {
        World world = flatWorld();
        Player player = new Player(0.5, 1, 0.5);
        PlayerInput input = new PlayerInput();
        run(player, world, input, 5);
        input.forward = 1;
        input.jump = true;
        run(player, world, input, 10);
        assertFalse(player.onGround);
        roll(player, world, input);
        assertTrue(player.rolling());
        run(player, world, input, 70);
        assertFalse(player.rolling());
        assertTrue(player.onGround, "Space is still down, and they stay on the ground");
        input.jump = false;
        run(player, world, input, 2);
        input.jump = true;
        run(player, world, input, 2);
        assertFalse(player.onGround, "pressed again they jump");
    }

    @Test
    void theThirdRollInARowIsAStumble() {
        World world = flatWorld();
        Player player = new Player(-10, 1, 0.5);
        PlayerInput input = new PlayerInput();
        run(player, world, input, 5);
        for (int i = 1; i <= 3; i++) {
            roll(player, world, input);
            assertTrue(player.rolling());
            assertEquals(i == 3, player.stumbling());
            boolean safe = false;
            while (player.rolling()) {
                run(player, world, input, 1);
                safe |= player.untouchable();
            }
            assertEquals(i != 3, safe);
            run(player, world, input, 6);
        }
        run(player, world, input, 90);
        roll(player, world, input);
        assertFalse(player.stumbling(), "rested");
    }

    @Test
    void nobodyRollsInTheAirOrFlying() {
        World world = flatWorld();
        Player player = new Player(0.5, 14, 0.5);
        PlayerInput input = new PlayerInput();
        run(player, world, input, 20);
        roll(player, world, input);
        assertFalse(player.rolling());
        player.flying = true;
        roll(player, world, input);
        assertFalse(player.rolling());
    }

    @Test
    void walkingBobsTheHeadAndStandingStops() {
        World world = flatWorld();
        Player player = new Player(0.5, 1, 0.5);
        run(player, world, new PlayerInput(), 10);
        assertEquals(0f, player.bobUp(1f), 1e-6, "no bob standing still");
        PlayerInput input = new PlayerInput();
        input.forward = 1;
        float lowest = 0;
        float side = 0;
        for (int i = 0; i < 120; i++) {
            player.tick(world, input, 1f / 60f);
            lowest = Math.min(lowest, player.bobUp(1f));
            side = Math.max(side, Math.abs(player.bobSide(1f)));
        }
        assertTrue(player.strideAmount > 0.9f, "walking speed: " + player.strideAmount);
        assertTrue(lowest < -0.04f, "the eyes dip between steps: " + lowest);
        assertTrue(side > 0.02f, "and sway: " + side);
        run(player, world, new PlayerInput(), 120);
        assertTrue(player.strideAmount < 0.01f, "fades out after stopping: " + player.strideAmount);
    }

    @Test
    void flyingSpeedCanBeTurnedUpAndDown() {
        World world = flatWorld();
        Player player = new Player(0.5, 5, 0.5);
        player.noclip = true;
        PlayerInput input = new PlayerInput();
        input.forward = 1;
        run(player, world, input, 60);
        assertEquals(Player.FLY_SPEED, player.vx, 0.1);
        input.sprint = true;
        run(player, world, input, 60);
        assertEquals(60, player.vx, 0.1);
        input.sprint = false;

        player.stepFlySpeed(3);
        run(player, world, input, 60);
        assertTrue(player.vx > Player.FLY_SPEED * 1.8f, "faster: " + player.vx);
        player.stepFlySpeed(-3);
        assertEquals(Player.FLY_SPEED, player.flySpeed(), 0.01);

        player.stepFlySpeed(100);
        assertEquals(Player.FLY_SPEED_MAX, player.flySpeed());
        input.sprint = true;
        run(player, world, input, 120);
        assertEquals(Player.FLY_FASTEST, player.vx, 1);
        player.stepFlySpeed(-100);
        assertEquals(Player.FLY_SPEED_MIN, player.flySpeed());
    }

    @Test
    void theFastestFlightStillStopsAtTheFloor() {
        World world = flatWorld();
        Player player = new Player(0.5, 25, 0.5);
        player.flying = true;
        player.setFlySpeed(Player.FLY_SPEED_MAX);
        PlayerInput input = new PlayerInput();
        input.descend = true;
        input.sprint = true;
        run(player, world, input, 60);
        assertEquals(1.0, player.y, 1e-6);
    }

    @Test
    void fastFlightBrakesBeforeMissingChunksAndGoesOnWhenTheyCome() {
        World world = new World();
        for (int cx = -1; cx <= 3; cx++) {
            putAir(world, cx);
        }
        Player player = new Player(0.5, 5, 5.5);
        player.flying = true;
        player.setFlySpeed(700);
        PlayerInput input = new PlayerInput();
        input.forward = 1;
        float before = 0;
        float hardest = 0;
        for (int i = 0; i < 200 && !player.waitingForChunks; i++) {
            run(player, world, input, 1);
            hardest = Math.max(hardest, before - player.vx);
            before = player.vx;
        }
        assertTrue(player.x < 128, "stays in what is loaded: " + player.x);
        assertTrue(player.vx <= 60, "slowed down on the way: " + player.vx);
        assertTrue(hardest < 350, "gently: " + hardest);
        for (int cx = 4; cx <= 20; cx++) {
            putAir(world, cx);
        }
        run(player, world, input, 40);
        assertTrue(player.vx > 200, "speeds up again: " + player.vx);
    }

    @Test
    void aFastSlantingFlightKeepsToItsStraightLine() {
        World world = new World();
        for (int cx = -1; cx <= 8; cx++) {
            for (int cy = -1; cy <= 8; cy++) {
                world.putChunk(Chunk.uniform(cx, cy, 0, VoxelType.AIR));
            }
        }
        // Blocks 6 off the way to either side. Moving a whole tick along y and then x would run into the upper ones.
        for (int i = 10; i < 200; i++) {
            world.setBlock(i - 6, i + 6, 15, VoxelType.STONE);
            world.setBlock(i + 6, i - 6, 15, VoxelType.STONE);
        }
        Player player = new Player(0.5, 0.5, 15.5);
        player.flying = true;
        player.setFlySpeed(Player.FLY_SPEED_MAX);
        PlayerInput input = new PlayerInput();
        input.forward = 1;
        input.jump = true;
        input.sprint = true;
        player.vx = player.vy = 2000;
        run(player, world, input, 3);
        assertTrue(player.x > 40, "flew on: " + player.x);
        assertEquals(player.x, player.y, 4, "along the slant");
    }

    @Test
    void theCourseLeadsWhereATurningFlightGoes() {
        World world = new World();
        Player player = new Player(0.5, 0.5, 0.5);
        player.flying = true;
        player.noclip = true;
        player.setFlySpeed(700);
        PlayerInput input = new PlayerInput();
        input.forward = 1;
        for (int i = 0; i < 60; i++) {
            player.yaw += 3; // 180 degrees a second
            run(player, world, input, 1);
        }
        Course course = new Course().from(player);
        for (int tick = 1; tick <= 12; tick++) {
            for (int part = 0; part < 10; part++) {
                course.advance(1 / 600.0);
            }
            player.yaw += 3;
            run(player, world, input, 1);
            double off = Math.sqrt(Math.pow(course.x - player.x, 2) + Math.pow(course.z - player.z, 2));
            // ChunkStreamer loads 4 blocks to each side, and 150 more per second ahead: half of that at most.
            assertTrue(off < 4 + 75 * tick / 60.0, "off by " + off + " after " + tick + " ticks");
        }
    }

    private static void putAir(World world, int cx) {
        for (int cy = -1; cy <= 1; cy++) {
            for (int cz = -1; cz <= 1; cz++) {
                world.putChunk(Chunk.uniform(cx, cy, cz, VoxelType.AIR));
            }
        }
    }

    @Test
    void flyingDoesNotBob() {
        World world = flatWorld();
        Player player = new Player(0.5, 5, 0.5);
        player.flying = true;
        PlayerInput input = new PlayerInput();
        input.forward = 1;
        run(player, world, input, 60);
        assertEquals(0f, player.strideAmount, 1e-6);
    }

    @Test
    void hardLandingDipsTheEyes() {
        World world = flatWorld();
        Player player = new Player(0.5, 12, 0.5);
        float deepest = 0;
        for (int i = 0; i < 120; i++) {
            player.tick(world, new PlayerInput(), 1f / 60f);
            deepest = Math.min(deepest, player.stepOffset);
        }
        assertTrue(deepest < -0.05f, "dipped: " + deepest);
        assertTrue(player.stepOffset > -0.01f, "and sprang back: " + player.stepOffset);
    }

    @Test
    void whoClimbsAWallWithTheirHandsGetsOverTheTopOfIt() {
        World world = flatWorld();
        for (int x = 3; x < 12; x++) {
            for (int y = 1; y <= 9; y++) {
                for (int z = -5; z <= 5; z++) {
                    world.setBlock(x, y, z, VoxelType.STONE);
                }
            }
        }
        Player player = new Player(2.5, 1, 0.5);
        player.gifts.grip = 0.6f;
        PlayerInput input = new PlayerInput();
        input.forward = 1;
        input.jump = true;
        for (int i = 0; i < 60 * 12 && player.y < 9.99; i++) {
            player.tick(world, input, 1f / 60f);
        }
        input.jump = false;
        run(player, world, input, 40);
        assertEquals(10, player.y, 1e-3, "on top");
        assertTrue(player.x > 3, "and off the wall: " + player.x);
        assertTrue(player.onGround);
    }

    @Test
    void whoSwimsToAnEdgeLevelWithTheWaterGetsOutThereAndNotUpAWall() {
        for (int over = 0; over <= 2; over += 2) {
            World world = flatWorld();
            for (int x = -4; x < 12; x++) {
                for (int y = 1; y <= 6; y++) {
                    for (int z = -5; z <= 5; z++) {
                        world.setBlock(x, y, z, x < 3 ? VoxelType.WATER : VoxelType.STONE);
                        if (x >= 3 && y <= over) {
                            world.setBlock(x, 6 + y, z, VoxelType.STONE);
                        }
                    }
                }
            }
            Player player = new Player(0.5, 5, 0.5);
            PlayerInput input = new PlayerInput();
            input.forward = 1;
            input.jump = true;
            for (int i = 0; i < 240 && !(player.x > 3.3 && player.onGround); i++) {
                player.tick(world, input, 1f / 60f);
            }
            if (over == 0) {
                assertTrue(player.x > 3 && player.y > 6.99, "out on the bank: " + player.x + ", " + player.y);
            } else {
                assertTrue(player.x < 3, over + " it is a wall: " + player.x + ", " + player.y);
            }
        }
    }

    /** How hard somebody comes against the first thing in their way, who glides so steeply down and folds their wing so many ticks before it. */
    private static float comesDown(World world, float grown, double pitch, double fast, int folds) {
        float hard = 0;
        // The first time to see when it is.
        int when = Integer.MAX_VALUE;
        for (int k = 0; k < 2; k++) {
            double down = Math.sin(Math.toRadians(-pitch)) * fast;
            Player player = new Player(-18.5, 1 + Math.max(4, down * 0.6), 0.5);
            player.gifts.membrane = grown;
            player.pitch = (float) pitch;
            player.vx = (float) (Math.cos(Math.toRadians(pitch)) * fast);
            player.vy = (float) -down;
            PlayerInput input = new PlayerInput();
            input.jump = true;
            hard = 0;
            for (int i = 0; i < 240 && hard == 0; i++) {
                input.jump = i < when;
                run(player, world, input, 1);
                hard = player.landed;
                if (hard > 0 && when == Integer.MAX_VALUE) {
                    when = i - folds;
                }
            }
        }
        return hard;
    }

    private static final float HURTS = (float) Math.sqrt(2 * Body.GRAVITY * 5.6);
    private static final float BREAKS = (float) Math.sqrt(2 * Body.GRAVITY * 9.6);
    private static final float KILLS = (float) Math.sqrt(2 * Body.GRAVITY * 36.6);

    @Test
    void whoComesDownGlidingIsOnlyHurtOutOfADive() {
        World world = flatWorld();
        assertTrue(comesDown(world, 1, -15, 28, 0) < HURTS);
        assertTrue(comesDown(world, 1, -30, 37, 0) < HURTS);
        assertTrue(comesDown(world, 1, -40, 42, 0) < HURTS);
        assertTrue(comesDown(world, 1, -30, 37, 8) < HURTS, "let go of a moment before");
        assertTrue(comesDown(world, 1, -40, 42, 8) < BREAKS, "let go of a moment before, and steep");
        assertTrue(comesDown(world, 0.25f, -30, 37, 0) < HURTS, "with a young one");
        float dive = comesDown(world, 1, -88, 50, 0);
        assertTrue(dive > HURTS * 1.4 && dive < KILLS, "straight down " + dive);
    }

    @Test
    void aLedgeInTheWayOfAGlideBreaksNoLegs() {
        World world = flatWorld();
        for (int y = 1; y < 30; y++) {
            for (int z = -5; z <= 5; z++) {
                world.setBlock(-6, y, z, VoxelType.STONE);
            }
        }
        float hard = comesDown(world, 1, -20, 31, 0);
        assertTrue(hard > 0 && hard < HURTS, "flew into it at " + hard);
    }

    @Test
    void aWingThatIsNotSpreadHelpsNobody() {
        World world = flatWorld();
        Player player = new Player(0.5, 13, 0.5);
        player.gifts.membrane = 1;
        float hard = 0;
        for (int i = 0; i < 240 && hard == 0; i++) {
            run(player, world, new PlayerInput(), 1);
            hard = player.landed;
        }
        assertEquals(Math.sqrt(2 * Body.GRAVITY * 12), hard, 1);
    }

    @Test
    void seenFromBehindTheyDoNotTurnAboutInADiveStraightDown() {
        World world = new World();
        for (int cy = -20; cy <= 1; cy++) {
            for (int cx = -1; cx <= 1; cx++) {
                for (int cz = -1; cz <= 1; cz++) {
                    world.putChunk(Chunk.uniform(cx, cy, cz, VoxelType.AIR));
                }
            }
        }
        Player player = new Player(0.5, 20, 0.5);
        player.yaw = 30;
        player.pitch = -89.5f;
        player.gifts.membrane = 1;
        player.setTurnsWithMoves(true);
        PlayerInput input = new PlayerInput();
        input.jump = true;
        run(player, world, input, 30);
        for (int i = 0; i < 300; i++) {
            run(player, world, input, 1);
            assertEquals(Gifts.Way.GLIDE, player.gifts.way);
            assertEquals(player.facing(0), player.facing(1), 0.5, "turned in one tick");
        }
    }
}
