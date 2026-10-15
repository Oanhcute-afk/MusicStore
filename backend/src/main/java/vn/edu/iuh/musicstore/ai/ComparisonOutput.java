package vn.edu.iuh.musicstore.ai;

import java.text.Normalizer;
import java.util.*;
import java.util.regex.*;

/** Validates coverage of the exact request before displaying Gemini's prose. */
final class ComparisonOutput {
    private static final Pattern MARKER = Pattern.compile("(?m)^\\s*\\[\\[([A-Z_0-9]+)\\]\\][ \\t]*$");
    private ComparisonOutput() {}

    static List<Long> ids(List<Map<String, Object>> selected) {
        return selected.stream().map(p -> Long.valueOf(String.valueOf(p.get("id")))).toList();
    }

    static String formatInstructions(List<Map<String, Object>> selected) {
        StringBuilder s = new StringBuilder("Số mẫu bắt buộc: ").append(selected.size()).append(".\n");
        for (var p : selected) {
            s.append("[[MODEL_").append(p.get("id")).append("]]\n")
                .append("Viết riêng về ").append(p.get("name")).append(" (dùng đúng tên đầy đủ), ưu điểm, hạn chế, tình huống phù hợp.\n");
        }
        s.append("[[DIFFERENCES]]\nĐối chiếu điểm chung, thông số có thể so sánh, mục đích sử dụng khác nhau và chênh lệch giá giữa các mẫu.\n")
            .append("[[RECOMMENDATION]]\nĐề xuất theo ngân sách, trình độ, nhu cầu; nếu khác dòng, tư vấn theo mục tiêu sử dụng, không xếp hạng tuyệt đối.\n")
            .append("[[BEFORE_BUYING]]\nĐiều cần nghe thử, kiểm tra và dữ liệu còn thiếu.\n");
        return s.toString();
    }

    static Optional<List<Map<String, String>>> parse(String raw, List<Map<String, Object>> selected) {
        if (raw == null || raw.isBlank())
            return Optional.empty();
        var keys = new ArrayList<String>();
        var titles = new ArrayList<String>();
        for (var p : selected) {
            keys.add("MODEL_" + p.get("id"));
            titles.add(String.valueOf(p.get("name")));
        }
        keys.addAll(List.of("DIFFERENCES", "RECOMMENDATION", "BEFORE_BUYING"));
        titles.addAll(List.of("Khác biệt và chênh lệch giá", "Nên chọn nhạc cụ nào?", "Cần kiểm tra trước khi mua"));
        Matcher m = MARKER.matcher(raw);
        List<String> found = new ArrayList<>();
        List<Integer> starts = new ArrayList<>(), ends = new ArrayList<>();
        while (m.find()) {
            found.add(m.group(1));
            starts.add(m.start());
            ends.add(m.end());
        }
        if (!keys.equals(found))
            return Optional.empty();
        if (!raw.substring(0, starts.get(0)).isBlank())
            return Optional.empty();
        List<Map<String, String>> sections = new ArrayList<>();
        for (int i = 0; i < keys.size(); i++) {
            String body = raw.substring(ends.get(i), i + 1 < keys.size() ? starts.get(i + 1) : raw.length()).strip();
            // Each selected model must receive its own substantive, named analysis.
            if (body.length() < (i < selected.size() ? 90 : 60))
                return Optional.empty();
            if (i < selected.size() && !normalize(body).contains(normalize(titles.get(i))))
                return Optional.empty();
            sections.add(Map.of("title", titles.get(i), "body", body, "kind", i < selected.size() ? "model" : keys.get(i)
                .toLowerCase(Locale.ROOT)));
        }
        return Optional.of(List.copyOf(sections));
    }

    private static String normalize(String value) {
        return Normalizer.normalize(value, Normalizer.Form.NFC).toLowerCase(Locale.ROOT)
            .replaceAll("[^\\p{L}\\p{N}]", "");
    }

    static String reply(List<Map<String, String>> sections) {
        return String.join("\n\n", sections.stream().map(s -> s.get("title") + "\n" + s.get("body")).toList());
    }
}
