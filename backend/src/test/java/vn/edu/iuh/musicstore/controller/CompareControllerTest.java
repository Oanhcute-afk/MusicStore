package vn.edu.iuh.musicstore.controller;

import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import vn.edu.iuh.musicstore.ai.AiAssistantService;
import vn.edu.iuh.musicstore.service.CatalogService;
import vn.edu.iuh.musicstore.service.CurrentUser;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class CompareControllerTest {
    private final CatalogService catalog = mock(CatalogService.class);
    private final AiAssistantService ai = mock(AiAssistantService.class);
    private final CurrentUser current = mock(CurrentUser.class);
    private final CompareController controller = new CompareController(catalog, ai, current);
    private final String guest = UUID.randomUUID().toString();

    @Test
    void differentCategoriesReachAiWithAllThreeProducts() {
        List<Map<String, Object>> facts = List.of(Map.of("id", 1L, "comparisonGroup", "2:piano dien"),
            Map.of("id", 2L, "comparisonGroup", "1:guitar acoustic"),
            Map.of("id", 3L, "comparisonGroup", "3:keyboard"));
        for (var fact : facts)
            when(catalog.detail((Long) fact.get("id"))).thenReturn(fact);
        var expected = Map. < String, Object > of("productIds", List.of(1L, 2L, 3L));
        when(ai.compareVerified(eq(facts), eq("guest:" + guest))).thenReturn(expected);
        assertEquals(expected, controller.compare(new CompareController.Selection(List.of(1L, 2L, 3L)), guest));
        verify(ai).compareVerified(eq(facts), eq("guest:" + guest));
    }

    @Test
    void invalidSelectionsNeverReachAi() {
        for (List<Long> ids : List.of(List.of(1L), List.of(1L, 1L), List.of(1L, 2L, 3L, 4L), List.of(1L, 0L),
            Arrays.asList(1L, null)))
            assertThrows(ResponseStatusException.class, () -> controller.compare(new CompareController.Selection(ids),
                guest));
        verifyNoInteractions(ai, catalog);
    }
}
