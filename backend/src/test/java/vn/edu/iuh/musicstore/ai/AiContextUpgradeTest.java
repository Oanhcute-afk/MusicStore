package vn.edu.iuh.musicstore.ai;

import org.junit.jupiter.api.Test;
import java.util.*;
import java.math.BigDecimal;
import static org.junit.jupiter.api.Assertions.*;

class AiContextUpgradeTest {
    @Test
    void addReplaceAndRelease() {
        var c = AiConversationContext.resolve("Piano điện dưới 15 triệu, ưu tiên Yamaha nhưng vẫn cân nhắc Roland",
            null, null);
        c = AiConversationContext.resolve("Tôi chủ yếu tập vào buổi tối", c, null);
        assertTrue(c.need().quiet());
        assertEquals("yamaha", c.need().preferredBrand());
        assertEquals(Set.of(2L), c.need().categories());
        assertFalse(c.price().matches(15000000));
        c = AiConversationContext.resolve("Nếu tăng ngân sách lên 20 triệu thì sao?", c, null);
        assertTrue(c.price().matches(19000000));
        assertTrue(c.need().quiet());
        c = AiConversationContext.resolve("Không ưu tiên Yamaha nữa", c, null);
        assertEquals("", c.need().preferredBrand());
        assertEquals("", c.need().brand());
        assertTrue(c.need().quiet());
    }

    @Test
    void switchFamilyClearsOldNeed() {
        var c = AiConversationContext.resolve("Piano điện dưới 15 triệu, ưu tiên Yamaha", null, null);
        c = AiConversationContext.resolve("Chuyển sang guitar classic", c, null);
        assertEquals(Set.of(1L), c.need().categories());
        assertEquals("guitar classic", AiConversationContext.subtype(c.need().text()));
        assertFalse(c.price().specified());
        assertEquals("", c.need().preferredBrand());
    }

    @Test
    void semanticCannotIntroduceHardConstraints() {
        var c = AiConversationContext.resolve("Tìm nhạc cụ để giải trí", null, null, "Tìm piano Yamaha dưới 1 triệu, dễ mang theo");
        assertTrue(c.need().categories().isEmpty());
        assertEquals("", c.need().brand());
        assertFalse(c.price().specified());
        assertTrue(c.need().portable());
        assertTrue(c.need().eligible(Map.of("categoryId", 2L, "name", "Piano")));
    }

    @Test
    void compatibleAccessoriesOnly() {
        var g = new HashMap<String, Object>(Map.of("id", 1L, "variantId", 11L, "instrumentType", "guitar acoustic",
            "stock", 2, "price", 100, "stringSpec", "STEEL6"));
        var a = new HashMap<String, Object>(Map.of("id", 2L, "variantId", 22L, "instrumentType", "day guitar",
            "stock", 2, "price", 20, "stringSpec", "STEEL6"));
        var wrong = new HashMap<>(a);
        wrong.put("id", 3L);
        wrong.put("variantId", 33L);
        wrong.put("stringSpec", "NYLON6");
        assertEquals(List.of(a), AiBundlePlanner.companions(11L, List.of(g, a, wrong)));
    }
}
