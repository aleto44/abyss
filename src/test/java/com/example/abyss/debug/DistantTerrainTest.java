package com.example.abyss.debug;

import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Everything the generators build near the player has to be in distant terrain too. If this fails
 * after adding something, teach its generator's {@code sampleCoarse} path to draw it at strides
 * over 1; {@code ./gradlew distant} prints what each spot shows near by and at each distance.
 */
@Order(1)
@Tag("slow")
class DistantTerrainTest {

    @Test
    void distantTerrainShowsWhatIsThereNearBy() {
        DistantAudit.Report report = DistantAudit.run(42L);
        assertTrue(report.findings().isEmpty(), () -> report.findings().size()
                + " things differ between near and distant terrain:\n"
                + String.join("\n", report.findings().stream().map(Object::toString).toList()));
        assertTrue(DistantAudit.unseen(report).isEmpty(), () -> "No spot shows " + DistantAudit.unseen(report)
                + ": add one to DistantAudit.NAMED, or the reason it needs none to UNSEEN");
    }
}
