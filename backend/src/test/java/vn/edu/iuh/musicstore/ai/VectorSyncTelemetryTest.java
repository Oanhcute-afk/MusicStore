package vn.edu.iuh.musicstore.ai;

import org.junit.jupiter.api.Test;
import java.time.Instant;
import static org.junit.jupiter.api.Assertions.*;

class VectorSyncTelemetryTest {
    @Test
    void unknownCountsAndBoundedHistory() {
        var log = new VectorSyncTelemetry();
        assertNull(log.view(false).counts());
        assertEquals("NOT_CHECKED", log.view(false).status());
        log.progress(80, 75, 2);
        assertEquals(5, log.view(true).counts().pending());
        assertTrue(log.view(true).busy());
        log.finish("AUTO", Instant.now(), 0, 0, 0, null);
        assertTrue(log.view(false).history().isEmpty());
        for (int i = 0; i < 35; i++)
            log.finish("MANUAL", Instant.now(), i, 0, 0, null);
        assertEquals(30, log.view(false).history().size());
        assertEquals(34, log.view(false).history().get(0).added());
        log.finish("AUTO", Instant.now(), 0, 0, 0, "IllegalStateException");
        assertEquals("ERROR", log.view(false).status());
        assertEquals("IllegalStateException", log.view(false).lastRun().errorCode());
    }
}
