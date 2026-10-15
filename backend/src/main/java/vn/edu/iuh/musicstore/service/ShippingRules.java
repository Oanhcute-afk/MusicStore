package vn.edu.iuh.musicstore.service;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import vn.edu.iuh.musicstore.model.Product;
import java.math.BigDecimal;
import java.util.*;

@Service
public class ShippingRules {
    private final JdbcTemplate db;
    public ShippingRules(JdbcTemplate db) {
        this.db = db;
    }

    public static final List<String> PROVINCES = List.of("Hà Nội", "Hải Phòng", "Huế", "Đà Nẵng", "Cần Thơ",
        "Hồ Chí Minh", "Tuyên Quang", "Cao Bằng", "Lào Cai", "Thái Nguyên", "Lạng Sơn", "Quảng Ninh", "Bắc Ninh",
        "Phú Thọ", "Hưng Yên", "Ninh Bình", "Thanh Hóa", "Nghệ An", "Hà Tĩnh", "Quảng Trị", "Quảng Ngãi", "Gia Lai",
        "Khánh Hòa", "Lâm Đồng", "Đắk Lắk", "Đồng Nai", "Tây Ninh", "Vĩnh Long", "Đồng Tháp", "An Giang", "Cà Mau",
        "Lai Châu", "Điện Biên", "Sơn La");
    public record Line(Product product, int quantity) {}

    public record Quote(BigDecimal fee, String region, int minDays, int maxDays, boolean bulky, String policy) {}

    public static String canonical(String p) {
        String n = CatalogText.normalize(p).replaceFirst("^(thanh pho|tinh|tp) ", "");
        if (n.equals("hcm") || n.equals("tp hcm"))
            n = "ho chi minh";
        final String key = n;
        return PROVINCES.stream().filter(x -> CatalogText.normalize(x).equals(key)).findFirst().orElseThrow(() -> ErrorUtil.bad("Chọn tỉnh/thành hiện hành"));
    }

    public static String region(String p) {
        String n = canonical(p);
        return n.equals("Hồ Chí Minh") ? "HCM" : Set.of("Đồng Nai", "Tây Ninh", "Vĩnh Long", "Đồng Tháp", "An Giang",
            "Cà Mau", "Cần Thơ").contains(n) ? "SOUTH" : "OTHER";
    }

    public static String group(Product p) {
        if (Set.of("SMALL", "REGULAR", "LARGE", "BULKY", "SPECIAL").contains(Objects.toString(p.getShippingGroup(),
            "")))
            return p.getShippingGroup();
        String t = CatalogText.normalize(Objects.toString(p.getInstrumentType(), "") + " " + Objects.toString(p.getName(),
            ""));
        if (t.contains("grand piano"))
            return "SPECIAL";
        if (t.contains("piano co") || t.contains("trong co") || t.contains("bo trong pearl") || t.contains("upright piano"))
            return "BULKY";
        if (t.contains("piano dien") || t.contains("keyboard") || t.contains("synthesizer") || t.contains("trong dien"))
            return "LARGE";
        if (t.contains("day guitar") || t.contains("harmonica") || t.contains("recorder") || t.contains("flute")
            || t.contains("sao"))
            return "SMALL";
        return "REGULAR";
    }

    public static boolean bulky(Product p) {
        return Set.of("BULKY", "SPECIAL").contains(group(p));
    }

    private static BigDecimal amount(Map<String, Object> r, String key, BigDecimal fallback) {
        return r.get(key) == null ? fallback : (BigDecimal) r.get(key);
    }

    private static int days(Map<String, Object> r, String key, int fallback) {
        return r.get(key) == null ? fallback : ((Number) r.get(key)).intValue();
    }

    public Quote quote(String province, BigDecimal subtotal, List<Line> lines) {
        String region = region(province);
        return calculate(region, subtotal, lines, db.queryForMap("SELECT * FROM shipping_rates WHERE region=?",
            region));
    }

    public static Quote calculate(String region, BigDecimal subtotal, List<Line> lines, Map<String, Object> r) {
        var counts = new TreeMap<String, Integer>();
        for (Line line : lines)
            counts.merge(group(line.product()), line.quantity(), Math::addExact);
        BigDecimal regular = amount(r, "regular_fee", BigDecimal.ZERO), threshold = amount(r, "free_threshold",
            BigDecimal.ZERO), bulkyFee = amount(r, "bulky_fee", BigDecimal.ZERO), largeFee = amount(r, "large_fee",
            BigDecimal.ZERO), specialFee = amount(r, "special_fee", bulkyFee);
        int large = counts.getOrDefault("LARGE", 0), bulky = counts.getOrDefault("BULKY", 0), special = counts.getOrDefault("SPECIAL",
            0);
        boolean hasRegular = counts.containsKey("SMALL") || counts.containsKey("REGULAR") || large > 0;
        BigDecimal base = hasRegular && subtotal.compareTo(threshold) < 0 ? regular : BigDecimal.ZERO;
        BigDecimal fee = base.add(largeFee.multiply(BigDecimal.valueOf(large))).add(bulkyFee.multiply(BigDecimal.valueOf(bulky)))
            .add(specialFee.multiply(BigDecimal.valueOf(special)));
        int bulkyDays = days(r, "bulky_extra_days", 0), largeDays = days(r, "large_extra_days", 0), specialDays = days(r,
            "special_extra_days", bulkyDays);
        int extra = Math.max(large > 0 ? largeDays : 0, Math.max(bulky > 0 ? bulkyDays : 0, special > 0 ? specialDays : 0));
        int min = days(r, "min_days", 1) + extra, max = days(r, "max_days", 2) + extra;
        String policy = "region=" + region + "; groups=" + counts + "; regular=" + regular + "; freeThreshold="
            + threshold + "; baseApplied=" + base + "; largeFee=" + largeFee + "; bulkyFee=" + bulkyFee + "; specialFee="
            + specialFee + "; delivery=" + min + "-" + max + "; fee=" + fee;
        return new Quote(fee, region, min, max, bulky + special > 0, policy);
    }

    public static String validatedAddress(String province, String address) {
        String canonical = canonical(province);
        String n = CatalogText.normalize(address);
        if (address == null || address.length() > 500 || address.trim().length() < 10 || !n.endsWith(CatalogText.normalize(canonical))
            || address.split(",").length < 3)
            throw ErrorUtil.bad("Địa chỉ cần có số nhà/đường, phường/xã và kết thúc bằng tỉnh/thành đã chọn");
        return address.trim();
    }
}
