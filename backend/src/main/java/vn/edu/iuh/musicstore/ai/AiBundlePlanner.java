package vn.edu.iuh.musicstore.ai;

import java.math.BigDecimal;
import java.util.*;
import java.util.function.Predicate;

/** Catalog-only compatibility. Unknown ports/specs are never inferred from model names. */
public final class AiBundlePlanner {
    record Plan(String title, List<Map<String, Object>> items, BigDecimal total, String note) {}

    private record Candidate(List<Map<String, Object>> rows, BigDecimal total, int fit) {}

    static BigDecimal price(Map<String, Object> r) {
        return new BigDecimal(r.get("price").toString());
    }

    static String name(Map<String, Object> r) {
        return AiPriceConstraint.normalize(Objects.toString(r.get("name"), ""));
    }

    static long number(Map<String, Object> r, String k) {
        return r.get(k) instanceof Number n ? n.longValue() : - 1;
    }

    private static String value(Map<String, Object> r, String k) {
        return Objects.toString(r.get(k), "");
    }

    private static Predicate<Map<String, Object>> type(String... names) {
        return r -> Arrays.asList(names).contains(value(r, "instrumentType"));
    }

    private static boolean port(Map<String, Object> r, String k, String p) {
        return Arrays.asList(value(r, k).split(",")).contains(p);
    }

    private static boolean connects(Map<String, Object> out, Map<String, Object> in, String... ports) {
        for (String p : ports)
            if (port(out, "outputPorts", p) && port(in, "inputPorts", p))
                return true;
        return false;
    }

    static boolean compatible(String kind, List<Map<String, Object>> rows) {
        var a = rows.get(0);
        var b = rows.get(1);
        return switch (kind) {
            case "electric", "bass" -> connects(a, b, "INSTRUMENT_635");
            case "acoustic" -> "STEEL6".equals(value(a, "stringSpec")) && value(a, "stringSpec").equals(value(b,
                "stringSpec"));
            case "digital-piano", "keyboard", "electronic-drum" -> connects(a, b, "HEADPHONE_35", "HEADPHONE_635");
            case "studio" -> connects(a, b, "XLR") && ("DYNAMIC".equals(value(a, "micType")) || "CONDENSER".equals(value(a,
                "micType")) && (Boolean.TRUE.equals(b.get("phantomPower")) || "1".equals(value(b, "phantomPower"))))
                && connects(b, rows.get(2), "HEADPHONE_35", "HEADPHONE_635");
            default -> false;
        };
    }

    private static List<Predicate<Map<String, Object>>> roleTypes(String kind) {
        return switch (kind) {
            case "electric" -> List.of(type("guitar dien"), type("ampli guitar"));
            case "bass" -> List.of(type("guitar bass"), type("ampli bass"));
            case "acoustic" -> List.of(type("guitar acoustic"), type("day guitar"));
            case "digital-piano" -> List.of(type("piano dien"), type("tai nghe"));
            case "keyboard" -> List.of(type("keyboard", "synthesizer"), type("tai nghe"));
            case "electronic-drum" -> List.of(type("trong dien"), type("tai nghe"));
            case "studio" -> List.of(type("microphone"), type("audio interface"), type("tai nghe"));
            default -> List.of();
        };
    }

    public static String companionKind(Map<String, Object> main) {
        return switch (value(main, "instrumentType")) {
            case "guitar dien" -> "electric";
            case "guitar bass" -> "bass";
            case "guitar acoustic" -> "acoustic";
            case "piano dien" -> "digital-piano";
            case "keyboard", "synthesizer" -> "keyboard";
            case "trong dien" -> "electronic-drum";
            default -> "";
        };
    }

    public static List<Map<String, Object>> companions(long variantId, List<Map<String, Object>> source) {
        var main = source.stream().filter(x -> number(x, "variantId") == variantId).findFirst().orElse(null);
        if (main == null)
            return List.of();
        String kind = companionKind(main);
        if (kind.isBlank())
            return List.of();
        var seen = new HashSet<Long>();
        return source.stream().filter(x -> validSelection(kind, List.of(main, x), AiPriceConstraint.none(),
            "")).sorted(Comparator.comparing(AiBundlePlanner::price)).filter(x -> seen.add(number(x, "id"))).limit(4)
            .toList();
    }

    public static boolean validSelection(String kind, List<Map<String, Object>> rows, AiPriceConstraint budget,
        String brand) {
        var roles = roleTypes(kind);
        if (roles.isEmpty() || rows.size() != roles.size())
            return false;
        Set<Long> ids = new HashSet<>();
        BigDecimal total = BigDecimal.ZERO;
        for (int i = 0; i < rows.size(); i++) {
            var r = rows.get(i);
            if (r == null || !roles.get(i).test(r) || !ids.add(number(r, "id")) || number(r, "stock") < 1)
                return false;
            if (i == 0 && brand != null && !brand.isBlank() && !AiPriceConstraint.normalize(value(r, "brandName")).contains(AiPriceConstraint.normalize(brand))
                && !name(r).contains(AiPriceConstraint.normalize(brand)))
                return false;
            total = total.add(price(r));
        }
        return budget.matches(total) && compatible(kind, rows);
    }

    public static Map<String, Object> selectionOptions(String kind, List<Long> selected, AiPriceConstraint budget,
        String brand, List<Map<String, Object>> source) {
        if (selected == null || selected.size() != roleTypes(kind).size() || selected.isEmpty() || selected.stream().anyMatch(Objects::isNull)
            || budget.max() == null)
            throw vn.edu.iuh.musicstore.service.ErrorUtil.bad("Bộ nhạc cụ không hợp lệ");
        var byId = new HashMap<Long, Map<String, Object>>();
        for (var r : source)
            byId.put(number(r, "variantId"), r);
        List<Map<String, Object>> current = new ArrayList<>();
        for (Long id : selected) {
            var r = byId.get(id);
            if (r == null)
                throw vn.edu.iuh.musicstore.service.ErrorUtil.bad("Sản phẩm không còn hàng; hãy nhờ AI gợi ý lại");
            current.add(r);
        }
        var options = new ArrayList<List<Map<String, Object>>>();
        for (int i = 0; i < current.size(); i++) {
            int pos = i;
            var alternatives = source.stream().filter(r -> {
                var combination = new ArrayList<>(current);
                combination.set(pos, r);
                return validSelection(kind, combination, budget, brand);
            }).sorted(Comparator.comparing(AiBundlePlanner::price).thenComparingLong(r -> number(r, "variantId"))).toList();
            options.add(alternatives);
        }
        return Map.of("items", current, "options", options, "valid", validSelection(kind, current, budget,
            brand), "total", current.stream().map(AiBundlePlanner::price).reduce(BigDecimal.ZERO, BigDecimal::add));
    }

    static Plan plan(String kind, AiNeedProfile need, AiPriceConstraint budget, List<Map<String, Object>> source) {
        var p = plans(kind, need, budget, source);
        return p.isEmpty() ? null : p.get(0);
    }

    static List<Plan> plans(String kind, AiNeedProfile need, AiPriceConstraint budget, List<Map<String, Object>> source) {
        String title, note;
        List<Predicate<Map<String, Object>>> roles;
        List<String> labels;
        switch (kind) {
            case "electric" -> {
                title = "Bộ guitar điện";
                labels = List.of("Guitar điện", "Ampli guitar điện");
                roles = List.of(type("guitar dien"), type("ampli guitar"));
                note = "Cùng chuẩn tín hiệu nhạc cụ 6,35 mm. Kiểm tra dây tín hiệu, nguồn điện và phụ kiện thực tế.";
            }
            case "bass" -> {
                title = "Bộ guitar bass";
                labels = List.of("Guitar bass", "Ampli bass");
                roles = List.of(type("guitar bass"), type("ampli bass"));
                note = "Ampli chuyên bass và cổng tín hiệu 6,35 mm. Kiểm tra dây kết nối.";
            }
            case "acoustic" -> {
                title = "Bộ guitar acoustic dây thép";
                labels = List.of("Guitar acoustic", "Dây thay thế");
                roles = List.of(type("guitar acoustic"), type("day guitar"));
                note = "Cùng loại dây thép 6 dây; cần kiểm tra cỡ dây và khuyến nghị của hãng trước khi thay.";
            }
            case "digital-piano", "keyboard", "electronic-drum" -> {
                title = kind.equals("digital-piano") ? "Bộ piano điện" : kind.equals("keyboard") ? "Bộ organ/keyboard" : "Bộ trống điện";
                labels = List.of("Nhạc cụ chính", "Tai nghe có dây");
                roles = List.of(kind.equals("digital-piano") ? type("piano dien") : kind.equals("keyboard")
                    ? type("keyboard", "synthesizer") : type("trong dien"), type("tai nghe"));
                note = "Cổng tai nghe và jack tương thích theo catalog. Kiểm tra adapter, ghế/chân và nguồn điện.";
            }
            case "studio" -> {
                title = "Bộ thu âm giọng hát";
                labels = List.of("Microphone", "Audio interface", "Tai nghe");
                roles = List.of(type("microphone"), type("audio interface"), type("tai nghe"));
                note = "Kết nối XLR và tai nghe có dây tương thích; micro condenser cần phantom 48V. Cần cáp XLR và máy tính/DAW.";
            }
            default -> {
                return List.of();
            }
        }
        List<List<Map<String, Object>>> options = new ArrayList<>();
        for (int i = 0; i < roles.size(); i++) {
            List<Map<String, Object>> available = new ArrayList<>();
            for (var r : source) {
                if (number(r, "stock") <= 0 || number(r, "variantId") <= 0 || !(r.get("price") instanceof Number)
                    || price(r).signum() < 0 || !roles.get(i).test(r))
                    continue;
                if (i == 0 && (!need.brandMatches(r, need.brand()) || need.headphoneRequired() && !AiNeedProfile.hasHeadphone(r)))
                    continue;
                if (budget.max() != null && price(r).compareTo(budget.max()) > 0)
                    continue;
                available.add(r);
            }
            if (available.isEmpty())
                return List.of();
            options.add(available.stream().sorted(Comparator.comparing(AiBundlePlanner::price).thenComparingLong(r -> number(r,
                "variantId"))).toList());
        }
        var cheap = Comparator.comparing(Candidate::total).thenComparing(Comparator.comparingInt(Candidate::fit).reversed());
        BigDecimal target = budget.max() == null ? BigDecimal.ZERO : budget.max().multiply(new BigDecimal("0.85"));
        var balanced = Comparator.comparingInt(Candidate::fit).reversed().thenComparing(c -> c.total().subtract(target)
            .abs()).thenComparing(Candidate::total);
        var accessory = Comparator. < Candidate, BigDecimal > comparing(c -> price(c.rows().get(1))).reversed().thenComparing(Comparator.comparingInt(Candidate::fit)
            .reversed()).thenComparing(Candidate::total);
        List<Comparator<Candidate>> rankings = List.of(cheap, balanced, accessory);
        List<List<Candidate>> best = List.of(new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
        choose(kind, options, 0, new ArrayList<>(), BigDecimal.ZERO, budget, need, c -> {
            for (int i = 0; i < rankings.size(); i++) {
                var list = best.get(i);
                var cmp = rankings.get(i);
                var existing = list.stream().filter(x -> ids(x).equals(ids(c))).findFirst().orElse(null);
                if (existing != null) {
                    if (cmp.compare(c, existing) >= 0)
                        continue;
                    list.remove(existing);
                }
                list.add(c);
                list.sort(cmp);
                if (list.size() > 3)
                    list.remove(3);
            }
        });
        if (best.get(0).isEmpty())
            return List.of();
        List<Plan> out = new ArrayList<>();
        Set<List<Long>> seen = new HashSet<>();
        List<String> names = List.of("Tiết kiệm", "Cân bằng", "Ưu tiên " + labels.get(1).toLowerCase(Locale.ROOT));
        for (int i = 0; i < rankings.size(); i++) {
            var pick = best.get(i).stream().filter(c -> !seen.contains(ids(c))).min(rankings.get(i)).orElse(null);
            if (pick == null)
                break;
            seen.add(ids(pick));
            List<Map<String, Object>> items = new ArrayList<>();
            for (int j = 0; j < pick.rows().size(); j++) {
                var row = new LinkedHashMap<>(pick.rows().get(j));
                row.put("bundleRole", labels.get(j));
                row.put("quantity", 1);
                items.add(row);
            }
            String why = switch (i) {
                case 0 -> "Tổng chi phí thấp nhất trong tập tương thích.";
                case 1 -> "Ưu tiên mức độ phù hợp nhu cầu, cân đối ngân sách.";
                default -> "Dành tỷ trọng chi phí cao hơn cho thiết bị phụ; giá cao không đồng nghĩa chất lượng cao.";
            };
            out.add(new Plan(names.get(i) + " · " + title, items, pick.total(), why + " " + note));
        }
        return out;
    }

    private static List<Long> ids(Candidate c) {
        return c.rows().stream().map(r -> number(r, "id")).toList();
    }

    private static void choose(String kind, List<List<Map<String, Object>>> options, int i, List<Map<String,
        Object>> rows, BigDecimal total, AiPriceConstraint budget, AiNeedProfile need, java.util.function.Consumer<Candidate> out) {
        if (budget.max() != null && (total.compareTo(budget.max()) > 0 || budget.maxExclusive() && total.compareTo(budget.max()) == 0))
            return;
        if (i == options.size()) {
            if (budget.matches(total) && compatible(kind, rows)) {
                int fit = need.relevance(rows.get(0));
                if (need.beginner())
                    fit += rows.stream().mapToInt(r -> AiPriceConstraint.normalize(value(r, "skillLevel")).contains("moi bat dau")
                        ? 20 : 0).sum();
                out.accept(new Candidate(List.copyOf(rows), total, fit));
            }
            return;
        }
        for (var r : options.get(i)) {
            if (budget.max() != null && total.add(price(r)).compareTo(budget.max()) > 0)
                break;
            if (rows.stream().anyMatch(x -> number(x, "id") == number(r, "id")))
                continue;
            rows.add(r);
            if (rows.size() == 2 && kind.equals("studio") && !connects(rows.get(0), rows.get(1), "XLR")) {
                rows.remove(rows.size() - 1);
                continue;
            }
            choose(kind, options, i + 1, rows, total.add(price(r)), budget, need, out);
            rows.remove(rows.size() - 1);
        }
    }
}
