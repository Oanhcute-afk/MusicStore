package vn.edu.iuh.musicstore.ai;

import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class AiContextBundleTest {
    static Map<String, Object> row(long id, long variant, long category, String name, long price, int stock,
        String skill) {
        Map<String, Object> m = new HashMap<>();
        m.put("id", id);
        m.put("variantId", variant);
        m.put("categoryId", category);
        m.put("name", name);
        m.put("price", BigDecimal.valueOf(price));
        m.put("stock", stock);
        m.put("skillLevel", skill);
        return m;
    }

    @Test
    void threeTurnsPreservePianoTypeAndBrand() {
        var c = AiConversationContext.resolve("Tôi muốn mua piano điện dưới 20 triệu", null, null);
        c = AiConversationContext.resolve("Chỉ lấy hãng Yamaha thôi", c, null);
        assertEquals(Set.of(2L), c.need().categories());
        assertEquals("yamaha", c.need().brand());
        assertEquals(0, c.price().max().compareTo(BigDecimal.valueOf(20_000_000)));
        c = AiConversationContext.resolve("Rẻ hơn nữa, dưới 15 triệu", c, null);
        assertEquals("yamaha", c.need().brand());
        assertEquals("piano dien", AiConversationContext.subtype(c.need().text()));
        assertTrue(c.need().eligible(row(1, 11, 2, "Piano Điện Yamaha P-145", 14_000_000, 4, "Mới bắt đầu")));
        assertFalse(c.need().eligible(row(2, 12, 2, "Piano Cơ Yamaha U1", 14_000_000, 4, "Mọi trình độ")));
        assertFalse(c.need().eligible(row(3, 13, 2, "Piano Điện Kawai ES120", 14_000_000, 4, "Mọi trình độ")));
        assertFalse(c.price().matches(BigDecimal.valueOf(15_000_000)));
        c = AiConversationContext.resolve("Không giới hạn hãng", c, null);
        assertEquals("", c.need().brand());
        assertTrue(c.price().specified());
        c = AiConversationContext.resolve("Bỏ giới hạn giá", c, null);
        assertFalse(c.price().specified());
    }

    @Test
    void sessionsIsolatedAndExpiryAndReset() {
        var memory = new AiConversationContext();
        var c = AiConversationContext.resolve("Piano dưới 20 triệu", null, null);
        memory.put("A", c);
        assertNull(memory.get("B"));
        assertEquals(c, memory.get("A"));
        memory.clear("A");
        assertNull(memory.get("A"));
        memory.put("A", new AiConversationContext.Criteria(c.need(), c.price(), "", null, Instant.now().minusSeconds(1)));
        assertNull(memory.get("A"));
        for (int i = 0; i < 501; i++)
            memory.put("session" + i, c);
        assertNull(memory.get("session0"));
        assertNotNull(memory.get("session500"));
    }

    @Test
    void bundleBudgetAcrossTurnsAndCheaperFollowup() {
        var c = AiConversationContext.resolve("Tôi muốn bộ guitar điện cho người mới", null, null);
        assertEquals("electric", c.bundle());
        assertNull(c.price().max());
        c = AiConversationContext.resolve("15 triệu", c, null);
        assertEquals("electric", c.bundle());
        assertTrue(c.need().beginner());
        c = AiConversationContext.resolve("Rẻ hơn nữa", c, BigDecimal.valueOf(12_000_000));
        assertFalse(c.price().matches(BigDecimal.valueOf(12_000_000)));
    }

    @Test
    void bundleSelectsRealVariantsWithinBudgetAndRejectsBassAmp() {
        var c = AiConversationContext.resolve("Tôi có 15 triệu, cần bộ guitar điện cho người mới", null, null);
        var guitar = row(1, 11, 1, "Guitar Điện Yamaha Pacifica", 8_540_500, 3, "Trung cấp");
        var better = row(1, 12, 1, "Guitar Điện Yamaha Pacifica", 8_000_000, 2, "Trung cấp");
        var amp = row(2, 21, 10, "Ampli Guitar Fender Mustang LT25", 4_655_000, 4, "Mới bắt đầu");
        var bass = row(3, 31, 10, "Ampli Bass Fender Rumble", 100_000, 5, "Mới bắt đầu");
        var sold = row(4, 41, 10, "Ampli Guitar hết hàng", 1, 0, "Mới bắt đầu");
        for (var r : List.of(guitar, better)) {
            r.put("instrumentType", "guitar dien");
            r.put("outputPorts", "INSTRUMENT_635");
        }
        for (var r : List.of(amp, sold)) {
            r.put("instrumentType", "ampli guitar");
            r.put("inputPorts", "INSTRUMENT_635");
        }
        bass.put("instrumentType", "ampli bass");
        bass.put("inputPorts", "INSTRUMENT_635");
        var plan = AiBundlePlanner.plan(c.bundle(), c.need(), c.price(), List.of(guitar, better, amp, bass,
            sold));
        assertNotNull(plan);
        assertEquals(List.of(12L, 21L), plan.items().stream().map(r -> r.get("variantId")).toList());
        assertEquals(BigDecimal.valueOf(12_655_000), plan.total());
        assertNull(AiBundlePlanner.plan("electric", c.need(), AiPriceConstraint.parse("dưới 12 triệu"), List.of(guitar,
            amp, bass)));
        assertNull(AiBundlePlanner.plan("electric", c.need(), c.price(), List.of(guitar, bass, sold)));
    }

    @Test
    void vectorContentIsStableAndIgnoresPriceStock() {
        Map<String, Object> row = new HashMap<>(Map.of("name", "Piano A", "brand", "Yamaha", "price", 10, "stock",
            5));
        String before = VectorContent.hash(VectorContent.base(row));
        row.put("price", 20);
        row.put("stock", 2);
        assertEquals(before, VectorContent.hash(VectorContent.base(row)));
        row.put("name", "Piano B");
        assertNotEquals(before, VectorContent.hash(VectorContent.base(row)));
        assertEquals(VectorContent.id("12"), VectorContent.id("12"));
        assertNotEquals(VectorContent.id("12"), VectorContent.id("13"));
    }
}
