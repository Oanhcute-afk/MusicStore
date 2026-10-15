package vn.edu.iuh.musicstore.ai;

import java.util.*;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AiPreferencePolicyTest {
    static Map<String, Object> piano(String brand, String ports) {
        var row = new HashMap<String, Object>();
        row.put("categoryId", 2L);
        row.put("name", "Piano điện " + brand);
        row.put("brandName", brand);
        row.put("instrumentType", "piano dien");
        row.put("outputPorts", ports);
        return row;
    }

    @Test
    void preferenceDoesNotExcludeAlternativeOrOverrideBudget() {
        var c = AiConversationContext.resolve("Tôi muốn mua piano điện dưới 15 triệu, ưu tiên Yamaha, nhưng nếu Roland có phím tốt hơn thì tôi vẫn cân nhắc. Tôi thường tập vào buổi tối và không muốn đàn quá nặng.",
            null, null);
        assertEquals("", c.need().brand());
        assertEquals("yamaha", c.need().preferredBrand());
        assertEquals("roland", c.need().alternativeBrand());
        assertTrue(c.need().quiet());
        assertTrue(c.need().portable());
        assertTrue(c.need().keyFeelPreferred());
        assertTrue(c.need().eligible(piano("Roland", "HEADPHONE_35")));
        assertTrue(c.need().relevance(piano("Yamaha", "HEADPHONE_35")) > c.need().relevance(piano("Roland",
            "HEADPHONE_35")));
        assertFalse(c.price().matches(BigDecimal.valueOf(15_000_000)));
    }

    @Test
    void explicitBrandRemainsHard() {
        var c = AiNeedProfile.parse("Chỉ mua Yamaha piano điện, ưu tiên nhỏ gọn");
        assertEquals("yamaha", c.brand());
        assertFalse(c.eligible(piano("Roland", "HEADPHONE_35")));
    }

    @Test
    void preferencePersistsAcrossBudgetRefinement() {
        var c = AiConversationContext.resolve("piano điện dưới 15 triệu, ưu tiên Yamaha", null, null);
        c = AiConversationContext.resolve("Rẻ hơn nữa, dưới 12 triệu", c, null);
        assertEquals("yamaha", c.need().preferredBrand());
        assertEquals("", c.need().brand());
        assertFalse(c.price().matches(12_000_000));
        c = AiConversationContext.resolve("Chỉ mua Roland", c, null);
        assertEquals("roland", c.need().brand());
        assertEquals("", c.need().preferredBrand());
    }

    @Test
    void headphoneRequiredNeedsVerifiedPort() {
        var c = AiConversationContext.resolve("Piano điện dưới 15 triệu, phải có cổng tai nghe", null, null);
        assertEquals(Set.of(2L), c.need().categories());
        assertTrue(c.need().headphoneRequired());
        assertTrue(c.need().eligible(piano("Yamaha", "HEADPHONE_635")));
        assertFalse(c.need().eligible(piano("Yamaha", "")));
    }

    @Test
    void headphonePreferenceIsNotHard() {
        var n = AiNeedProfile.parse("Piano điện ưu tiên có cổng tai nghe");
        assertTrue(n.headphonePreferred());
        assertFalse(n.headphoneRequired());
        assertTrue(n.eligible(piano("Yamaha", "")));
        assertTrue(n.relevance(piano("Yamaha", "HEADPHONE_35")) > n.relevance(piano("Yamaha", "")));
    }

    @Test
    void headphoneFollowupKeepsCategory() {
        var c = AiConversationContext.resolve("Piano điện dưới 15 triệu", null, null);
        c = AiConversationContext.resolve("Phải có cổng tai nghe", c, null);
        assertEquals(Set.of(2L), c.need().categories());
        assertTrue(c.need().headphoneRequired());
        assertFalse(c.price().matches(15_000_000));
    }
}
