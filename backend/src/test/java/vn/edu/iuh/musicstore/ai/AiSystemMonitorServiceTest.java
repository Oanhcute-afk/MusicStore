package vn.edu.iuh.musicstore.ai;

import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AiSystemMonitorServiceTest {
    @Test
    void disabledBeansAreNotReportedAsConnected() {
        var ai = mock(AiAssistantService.class);
        var semantic = mock(SemanticCatalogService.class);
        when(semantic.monitoring()).thenReturn(new VectorSyncTelemetry().view(false));
        var service = new AiSystemMonitorService(ai, semantic);
        try {
            var data = service.status();
            assertEquals("DISABLED", ((AiSystemMonitorService.Probe) data.get("gemini")).status());
            assertEquals("DISABLED", ((AiSystemMonitorService.Probe) data.get("vector")).status());
            verify(ai, never()).probeGemini();
            verify(semantic, never()).probeRedis();
        } finally {
            service.stop();
        }
    }

    @Test
    void probeRunsAndSkipsVectorIfRedisFails() throws Exception {
        var ai = mock(AiAssistantService.class);
        var semantic = mock(SemanticCatalogService.class);
        when(ai.enabled()).thenReturn(true);
        when(ai.probeGemini()).thenReturn("gemini-test-metadata");
        when(semantic.enabled()).thenReturn(true);
        when(semantic.redisConfigured()).thenReturn(true);
        when(semantic.monitoring()).thenReturn(new VectorSyncTelemetry().view(false));
        doThrow(new IllegalStateException("secret example")).when(semantic).probeRedis();
        var service = new AiSystemMonitorService(ai, semantic);
        try {
            assertEquals("NOT_CHECKED", ((AiSystemMonitorService.Probe) service.status().get("gemini")).status());
            service.requestProbe();
            long deadline = System.nanoTime() + java.util.concurrent.TimeUnit.SECONDS.toNanos(3);
            while (Boolean.TRUE.equals(service.status().get("checking")) && System.nanoTime() < deadline)
                Thread.sleep(10);
            var data = service.status();
            assertFalse((Boolean) data.get("checking"));
            assertEquals("UP", ((AiSystemMonitorService.Probe) data.get("gemini")).status());
            assertEquals("gemini-test-metadata", data.get("responseModel"));
            assertEquals("ERROR", ((AiSystemMonitorService.Probe) data.get("redis")).status());
            assertEquals("SKIPPED", ((AiSystemMonitorService.Probe) data.get("vector")).status());
            assertFalse(data.toString().contains("secret example"));
            verify(semantic, never()).probeVectorSearch();
            assertThrows(ResponseStatusException.class, service::requestProbe);
        } finally {
            service.stop();
        }
    }
}
