package com.example.abyss.world.air;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AirClockTest {

    @Test
    void drawingFallsBetweenTheLastTwoTicks() {
        Air air = new Air(1L);
        air.setTime(10f);
        air.tick(0.5f);
        assertEquals(10.5f, air.time(), 1e-5f);
        assertEquals(10.5f, air.drawTime(), 1e-5f, "right after a tick, its moment");
        air.frame(0.25f);
        assertEquals(10.125f, air.drawTime(), 1e-5f);
        assertEquals(10.5f, air.time(), 1e-5f, "drawing doesn't move the simulation");
    }

    @Test
    void drawingCarriesOnAcrossTheHour() {
        Air air = new Air(1L);
        air.setTime(Air.WRAP - 0.1f);
        air.tick(0.2f);
        air.frame(0.75f);
        assertEquals(0.05f, air.drawTime(), 1e-3f);
    }

    @Test
    void settingTheTimeHoldsDrawingThereToo() {
        Air air = new Air(1L);
        air.tick(3f);
        air.setTime(10f);
        air.frame(0.5f);
        assertEquals(10f, air.drawTime(), 1e-6f);
    }
}
