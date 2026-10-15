package vn.edu.iuh.musicstore.ai;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import vn.edu.iuh.musicstore.model.Article;
import vn.edu.iuh.musicstore.repository.ArticleRepository;
import vn.edu.iuh.musicstore.service.CatalogService;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class PageAdviceServiceTest {
    final CatalogService catalog = mock(CatalogService.class);
    final ArticleRepository articles = mock(ArticleRepository.class);
    final JdbcTemplate db = mock(JdbcTemplate.class);
    final AiAssistantService ai = mock(AiAssistantService.class);
    final PageAdviceService pages = new PageAdviceService(catalog, articles, db, new ObjectMapper(), ai);
    Map<String, Object> product(long id, String name) {
        var facts = new LinkedHashMap<String, Object>(Map.of("id", id, "name", name, "price", 292500000, "originalPrice",
            325000000, "stock", 2, "warrantyMonths", 12, "skillLevel", "Mọi trình độ"));
        when(catalog.pageAdviceDetail(id)).thenReturn(facts);
        when(db.queryForList(contains("FROM product_attribute_values"), eq(id))).thenReturn(List.of(Map.of("name",
            "Số phím", "value", "88")));
        when(db.queryForMap(contains("FROM reviews"), eq(id))).thenReturn(Map.of("ratingCount", 1L, "ratingAverage",
            5.0));
        when(db.queryForList(contains("SELECT content_json"), eq(String.class), eq(id))).thenReturn(List.of("{\"intro\":\"Nội dung đã lưu\",\"pros\":[\"Phím đàn phù hợp luyện tập\"],\"cons\":[\"Cần không gian phù hợp\"],\"audience\":[[\"Người học\",\"Luyện tập tại nhà\"]]}"));
        return facts;
    }

    @Test
    void exactModelAndPriceDoNotLoadEditorialOrCallGemini() {
        product(76L, "Grand Piano Yamaha GB1K");
        var result = pages.answer("tôi đang xem nhạc cụ gì", "account:4:abc", 76L, null);
        assertEquals("page-catalog", result.get("mode"));
        assertTrue(result.get("reply").toString().contains("GB1K"));
        assertTrue(pages.answer("Nhạc cụ này giá bao nhiêu?", "account:4:abc", 76L, null).get("reply").toString().contains("292.500.000"));
        verifyNoInteractions(db);
        verify(ai, never()).pageGemini(anyString(), anyString(), anyString(), anyString());
        verify(catalog, never()).detail(anyLong());
    }

    @Test
    void localOverviewAndSpecsUseEditorialAndLiveFacts() {
        product(76L, "Grand Piano Yamaha GB1K");
        String reply = pages.answer("Tư vấn chi tiết nhạc cụ này", "guest:abc", 76L, null).get("reply").toString();
        assertTrue(reply.contains("88"));
        assertTrue(reply.contains("292.500.000"));
        assertTrue(reply.contains("Cần không gian phù hợp"));
        assertTrue(pages.answer("Đàn này có bao nhiêu phím?", "guest:abc", 76L, null).get("reply").toString().contains("88"));
        verify(ai, never()).pageGemini(anyString(), anyString(), anyString(), anyString());
    }

    @Test
    void detailedAdviceUsesDatabaseFactsAndHistoryOnlyForSamePage() {
        product(76L, "Grand Piano Yamaha GB1K");
        product(74L, "Korg B2");
        when(ai.pageGemini(anyString(), anyString(), anyString(), anyString())).thenReturn("Phân tích có dữ liệu");
        pages.answer("Tôi đang tập chơi nhạc cổ điển, có phù hợp không?", "account:4:abc", 76L, null);
        pages.answer("Vì sao?", "account:4:abc", 76L, null);
        verify(ai).pageGemini(eq("product"), eq("Vì sao?"), contains("GB1K"), contains("nhạc cổ điển"));
        pages.answer("Vì sao?", "account:4:abc", 74L, null);
        verify(ai).pageGemini(eq("product"), eq("Vì sao?"), contains("Korg B2"), eq(""));
        pages.answer("Vì sao?", "account:5:abc", 76L, null);
        verify(ai).pageGemini(eq("product"), eq("Vì sao?"), contains("GB1K"), eq(""));
    }

    @Test
    void immediateRepeatUsesCacheButStockAndEditorialChangesInvalidate() {
        var f = product(76L, "Grand Piano Yamaha GB1K");
        when(ai.pageGemini(anyString(), anyString(), anyString(), anyString())).thenReturn("Phân tích");
        String q = "Tôi học cổ điển, mẫu này có phù hợp không?";
        assertEquals(false, pages.answer(q, "account:4", 76L, null).get("cached"));
        assertEquals(true, pages.answer(q, "account:4", 76L, null).get("cached"));
        verify(ai, times(1)).pageGemini(anyString(), anyString(), anyString(), anyString());
        f.put("stock", 0);
        assertEquals(false, pages.answer(q, "account:4", 76L, null).get("cached"));
        when(db.queryForList(contains("SELECT content_json"), eq(String.class), eq(76L))).thenReturn(List.of("{\"intro\":\"Mô tả mới\"}"));
        assertEquals(false, pages.answer(q, "account:4", 76L, null).get("cached"));
        assertEquals(false, pages.answer(q, "account:5", 76L, null).get("cached"));
        verify(ai, times(4)).pageGemini(anyString(), anyString(), anyString(), anyString());
    }

    @Test
    void fallbackIsNotCachedAndClearlyLabeled() {
        product(76L, "Grand Piano Yamaha GB1K");
        String q = "Tôi muốn biểu diễn jazz, hãy phân tích";
        var result = pages.answer(q, "guest:abc", 76L, null);
        assertEquals("page-catalog", result.get("mode"));
        assertTrue(result.get("reply").toString().contains("chưa phải phân tích riêng"));
        pages.answer(q, "guest:abc", 76L, null);
        verify(ai, times(2)).pageGemini(anyString(), anyString(), anyString(), anyString());
    }

    @Test
    void publishedArticleUsesActualContentAndFallbackIsLabeled() {
        Article article = new Article();
        article.setId(8L);
        article.setStatus("PUBLISHED");
        article.setTitle("Học guitar");
        article.setSummary("Luyện tập đều đặn");
        article.setContent("Bắt đầu bằng hợp âm cơ bản.");
        when(articles.findById(8L)).thenReturn(Optional.of(article));
        var result = pages.answer("Tóm tắt bài viết", "guest:abc", null, 8L);
        verify(ai).pageGemini(eq("article"), eq("Tóm tắt bài viết"), contains("Bắt đầu bằng hợp âm cơ bản"),
            eq(""));
        assertEquals("page-catalog", result.get("mode"));
        assertTrue(result.get("reply").toString().contains("Luyện tập đều đặn"));
        article.setStatus("DRAFT");
        assertThrows(org.springframework.web.server.ResponseStatusException.class, () -> pages.answer("Tóm tắt",
            "guest:abc", null, 8L));
    }

    @Test
    void mixedPageIdsRejected() {
        assertThrows(org.springframework.web.server.ResponseStatusException.class, () -> pages.answer("Tư vấn",
            "guest:abc", 76L, 8L));
    }
}
