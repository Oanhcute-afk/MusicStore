package vn.edu.iuh.musicstore.ai;

import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

class AiNeedProfileTest {
    private Map<String, Object> row(long category, String name, String skill) {
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("categoryId", category);
        r.put("name", name);
        r.put("skillLevel", skill);
        r.put("description", "");
        return r;
    }

    @Test
    void compactOnlyMatchesSuitableInstrumentFamilies() {
        AiNeedProfile need = AiNeedProfile.parse("Tư vấn nhạc cụ nhỏ gọn, dễ mang theo");
        assertTrue(need.eligible(row(6, "Ukulele Kala KA-15S", "Mới bắt đầu")));
        assertTrue(need.eligible(row(7, "Harmonica Suzuki", "Mới bắt đầu")));
        assertFalse(need.eligible(row(2, "Piano Điện Yamaha P-145", "Mọi trình độ")));
        assertFalse(need.eligible(row(4, "Bộ Trống Pearl", "Trung cấp")));
        assertFalse(need.eligible(row(9, "Dây Guitar", "Mọi trình độ")));
        assertFalse(need.eligible(row(10, "Ampli Yamaha", "Trung cấp")));
    }

    @Test
    void brandAndTypeAreHardFilters() {
        AiNeedProfile need = AiNeedProfile.parse("guitar Yamaha dành cho người mới");
        assertTrue(need.eligible(row(1, "Guitar Acoustic Yamaha F310", "Mới bắt đầu")));
        assertFalse(need.eligible(row(1, "Guitar Fender FA-125", "Mới bắt đầu")));
        assertFalse(need.eligible(row(2, "Piano Yamaha P-145", "Mọi trình độ")));
    }

    @Test
    void accessoryExplicitlyRequestedStillAvailable() {
        AiNeedProfile need = AiNeedProfile.parse("Tìm dây guitar phù hợp");
        assertTrue(need.eligible(row(9, "Dây Guitar DAddario EJ16", "Mọi trình độ")));
        assertFalse(need.eligible(row(1, "Guitar Acoustic Yamaha F310", "Mới bắt đầu")));
    }

    @Test
    void relevancePrecedesUnrelatedPreferences() {
        AiNeedProfile need = AiNeedProfile.parse("Nhạc cụ nhỏ gọn");
        assertTrue(need.relevance(row(6, "Ukulele Kala KA-15S", "Mới bắt đầu"))
            > need.relevance(row(1, "Guitar Acoustic Yamaha F310", "Mới bắt đầu")));
    }

    @Test
    void priceConstraintsPreserveStrictBounds() {
        AiPriceConstraint high = AiPriceConstraint.parse("nhạc cụ trên 7 triệu");
        assertTrue(high.matches(new BigDecimal("7900000")));
        assertFalse(high.matches(new BigDecimal("7000000")));
        AiPriceConstraint low = AiPriceConstraint.parse("nhạc cụ dưới 3 triệu");
        assertFalse(low.matches(new BigDecimal("3100000")));
        assertTrue(low.matches(new BigDecimal("2900000")));
    }
}
