package vn.edu.iuh.musicstore.ai;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.*;
import java.util.stream.Collectors;

/** Comparison based only on the selected products and verified catalog values. */
final class ComparisonAdvice {
    private static final Locale VI = Locale.forLanguageTag("vi-VN");
    private ComparisonAdvice() {}

    static String facts(List<Map<String, Object>> selected) {
        StringBuilder out = new StringBuilder("Số mẫu đang chọn: ").append(selected.size()).append("\n\n");
        for (int i = 0; i < selected.size(); i++) {
            Map<String, Object> p = selected.get(i);
            out.append("Mẫu ").append(i + 1).append(" (ID ").append(p.get("id")).append("): ").append(name(p)).append('\n');
            out.append("Giá bán: ").append(priceText(p)).append("; giá trước khuyến mãi: ")
                .append(money(decimal(p.get("originalPrice")))).append('\n');
            out.append("Thương hiệu: ").append(value(p.get("brandName"), 120))
                .append("; danh mục: ").append(value(p.get("categoryName"), 120))
                .append("; dòng: ").append(value(p.get("comparisonGroup"), 120))
                .append("; tồn kho: ").append(stockText(p)).append('\n');
            out.append("Trình độ: ").append(value(p.get("skillLevel"), 120))
                .append("; chất liệu: ").append(value(p.get("material"), 160))
                .append("; xuất xứ: ").append(value(p.get("origin"), 120)).append('\n');
            out.append("Đánh giá: ").append(ratingText(p)).append('\n');
            out.append("Thông số: ").append(specs(p).entrySet().stream()
                .map(e -> e.getKey() + ": " + e.getValue()).collect(Collectors.joining("; "))).append('\n');
            out.append("Mô tả catalog: ").append(value(p.get("description"), 600)).append("\n\n");
        }
        out.append("Chênh lệch giá đã tính từ catalog:\n");
        for (int i = 0; i < selected.size(); i++)
            for (int j = i + 1; j < selected.size(); j++) {
                var a = selected.get(i);
                var b = selected.get(j);
                if (price(a) == null || price(b) == null)
                    continue;
                var gap = price(a).subtract(price(b));
                out.append(name(a)).append(gap.signum() > 0 ? " đắt hơn " : gap.signum() < 0 ? " rẻ hơn " : " bằng giá ")
                    .append(name(b));
                if (gap.signum() != 0)
                    out.append(" ").append(money(gap.abs()));
                out.append(".\n");
            }
        return out.toString();
    }

    static String fallback(List<Map<String, Object>> selected) {
        StringBuilder out = new StringBuilder("1. So sánh từng mẫu\n");
        for (Map<String, Object> p : selected) {
            out.append("• ").append(name(p)).append(": ").append(priceText(p))
                .append("; ").append(stockText(p)).append("; ").append(ratingText(p)).append('.');
            List<String> details = new ArrayList<>();
            if (known(p.get("categoryName")))
                details.add("Danh mục: " + value(p.get("categoryName"), 120));
            if (known(p.get("skillLevel")))
                details.add("Trình độ: " + value(p.get("skillLevel"), 120));
            if (known(p.get("material")))
                details.add("Chất liệu: " + value(p.get("material"), 160));
            specs(p).entrySet().stream().limit(8).forEach(e -> details.add(e.getKey() + ": " + e.getValue()));
            if (!details.isEmpty())
                out.append(" ").append(String.join("; ", details)).append('.');
            if (known(p.get("description")))
                out.append("\n  Mô tả cửa hàng: ").append(value(p.get("description"), 350)).append('.');
            if (stock(p) == 0)
                out.append(" Chưa nên đặt mua vì mẫu đang hết hàng.");
            out.append('\n');
        }
        out.append("\n2. Khác biệt đáng chú ý\n");
        boolean mixed = selected.stream().map(ComparisonAdvice::group).filter(Objects::nonNull).distinct().count() > 1;
        if (mixed)
            out.append("• Các mẫu thuộc những dòng khác nhau; số phím, số dây và các thông số chuyên biệt không phải thước đo chung.\n");
        List<Map<String, Object>> priced = selected.stream().filter(p -> price(p) != null)
            .sorted(Comparator.comparing(ComparisonAdvice::price)).toList();
        boolean difference = false;
        if (priced.size() > 1) {
            Map<String, Object> low = priced.get(0), high = priced.get(priced.size() - 1);
            BigDecimal gap = price(high).subtract(price(low));
            if (gap.signum() > 0) {
                out.append("• ").append(name(high)).append(" cao hơn ").append(name(low))
                    .append(" ").append(money(gap)).append(". Giá cao hơn không tự chứng minh chất âm tốt hơn.\n");
                difference = true;
            } else
                out.append("• Các mẫu có giá đã biết bằng nhau.\n");
        }
        if (priced.size() == 3) {
            for (int i = 1; i < priced.size(); i++) {
                var a = priced.get(i - 1);
                var b = priced.get(i);
                var gap = price(b).subtract(price(a));
                out.append("• ").append(name(b)).append(gap.signum() == 0 ? " bằng giá " : " cao hơn ").append(name(a));
                if (gap.signum() != 0)
                    out.append(" ").append(money(gap));
                out.append(".\n");
            }
        }
        // Compare only known values for a shared attribute; missing data is not an actual difference.
        List<Map<String, String>> fields = selected.stream().map(ComparisonAdvice::comparisonFields).toList();
        Set<String> keys = new LinkedHashSet<>();
        fields.forEach(f -> keys.addAll(f.keySet()));
        int count = 0;
        for (String key : keys) {
            List<String> knownValues = fields.stream().map(f -> f.get(key)).filter(Objects::nonNull).toList();
            if (new HashSet<>(knownValues).size() < 2)
                continue;
            out.append("• ").append(key).append(": ");
            List<String> parts = new ArrayList<>();
            for (int i = 0; i < selected.size(); i++)
                if (fields.get(i).containsKey(key))
                    parts.add(name(selected.get(i)) + " = " + fields.get(i).get(key));
            out.append(String.join("; ", parts)).append(".\n");
            difference = true;
            if (++count >= 8)
                break;
        }
        if (!difference)
            out.append("• Chưa đủ thông số khác biệt để kết luận mẫu nào vượt trội.\n");
        out.append("\n3. Nên chọn mẫu nào?\n");
        List<Map<String, Object>> available = priced.stream().filter(p -> stock(p) > 0).toList();
        if (available.isEmpty()) {
            out.append("Chưa có mẫu vừa có giá xác thực vừa còn hàng; hãy kiểm tra tình trạng sản phẩm trước khi mua.");
        } else if (mixed) {
            out.append("Các dòng nhạc cụ khác nhau phục vụ mục đích khác nhau. Hãy chọn loại nhạc cụ theo mục tiêu học hoặc biểu diễn trước, sau đó mới so sánh giá. Giá thấp hơn không đồng nghĩa phù hợp hơn.\n");
            for (var p : available) {
                out.append("• ").append(name(p)).append(": ").append(priceText(p));
                if (known(p.get("categoryName")))
                    out.append("; nhóm ").append(value(p.get("categoryName"), 120));
                if (known(p.get("skillLevel")))
                    out.append("; trình độ ").append(value(p.get("skillLevel"), 120));
                if (known(p.get("description")))
                    out.append(". ").append(value(p.get("description"), 300));
                out.append(".\n");
            }
            out.append("Bạn muốn học loại nhạc cụ nào, chơi giai điệu hay đệm hát/giữ nhịp, và có ngân sách bao nhiêu? Các thông tin này giúp chọn đúng dòng. Hãy nghe thử và kiểm tra thông số còn thiếu trước khi mua.");
        } else {
            Map<String, Object> low = available.get(0);
            long ties = available.stream().filter(p -> price(p).compareTo(price(low)) == 0).count();
            if (ties > 1)
                out.append("Nếu ưu tiên ngân sách: các mẫu còn hàng cùng mức thấp nhất ")
                    .append(money(price(low))).append(" gồm ").append(available.stream().filter(p -> price(p).compareTo(price(low)) == 0)
                    .map(ComparisonAdvice::name).collect(Collectors.joining(", "))).append(".");
            else
                out.append("Nếu ưu tiên tiết kiệm: chọn ").append(name(low)).append(" vì có giá thấp nhất trong các mẫu còn hàng (")
                    .append(priceText(low)).append(").");
            List<Map<String, Object>> beginner = available.stream().filter(p -> beginner(p.get("skillLevel"))).toList();
            if (!beginner.isEmpty())
                out.append("\nNếu mới học: cân nhắc ").append(name(beginner.get(0)))
                    .append(" vì catalog ghi trình độ phù hợp người mới và đây là mẫu có giá thấp nhất trong nhóm đó.");
            List<Map<String, Object>> intermediate = available.stream().filter(p -> intermediate(p.get("skillLevel")))
                .toList();
            if (!intermediate.isEmpty()) {
                Map<String, Object> mid = intermediate.get(0);
                out.append("\nNếu đã chơi ở trình độ trung cấp: cân nhắc ").append(name(mid))
                    .append(" (catalog ghi phù hợp trình độ này, giá ").append(priceText(mid)).append(").");
                if (intermediate.size() > 1) {
                    Map<String, Object> other = intermediate.get(1);
                    BigDecimal gap = price(other).subtract(price(mid));
                    out.append(" Có thể đối chiếu thêm ").append(name(other));
                    if (gap.signum() > 0)
                        out.append(" với ngân sách tăng thêm ").append(money(gap));
                    out.append("; hãy nghe thử để quyết định có đáng nâng ngân sách hay không.");
                }
            }
            Optional<Map<String, Object>> rated = available.stream().filter(p -> rating(p) != null && ratingCount(p) > 0)
                .max(Comparator.comparing(ComparisonAdvice::rating).thenComparingInt(ComparisonAdvice::ratingCount));
            if (rated.isPresent() && available.stream().filter(p -> rating(p) != null && ratingCount(p) > 0).count() >= 2) {
                Map<String, Object> r = rated.get();
                out.append("\nNếu coi trọng phản hồi người mua: ").append(name(r)).append(" có điểm trung bình cao nhất trong các mẫu còn hàng có đánh giá (")
                    .append(ratingText(r)).append("). Cần cân nhắc số lượng đánh giá.");
            }
            out.append("\nNếu ưu tiên chất âm hoặc cảm giác chơi, hãy nghe thử và đối chiếu thông số phù hợp nhu cầu; dữ liệu hiện có không đủ để khẳng định một mẫu tốt nhất cho mọi người.");
        }
        return out.toString();
    }

    private static String group(Map<String, Object> p) {
        if (known(p.get("comparisonGroup")))
            return p.get("comparisonGroup").toString();
        if (known(p.get("categoryId")))
            return p.get("categoryId").toString();
        return null;
    }

    private static Map<String, String> comparisonFields(Map<String, Object> p) {
        Map<String, String> fields = new LinkedHashMap<>();
        if (known(p.get("skillLevel")))
            fields.put("Trình độ", value(p.get("skillLevel"), 120));
        if (known(p.get("material")))
            fields.put("Chất liệu", value(p.get("material"), 160));
        if (known(p.get("origin")))
            fields.put("Xuất xứ", value(p.get("origin"), 120));
        specs(p).forEach(fields::putIfAbsent);
        return fields;
    }

    private static Map<String, String> specs(Map<String, Object> p) {
        Map<String, String> out = new LinkedHashMap<>();
        if (p.get("attributes") instanceof Collection<?> rows)
            for (Object row : rows) {
                if (row instanceof Map<?, ?> a && known(a.get("name")) && known(a.get("value")))
                    out.putIfAbsent(value(a.get("name"), 100), value(a.get("value"), 160));
                if (out.size() >= 12)
                    break;
            }
        return out;
    }

    private static String name(Map<String, Object> p) {
        return value(p.get("name"), 180);
    }

    private static boolean known(Object v) {
        return v != null && !v.toString().isBlank() && !Set.of("null", "—", "chưa có thông tin", "không rõ",
            "n/a").contains(v.toString().strip().toLowerCase(VI));
    }

    private static String value(Object v, int max) {
        if (!known(v))
            return "Chưa có thông tin";
        String s = v.toString().replaceAll("[\\p{Cntrl}\\s]+", " ").strip();
        return s.length() > max ? s.substring(0, max) + "…" : s;
    }

    private static BigDecimal decimal(Object v) {
        try {
            return v == null ? null : new BigDecimal(v.toString());
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private static BigDecimal price(Map<String, Object> p) {
        BigDecimal n = decimal(p.get("price"));
        return n != null && n.signum() >= 0 ? n : null;
    }

    private static String money(BigDecimal n) {
        return n == null ? "Chưa có thông tin" : NumberFormat.getIntegerInstance(VI).format(n) + " đ";
    }

    private static String priceText(Map<String, Object> p) {
        return money(price(p));
    }

    private static int stock(Map<String, Object> p) {
        return p.get("stock") instanceof Number n ? Math.max(0, n.intValue()) : - 1;
    }

    private static String stockText(Map<String, Object> p) {
        int n = stock(p);
        return n < 0 ? "Chưa rõ tồn kho" : n == 0 ? "Hết hàng" : "Còn " + n + " sản phẩm";
    }

    private static int ratingCount(Map<String, Object> p) {
        return p.get("ratingCount") instanceof Number n ? Math.max(0, n.intValue()) : 0;
    }

    private static BigDecimal rating(Map<String, Object> p) {
        BigDecimal n = decimal(p.get("ratingAverage"));
        return n != null && n.signum() > 0 && n.compareTo(BigDecimal.valueOf(5)) <= 0 ? n : null;
    }

    private static String ratingText(Map<String, Object> p) {
        return ratingCount(p) > 0 && rating(p) != null ? String.format(VI, "%.1f/5 (%d đánh giá)", rating(p),
            ratingCount(p)) : "Chưa có đánh giá";
    }

    private static boolean intermediate(Object v) {
        if (!known(v))
            return false;
        String s = v.toString().toLowerCase(VI);
        return s.contains("trung cấp") || s.contains("intermediate") || s.contains("mọi trình độ");
    }

    private static boolean beginner(Object v) {
        if (!known(v))
            return false;
        String s = v.toString().toLowerCase(VI);
        return s.contains("mới bắt đầu") || s.contains("người mới") || s.contains("beginner") || s.contains("sơ cấp")
            || s.contains("mọi trình độ");
    }
}
