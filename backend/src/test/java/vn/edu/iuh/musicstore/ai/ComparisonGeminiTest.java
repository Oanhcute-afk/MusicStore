package vn.edu.iuh.musicstore.ai;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.ObjectProvider;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.anyString;

/** No network or secrets: verifies coverage, retry and fallback for each selection. */
class ComparisonGeminiTest {
    private final Map<String, Object> a = Map.of("id", 74L, "name", "Korg B2", "price", 10710000, "stock",
        12);
    private final Map<String, Object> b = Map.of("id", 42L, "name", "Yamaha YDP-145", "price", 22410000, "stock",
        5);
    private final Map<String, Object> c = Map.of("id", 75L, "name", "Kawai ES120", "price", 14310000, "stock",
        10);
    private final List<Map<String, Object>> selected = List.of(a, b);

    @SuppressWarnings("unchecked")
    private AiAssistantService service(ChatClient comparison, boolean enabled) {
        ObjectProvider<ChatClient.Builder> provider = mock(ObjectProvider.class);
        if (enabled) {
            ChatClient.Builder normal = mock(ChatClient.Builder.class), isolated = mock(ChatClient.Builder.class);
            when(provider.getIfAvailable()).thenReturn(normal);
            when(normal.clone()).thenReturn(isolated);
            when(normal.build()).thenReturn(mock(ChatClient.class));
            when(isolated.build()).thenReturn(comparison);
        }
        return new AiAssistantService(provider, null, null, null, null, null, enabled);
    }

    static String fullAnswer(List<Map<String, Object>> products) {
        StringBuilder s = new StringBuilder();
        for (var p : products)
            s.append("[[MODEL_").append(p.get("id")).append("]]\n")
                .append(p.get("name")).append(": Phân tích riêng dựa trên giá bán và tồn kho, đối chiếu thông số thực tế và nhu cầu sử dụng. ")
                .append("Chưa đủ dữ liệu để kết luận chất âm hay độ bền.\n");
        return s.append("[[DIFFERENCES]]\nĐối chiếu mức giá và tính năng dựa trên catalog, không suy diễn thông số chưa được cung cấp.\n")
            .append("[[RECOMMENDATION]]\nCần cân nhắc ngân sách, trình độ và nhu cầu luyện tập trước khi lựa chọn mẫu nhạc cụ.\n")
            .append("[[BEFORE_BUYING]]\nNên nghe thử, kiểm tra phụ kiện đi kèm và đối chiếu chính sách bảo hành của từng mẫu.\n")
            .toString();
    }

    @Test
    void disabledGeminiStillReturnsAdviceForAllThree() {
        var result = service(null, false).compareVerified(List.of(a, b, c), "test");
        assertEquals("catalog-fallback", result.get("mode"));
        assertEquals("disabled", result.get("reason"));
        assertEquals(List.of(74L, 42L, 75L), result.get("productIds"));
        assertTrue(result.get("reply").toString().contains("Kawai ES120"));
    }

    @Test
    void sameSessionChangingFromTwoToThreeUsesNewSelectionAndRetriesIncompleteAnswer() {
        ChatClient comparison = mock(ChatClient.class, RETURNS_DEEP_STUBS);
        when(comparison.prompt().system(anyString()).user(any(java.util.function.Consumer.class)).call().content())
            .thenReturn(fullAnswer(selected), fullAnswer(selected), fullAnswer(List.of(a, b, c)), fullAnswer(List.of(a,
            c)), fullAnswer(List.of(a, c, b)));
        var service = service(comparison, true);
        assertEquals(List.of(74L, 42L), service.compareVerified(selected, "same-session").get("productIds"));
        var result = service.compareVerified(List.of(a, b, c), "same-session");
        assertEquals("spring-ai-gemini", result.get("mode"));
        assertEquals(List.of(74L, 42L, 75L), result.get("productIds"));
        assertTrue(result.get("reply").toString().contains("Kawai ES120"));
        assertEquals(6, ((List<?>) result.get("sections")).size());
        assertEquals(List.of(74L, 75L), service.compareVerified(List.of(a, c), "same-session").get("productIds"));
        assertEquals(List.of(74L, 75L, 42L), service.compareVerified(List.of(a, c, b), "same-session").get("productIds"));
    }

    @Test
    void incompleteAfterRetryIsNeverShownAsGemini() {
        ChatClient comparison = mock(ChatClient.class, RETURNS_DEEP_STUBS);
        when(comparison.prompt().system(anyString()).user(any(java.util.function.Consumer.class)).call().content())
            .thenReturn(fullAnswer(selected));
        var result = service(comparison, true).compareVerified(List.of(a, b, c), "test");
        assertEquals("catalog-fallback", result.get("mode"));
        assertEquals("incomplete", result.get("reason"));
        assertTrue(result.get("reply").toString().contains("Kawai ES120"));
    }

    @Test
    void providerErrorOrEmptyResponseIsNotMisrepresentedAsGemini() {
        ChatClient comparison = mock(ChatClient.class, RETURNS_DEEP_STUBS);
        when(comparison.prompt().system(anyString()).user(any(java.util.function.Consumer.class)).call().content())
            .thenThrow(new IllegalStateException("simulated provider failure")).thenReturn(" ");
        var service = service(comparison, true);
        var error = service.compareVerified(selected, "test");
        var empty = service.compareVerified(selected, "test");
        assertEquals("catalog-fallback", error.get("mode"));
        assertEquals("provider-error", error.get("reason"));
        assertEquals("catalog-fallback", empty.get("mode"));
        assertEquals("empty", empty.get("reason"));
    }
}
