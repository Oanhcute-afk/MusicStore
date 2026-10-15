package vn.edu.iuh.musicstore.ai;

import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class AiRequestTraceTest {
    @Test
    void actualSourcesOnly() {
        try (var t = AiRequestTrace.begin()) {
            AiRequestTrace.catalog();
            AiRequestTrace.attempted();
            AiRequestTrace.failed("TIMEOUT");
            assertEquals(List.of("MARIADB"), t.sources());
            assertEquals("TIMEOUT", t.outcome(true));
        }
        assertNull(AiRequestTrace.current());
    }

    @Test
    void cachedIsNotNewProviderCall() {
        try (var t = AiRequestTrace.begin()) {
            AiRequestTrace.catalog();
            AiRequestTrace.cached();
            assertFalse(t.calledGemini());
            assertEquals(List.of("MARIADB", "GEMINI_CACHED"), t.sources());
        }
    }

    @Test
    void modelIdentifiersDoNotAbsorbBudget() {
        assertEquals(java.util.Set.of("f310"), AiAssistantService.modelTokens("yamaha f310 duoi 4 trieu"));
        assertEquals(java.util.Set.of("p225"), AiAssistantService.modelTokens("p-225"));
        assertTrue(AiAssistantService.modelTokens("piano dien duoi 15 trieu").isEmpty());
    }
}
