package vn.edu.iuh.musicstore.ai;

import org.junit.jupiter.api.Test;
import java.util.*;
import java.math.BigDecimal;
import static org.junit.jupiter.api.Assertions.*;

class AiIntentBundleUpgradeTest {
    static Map<String, Object> item(long id, long variant, long price, String kind, String in, String out,
        int stock) {
        var r = new HashMap<String, Object>();
        r.put("id", id);
        r.put("variantId", variant);
        r.put("price", BigDecimal.valueOf(price));
        r.put("instrumentType", kind);
        r.put("inputPorts", in);
        r.put("outputPorts", out);
        r.put("stock", stock);
        r.put("categoryId", kind.equals("guitar dien") ? 1L : 10L);
        r.put("name", kind + " " + id);
        return r;
    }

    @Test
    void findsCompatibleCandidateBeyondFortyCheapest() {
        var all = new ArrayList<Map<String, Object>>();
        all.add(item(1, 1, 100, "guitar dien", "", "INSTRUMENT_635", 2));
        for (int i = 2; i <= 45; i++)
            all.add(item(i, i, i, "ampli guitar", "USB", "", 3));
        all.add(item(46, 46, 200, "ampli guitar", "INSTRUMENT_635", "", 2));
        var plan = AiBundlePlanner.plan("electric", AiNeedProfile.parse("guitar điện"), new AiPriceConstraint(null,
            false, BigDecimal.valueOf(500), false), all);
        assertNotNull(plan);
        assertEquals(46L, plan.items().get(1).get("variantId"));
    }

    @Test
    void optionsRespectCompatibilityAndBudget() {
        var a = item(1, 11, 100, "guitar dien", "", "INSTRUMENT_635", 2);
        var b = item(2, 22, 200, "ampli guitar", "INSTRUMENT_635", "", 2);
        var replacement = item(3, 33, 150, "ampli guitar", "INSTRUMENT_635", "", 1);
        var tooExpensive = item(4, 44, 400, "ampli guitar", "INSTRUMENT_635", "", 3);
        var wrong = item(5, 55, 100, "ampli bass", "INSTRUMENT_635", "", 3);
        var budget = new AiPriceConstraint(null, false, BigDecimal.valueOf(500), true);
        var out = AiBundlePlanner.selectionOptions("electric", List.of(11L, 22L), budget, "", List.of(a, b,
            replacement, tooExpensive, wrong));
        assertEquals(true, out.get("valid"));
        var options = (List<?>) out.get("options");
        assertEquals(List.of(replacement, b), options.get(1));
        assertFalse(AiBundlePlanner.validSelection("electric", List.of(a, tooExpensive), budget, ""));
        assertFalse(AiBundlePlanner.validSelection("electric", List.of(a, wrong), budget, ""));
    }

    @Test
    void localIntentPreservesOriginalBudget() {
        String q = "Tôi chưa từng chơi, cần một cây đàn bỏ vừa vali dưới 4 triệu";
        var route = AiIntentRouter.local(q);
        assertTrue(route.advice());
        var need = AiNeedProfile.parse(route.question());
        assertTrue(need.beginner());
        assertTrue(need.portable());
        assertEquals(AiPriceConstraint.parse(q), AiPriceConstraint.parse(route.question()));
    }

    @Test
    void remoteCannotIntroducePriceOrBrand() {
        String q = "Tìm nhạc cụ để giải trí";
        var route = AiIntentRouter.remote(q, "{\"intent\":\"ADVICE\",\"needs\":[\"QUIET\",\"YAMAHA\"],\"price\":1000}");
        assertTrue(route.advice());
        assertTrue(AiNeedProfile.parse(route.question()).quiet());
        assertFalse(AiPriceConstraint.parse(route.question()).specified());
        assertTrue(AiNeedProfile.parse(route.question()).brand().isBlank());
    }

    @Test
    void malformedAndGeneralIntentUseOriginal() {
        assertEquals("Hỏi gì đó", AiIntentRouter.remote("Hỏi gì đó", "not json").question());
        assertFalse(AiIntentRouter.remote("Piano là gì?", "{\"intent\":\"GENERAL\",\"needs\":[\"QUIET\"]}").advice());
    }
}
