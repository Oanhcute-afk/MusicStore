package vn.edu.iuh.musicstore.ai;

import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class ComparisonAdviceTest {
    private Map<String, Object> product(String name, long price, int stock, String level) {
        Map<String, Object> p = new LinkedHashMap<>();
        p.put("name", name);
        p.put("price", price);
        p.put("originalPrice", price);
        p.put("stock", stock);
        p.put("skillLevel", level);
        p.put("ratingAverage", 0);
        p.put("ratingCount", 0);
        p.put("attributes", List.of(Map.of("name", "Số dây", "value", "6")));
        return p;
    }

    @Test
    void adviceIncludesAllSelectedModelsAndGroundedRecommendation() {
        var models = List.of(product("Martin D-10E", 24605000, 5, "Trung cấp"),
            product("Taylor 214ce", 30305000, 5, "Trung cấp"),
            product("Fender FA-125", 3505500, 20, "Mới bắt đầu"));
        String result = ComparisonAdvice.fallback(models);
        assertTrue(result.contains("Martin D-10E"));
        assertTrue(result.contains("Taylor 214ce"));
        assertTrue(result.contains("Fender FA-125"));
        assertTrue(result.contains("26.799.500"));
        assertTrue(result.contains("Nếu ưu tiên tiết kiệm: chọn Fender FA-125"));
        assertTrue(result.contains("Nếu mới học: cân nhắc Fender FA-125"));
        assertTrue(result.contains("Nếu đã chơi ở trình độ trung cấp: cân nhắc Martin D-10E"));
        assertTrue(result.contains("5.700.000"));
        assertTrue(result.contains("Chưa có đánh giá"));
        assertFalse(result.contains("0/5"));
        assertTrue(ComparisonAdvice.facts(models).contains("Số dây: 6"));
    }

    @Test
    void mixedInstrumentsAreNotRankedByPriceAlone() {
        var piano = product("Piano điện Korg B2", 10710000, 12, "Mới bắt đầu");
        piano.put("comparisonGroup", "2:piano dien");
        piano.put("categoryName", "Piano điện");
        piano.put("attributes", List.of(Map.of("name", "Số phím", "value", "88")));
        var guitar = product("Guitar Yamaha F310", 3040000, 15, "Mới bắt đầu");
        guitar.put("comparisonGroup", "1:guitar acoustic");
        guitar.put("categoryName", "Guitar Acoustic");
        var drum = product("Trống Cajon", 3059700, 2, "Mới bắt đầu");
        drum.put("comparisonGroup", "4:cajon");
        var models = List.of(piano, guitar, drum);
        String result = ComparisonAdvice.fallback(models);
        assertTrue(result.contains("Piano điện Korg B2"));
        assertTrue(result.contains("Guitar Yamaha F310"));
        assertTrue(result.contains("Trống Cajon"));
        assertTrue(result.contains("dòng khác nhau"));
        assertFalse(result.contains("Nếu ưu tiên tiết kiệm: chọn"));
        assertFalse(result.contains("• Số phím:"));
        assertTrue(ComparisonAdvice.facts(models).contains("danh mục: Piano điện"));
    }

    @Test
    void cheapestOutOfStockCannotBeRecommendedForPurchase() {
        String result = ComparisonAdvice.fallback(List.of(product("A", 100, 0, "Mới bắt đầu"), product("B",
            200, 2, "Trung cấp")));
        assertTrue(result.contains("A: 100 đ; Hết hàng"));
        assertTrue(result.contains("Nếu ưu tiên tiết kiệm: chọn B"));
        assertFalse(result.contains("Nếu mới học: cân nhắc A"));
    }

    @Test
    void unknownPriceAndStockDoNotBecomeZeroOrAvailable() {
        Map<String, Object> a = product("A", 100, 0, "Trung cấp");
        a.remove("stock");
        a.remove("price");
        var b = product("B", 200, 0, "Trung cấp");
        String result = ComparisonAdvice.fallback(List.of(a, b));
        assertTrue(result.contains("A: Chưa có thông tin; Chưa rõ tồn kho"));
        assertTrue(result.contains("Chưa có mẫu vừa có giá xác thực vừa còn hàng"));
    }

    @Test
    void equalPriceIsNotAUniqueWinner() {
        String result = ComparisonAdvice.fallback(List.of(product("A", 100, 2, "Trung cấp"), product("B", 100,
            3, "Trung cấp")));
        assertTrue(result.contains("gồm A, B"));
        assertFalse(result.contains("Nếu ưu tiên tiết kiệm: chọn A"));
    }

    @Test
    void differenceRequiresKnownValuesAndFeedbackRequiresReviews() {
        var a = product("A", 100, 2, "Trung cấp");
        var b = product("B", 200, 2, "Trung cấp");
        a.put("material", "Gỗ spruce");
        b.put("material", "Chưa có thông tin");
        a.put("ratingAverage", 4.5);
        a.put("ratingCount", 3);
        b.put("ratingAverage", 4.9);
        b.put("ratingCount", 8);
        String result = ComparisonAdvice.fallback(List.of(a, b));
        assertFalse(result.contains("• Chất liệu:"));
        assertTrue(result.contains("Nếu coi trọng phản hồi người mua: B"));
    }
}
