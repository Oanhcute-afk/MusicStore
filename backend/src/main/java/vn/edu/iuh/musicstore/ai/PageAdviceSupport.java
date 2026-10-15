package vn.edu.iuh.musicstore.ai;

import java.text.NumberFormat;
import java.util.*;

/** Pure, conservative fast paths and prompt projection for a single product. */
final class PageAdviceSupport {
    private PageAdviceSupport() {}

    static String clip(String value, int max) {
        if (value.length() <= max)
            return value;
        int end = max;
        if (Character.isHighSurrogate(value.charAt(end - 1)))
            end--;
        return value.substring(0, end) + "…";
    }

    static String value(Object o) {
        return o == null || o.toString().isBlank() ? "Chưa có thông tin" : o.toString();
    }

    static String money(Object o) {
        return o instanceof Number ? NumberFormat.getNumberInstance(Locale.forLanguageTag("vi-VN")).format(o)
            + " đ" : value(o);
    }

    static String question(String q) {
        return AiPriceConstraint.normalize(q).strip().replaceAll("[?!.]+$", "").strip().replaceAll("\\s+",
            " ");
    }

    private static final String SUBJECT = "(?:dan|mau|san pham|nhac cu|cay dan|no)(?: nay| do)?";
    static String direct(String q, Map<String, Object> f) {
        String n = question(q), name = value(f.get("name"));
        if (n.matches("(?:toi dang xem (?:nhac cu|san pham|dan|mau dan) gi|(?:nhac cu|san pham|dan|mau dan) (?:dang xem|nay) la gi|day la (?:dan|nhac cu|san pham) gi)"))
            return "Bạn đang xem nhạc cụ: " + name + ".";
        if (n.matches("(?:(?:" + SUBJECT + " )?(?:co )?gia(?: ban)?|gia(?: ban)? cua " + SUBJECT + ") (?:la )?(?:bao nhieu|may tien)"))
            return name + " — giá bán từ " + money(f.get("price")) + ", giá gốc từ " + money(f.get("originalPrice"))
                + ". Giá từng biến thể có thể khác nhau.";
        if (n.matches("(?:(?:" + SUBJECT + " )?con (?:hang khong|bao nhieu(?: (?:san pham|chiec|cay))?(?: trong kho)?)|ton kho bao nhieu)"))
            return name + " — tồn kho khả dụng hiện tại: " + value(f.get("stock")) + " sản phẩm.";
        if (n.matches("(?:(?:" + SUBJECT + " )?(?:duoc )?bao hanh (?:bao lau|bao nhieu thang|may thang)|thoi han bao hanh(?: cua "
            + SUBJECT + ")?)"))
            return name + " — " + warranty(f) + ".";
        if (n.matches("(?:(?:" + SUBJECT + " )?(?:cua )?(?:hang nao|thuong hieu gi|thuong hieu nao)|thuong hieu(?: cua "
            + SUBJECT + ")?)"))
            return name + " — thương hiệu: " + value(f.get("brandName")) + ".";
        if (n.matches("(?:(?:" + SUBJECT + " )?(?:co )?xuat xu (?:o dau|tu dau|nuoc nao)|xuat xu(?: cua " + SUBJECT
            + ")?)"))
            return name + " — xuất xứ: " + value(f.get("origin")) + ".";
        if (n.matches("(?:(?:" + SUBJECT + " )?(?:lam tu|lam bang|co chat lieu) (?:gi|loai gi)|chat lieu(?: cua "
            + SUBJECT + ")?)"))
            return name + " — chất liệu: " + value(f.get("material")) + ".";
        return null;
    }

    static String warranty(Map<String, Object> f) {
        return f.get("warrantyMonths") instanceof Number n && n.intValue() > 0 ? "Bảo hành " + n + " tháng" : "Chưa xác nhận thời hạn bảo hành; vui lòng liên hệ cửa hàng";
    }

    private static String review(Map<String, Object> f) {
        return f.get("ratingCount") instanceof Number n && n.longValue() > 0 ? value(f.get("ratingAverage"))
            + "/5 từ " + n + " đánh giá" : "Chưa có đánh giá";
    }

    private static String line(Object o, int max) {
        if (o instanceof List<?> pair) {
            List<String> parts = new ArrayList<>();
            for (Object item : pair)
                if (item instanceof String s && !s.isBlank())
                    parts.add(clip(s.strip(), max));
            return clip(String.join(": ", parts), max);
        }
        return o instanceof String s && !s.isBlank() ? clip(s.strip(), max) : "";
    }

    private static void section(StringBuilder out, String title, Object data, int count, int max) {
        List<?> entries = data instanceof List<?> l ? l : data == null ? List.of() : List.of(data);
        List<String> lines = new ArrayList<>();
        for (Object x : entries) {
            String text = line(x, max);
            if (!text.isBlank())
                lines.add(text);
            if (lines.size() >= count)
                break;
        }
        if (!lines.isEmpty())
            out.append("\n\n").append(title).append("\n• ").append(String.join("\n• ", lines));
    }

    static String local(String q, Map<String, Object> f, Map<?, ?> editorial) {
        String n = question(q), name = value(f.get("name"));
        if (n.matches("(?:(?:" + SUBJECT + " )?(?:co )?(?:bao nhieu danh gia|duoc danh gia may sao|duoc danh gia bao nhieu sao)|danh gia(?: cua "
            + SUBJECT + ")?)"))
            return name + " — " + review(f) + ".";
        if (n.matches("(?:(?:" + SUBJECT + " )?(?:co )?bao nhieu (?:phim|day|pedal)|so (?:phim|day|pedal)(?: cua "
            + SUBJECT + ")?)")) {
            String kind = n.contains("phim") ? "so phim" : n.contains("day") ? "so day" : "so pedal";
            if (f.get("attributes") instanceof List<?> attrs)
                for (Object a : attrs)
                    if (a instanceof Map<?, ?> m && question(value(m.get("name"))).equals(kind))
                        return name + " — " + value(m.get("name")) + ": " + value(m.get("value")) + ".";
            return name + " — catalog chưa có thông tin xác nhận về " + kind.replace("so phim", "số phím").replace("so day",
                "số dây").replace("so pedal", "số pedal") + ".";
        }
        if (n.matches("(?:(?:cho (?:toi )?xem |liet ke )?thong so(?: ky thuat)?(?: cua " + SUBJECT + ")?|"
            + SUBJECT + " co thong so gi)"))
            return specs(f);
        if (n.matches("(?:(?:" + SUBJECT + " )?(?:phu hop|danh) (?:voi |cho )?ai|doi tuong phu hop(?: cua "
            + SUBJECT + ")?)")) {
            StringBuilder b = new StringBuilder(name + " — trình độ phù hợp theo catalog: " + value(f.get("skillLevel"))
                + ".");
            section(b, "Đối tượng sử dụng theo giới thiệu sản phẩm", editorial.get("audience"), 5, 420);
            return b.toString();
        }
        if (n.matches("(?:(?:hay )?(?:phan tich )?(?:uu diem va (?:han che|nhuoc diem)|uu nhuoc diem)(?: cua "
            + SUBJECT + ")?)")) {
            StringBuilder b = new StringBuilder(name);
            section(b, "Ưu điểm theo nội dung cửa hàng", editorial.get("pros"), 5, 300);
            section(b, "Điểm cần cân nhắc", editorial.get("cons"), 5, 300);
            if (b.length() > name.length())
                return b.toString();
        }
        if (n.matches("(?:(?:hay )?(?:tu van|gioi thieu|phan tich) (?:chi tiet |tong quan )?(?:" + SUBJECT
            + "|nhac cu ma toi dang xem(?: chi tiet)?|nhac cu toi dang xem(?: chi tiet)?)|tu van chi tiet)")
            && !editorial.isEmpty())
            return overview(f, editorial);
        return null;
    }

    static String specs(Map<String, Object> f) {
        StringBuilder b = new StringBuilder("Thông số — " + value(f.get("name")));
        if (f.get("attributes") instanceof List<?> attrs && !attrs.isEmpty()) {
            for (Object a : attrs)
                if (a instanceof Map<?, ?> m)
                    b.append("\n• ").append(value(m.get("name"))).append(": ").append(value(m.get("value")));
        } else
            b.append("\nChưa có thông số kỹ thuật được lưu.");
        return b.toString();
    }

    static String overview(Map<String, Object> f, Map<?, ?> editorial) {
        StringBuilder b = new StringBuilder("1. Tổng quan — " + value(f.get("name")) + "\n" + clip(value(f.get("description")),
            700));
        String quick = line(editorial.get("quick"), 650);
        if (!quick.isBlank())
            b.append("\n").append(quick);
        b.append("\n\n2. Giá bán và tồn kho\nGiá từ: ").append(money(f.get("price"))).append(" · Giá gốc từ: ").append(money(f.get("originalPrice")))
            .append("\nTồn khả dụng: ").append(value(f.get("stock"))).append(" sản phẩm.");
        if (f.get("attributes") instanceof List<?> attrs && !attrs.isEmpty()) {
            b.append("\n\n3. Thông số nổi bật");
            for (Object a : attrs.stream().limit(6).toList())
                if (a instanceof Map<?, ?> m)
                    b.append("\n• ").append(value(m.get("name"))).append(": ").append(value(m.get("value")));
        }
        section(b, "Điểm nổi bật", editorial.get("highlights"), 3, 260);
        b.append("\n\nTrình độ: ").append(value(f.get("skillLevel"))).append(" · Chất liệu: ").append(value(f.get("material")));
        section(b, "Đối tượng phù hợp", editorial.get("audience"), 3, 300);
        section(b, "Trải nghiệm sử dụng", editorial.get("experience"), 2, 250);
        section(b, "Ưu điểm", editorial.get("pros"), 3, 240);
        section(b, "Lưu ý trước khi mua", editorial.get("cons"), 3, 240);
        b.append("\n\n").append(warranty(f)).append(". ").append(review(f)).append(".");
        return b.toString();
    }
    /** Keep structured JSON valid; preserve every editorial section with bounded excerpts. */
    static Map<String, Object> compact(Map<String, Object> facts, Map<?, ?> editorial) {
        Map<String, Object> out = new LinkedHashMap<>(facts);
        boolean truncated = false;
        if (out.get("description") instanceof String s && s.length() > 1200) {
            out.put("description", clip(s, 1200));
            truncated = true;
        }
        for (String key : List.of("variants", "attributes"))
            if (out.get(key) instanceof List<?> rows) {
                int limit = key.equals("variants") ? 12 : 30;
                if (rows.size() > limit) {
                    out.put(key, rows.subList(0, limit));
                    truncated = true;
                }
            }
        Map<String, Object> compact = new LinkedHashMap<>();
        for (String key : List.of("intro", "quick", "highlights", "audience", "experience", "technicalNote",
            "explain", "pros", "cons", "extras", "faq")) {
            Object v = editorial.get(key);
            if (v instanceof String s) {
                int limit = key.equals("intro") ? 700 : 450;
                compact.put(key, clip(s, limit));
                if (s.length() > limit)
                    truncated = true;
            } else if (v instanceof List<?> rows) {
                List<String> texts = new ArrayList<>();
                int limit = key.equals("faq") || key.equals("explain") ? 5 : 4;
                for (Object item : rows) {
                    if (texts.size() >= limit) {
                        truncated = true;
                        break;
                    }
                    String full = line(item, 1000000);
                    String shortened = clip(full, 260);
                    if (!full.equals(shortened))
                        truncated = true;
                    if (!shortened.isBlank())
                        texts.add(shortened);
                }
                compact.put(key, texts);
            }
        }
        if (!compact.isEmpty())
            out.put("editorial", compact);
        out.put("contentTruncated", truncated);
        return out;
    }
}
