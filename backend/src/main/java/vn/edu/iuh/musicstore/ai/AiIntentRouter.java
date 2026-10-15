package vn.edu.iuh.musicstore.ai;

import java.util.*;
import com.fasterxml.jackson.databind.ObjectMapper;

/** Only allowlisted soft need signals; never accepts model-produced prices, product IDs or instructions. */
final class AiIntentRouter {
    private static final Map<String, String> NEEDS = Map.of("PORTABLE", "dễ mang theo", "COMPACT", "nhỏ gọn",
        "QUIET", "yên tĩnh", "BEGINNER", "cho người mới", "CHILDREN", "cho trẻ", "AESTHETIC", "thiết kế đẹp");
    record Route(String question, boolean advice) {}

    static Route local(String question) {
        String s = AiPriceConstraint.normalize(question);
        var needs = new LinkedHashSet<String>();
        if (has(s, "vali", "hanh ly", "bal o", "balo", "ba lo", "mang len may bay", "di xa", "di day do"))
            needs.add("PORTABLE");
        if (has(s, "dien tich han che", "khong co nhieu cho", "phong hep", "can ho nho", "de tren ban"))
            needs.add("COMPACT");
        if (has(s, "ngu cung phong", "nguoi nha dang ngu", "so on", "giu im lang", "khong gay tieng dong",
            "dem khuya", "tap luc nua dem", "tap vao buoi toi", "tap buoi toi", "tap vao ban dem", "tap ban dem",
            "tap toi"))
            needs.add("QUIET");
        if (has(s, "chua biet choi", "chua tung choi", "lan dau hoc", "tu hoc tu dau", "chua biet gi ve nhac",
            "hoc nhac tu dau", "moi hoc"))
            needs.add("BEGINNER");
        if (has(s, "con trai", "con gai", "be nha minh", "tre nho"))
            needs.add("CHILDREN");
        if (has(s, "trang tri", "hop noi that", "phong khach dep"))
            needs.add("AESTHETIC");
        // A negation must not be undone by heuristic expansion.
        if (has(s, "khong can", "khong muon", "khong uu tien", "bo gioi han"))
            needs.clear();
        return append(question, needs, false);
    }

    static boolean uncertain(String question, boolean hasContext) {
        String s = AiPriceConstraint.normalize(question);
        return s.length() >= 18 && !has(s, "khong can", "khong muon", "khong uu tien", "bo gioi han", "dat hang",
            "mua giup", "doi sang", "re hon", "dat hon") && (s.split("\\s+").length >= 5 || hasContext);
    }

    static Route remote(String question, String json) {
        try {
            if (json == null || json.length() > 800)
                return new Route(question, false);
            var n = new ObjectMapper().readTree(json.strip().replaceFirst("^```(?:json)?\\s*", "").replaceFirst("\\s*```$",
                ""));
            if (has(AiPriceConstraint.normalize(question), "khong can", "khong uu tien", "bo uu tien", "bo gioi han")
                || !"ADVICE".equals(n.path("intent").asText()))
                return new Route(question, false);
            var needs = new LinkedHashSet<String>();
            for (var v : n.path("needs"))
                if (NEEDS.containsKey(v.asText()))
                    needs.add(v.asText());
            return append(question, needs, true);
        } catch (Exception e) {
            return new Route(question, false);
        }
    }

    private static Route append(String question, Set<String> needs, boolean advice) {
        return new Route(question + (needs.isEmpty() ? "" : " " + String.join(" ", needs.stream().map(NEEDS::get).toList())),
            advice || !needs.isEmpty());
    }

    private static boolean has(String s, String... terms) {
        for (String t : terms)
            if (s.contains(t))
                return true;
        return false;
    }
}
