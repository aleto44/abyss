package com.example.abyss.world.water;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DriftTest {

    @Test
    void whatIsDrawnIsWhatIsStoodOn() {
        for (int nr : new int[]{2, Drift.LIMBS + 1}) {
            Drift.Shape s = Drift.shape(nr);
            List<Drift.Piece> pieces = s.pieces();
            int looks = 0;
            for (Drift.Piece p : pieces) {
                for (int x = 0; x < p.model().sizeX; x += 7) {
                    for (int z = 0; z < p.model().sizeZ; z += 3) {
                        short top = s.top((x + p.x() + 0.5) / 4, (z + p.z() + 0.5) / 4);
                        if (top != Drift.NONE) {
                            looks++;
                            assertTrue(p.model().cube(x, top - 1 - p.y(), z) != 0, "wood under one's feet");
                        }
                    }
                }
            }
            assertTrue(looks > 40, "found " + looks);
        }
    }

    @Test
    void noTwoAreAlikeAndNoneIsAPipe() {
        for (int nr = 0; nr < Drift.SHAPES; nr++) {
            Drift.Shape s = Drift.shape(nr);
            assertTrue(s.reach < Rafts.REACH, "shape " + nr + " reaches " + s.reach);
            if (s.kind == Drift.Kind.UPRIGHT) {
                continue;
            }
            Drift.Rod first = s.rods.getFirst();
            Drift.Rod last = s.rods.stream().filter(Drift.Rod::trunk).reduce((a, b) -> b).orElseThrow();
            assertTrue(first.r0() > last.r1() * 1.3, "it tapers");
            assertTrue(s.rods.stream().anyMatch(r -> !r.trunk()), "something of its limbs is left");
        }
    }

    @Test
    void itFloatsLow() {
        for (int nr = 0; nr < Drift.LIMBS + Drift.TRUNKS; nr++) {
            Drift.Shape s = Drift.shape(nr);
            short top = s.top(0, 0);
            assertTrue(top != Drift.NONE, "shape " + nr + " can be stood on in the middle");
            assertEquals(s.radius, top / 4.0 - s.sits, s.radius * 0.45, "shape " + nr + " out of the water");
        }
    }
}
