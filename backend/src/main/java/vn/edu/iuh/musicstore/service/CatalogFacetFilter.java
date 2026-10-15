package vn.edu.iuh.musicstore.service;

import java.math.BigDecimal;
import java.util.*;

/** Pure filter/count engine. Each row represents one visible product, not one SKU. */
public final class CatalogFacetFilter {
    private CatalogFacetFilter() {}

    public static final String CATEGORY = "categories", PRICE = "price";
    public record Band(String key, BigDecimal min, BigDecimal max, boolean inclusiveMax) {
        boolean includes(BigDecimal p) {
            return (min == null || p.compareTo(min) >= 0) && (max == null || (inclusiveMax ? p.compareTo(max) <= 0 : p.compareTo(max) < 0));
        }
    }

    private static Band band(String key, long min, Long max, boolean inclusive) {
        return new Band(key, BigDecimal.valueOf(min), max == null ? null : BigDecimal.valueOf(max), inclusive);
    }

    public static final List<Band> QUICK = List.of(band("under5m", 0, 4999999L, true), band("5to10m", 5000000,
        9999999L, true), band("10to20m", 10000000, 19999999L, true), band("20to50m", 20000000, 49999999L, true),
        band("50to100m", 50000000, 99999999L, true), band("over100m", 100000000, null, true));
    public static final List<Band> RANGES = List.of(band("under10m", 0, 10000000L, false), band("10to20m",
        10000000, 20000000L, false), band("20to40m", 20000000, 40000000L, false), band("40to100m", 40000000,
        100000000L, false), band("100to300m", 100000000, 300000000L, false), band("over300m", 300000000, null,
        false));
    public record Row(long id, String category, BigDecimal price, boolean eligible, Map<String, Set<String>> options) {}

    public record Selection(Map<String, Set<String>> groups, BigDecimal min, BigDecimal max, Band band) {
        boolean priceMatches(BigDecimal p) {
            return (min == null || p.compareTo(min) >= 0) && (max == null || p.compareTo(max) <= 0) && (band == null
                || band.includes(p));
        }

        String category() {
            return groups.getOrDefault(CATEGORY, Set.of()).stream().findFirst().orElse(null);
        }
    }

    public record Result(Set<Long> ids, Map<String, Map<String, Long>> counts) {}

    static String single(Map<String, List<String>> params, String key) {
        var vals = params.get(key);
        return vals == null || vals.isEmpty() ? null : vals.get(0);
    }

    static Long id(String value) {
        if (value == null || value.isBlank())
            return null;
        try {
            long n = Long.parseLong(value);
            if (n <= 0)
                throw new NumberFormatException();
            return n;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Mã bộ lọc không hợp lệ");
        }
    }

    static BigDecimal decimal(String v) {
        if (v == null || v.isBlank())
            return null;
        try {
            if (v.length() > 24)
                throw new NumberFormatException();
            var n = new BigDecimal(v);
            if (n.signum() < 0 || n.precision() > 18 || Math.abs((long) n.scale()) > 6)
                throw new NumberFormatException();
            return n;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Khoảng giá không hợp lệ");
        }
    }

    private static void add(Map<String, Set<String>> groups, String key, String value) {
        if (value == null || value.isBlank())
            return;
        if (value.length() > 250)
            throw new IllegalArgumentException("Giá trị lọc quá dài");
        groups.computeIfAbsent(key, k -> new LinkedHashSet<>()).add(value);
    }

    public static Selection parse(Map<String, List<String>> params) {
        Map<String, Set<String>> groups = new LinkedHashMap<>();
        Long category = id(single(params, "categoryId"));
        if (category != null)
            add(groups, CATEGORY, category.toString());
        for (String b : params.getOrDefault("brandId", List.of())) {
            Long n = id(b);
            if (n != null)
                add(groups, "brands", n.toString());
        }
        for (String t : params.getOrDefault("instrumentType", List.of()))
            add(groups, "instrument_type", t);
        for (String key : List.of("color", "material", "origin"))
            add(groups, key, single(params, key));
        Long oldId = id(single(params, "attributeId"));
        if (oldId != null) {
            String v = single(params, "attributeValue");
            if (v == null || v.isBlank())
                throw new IllegalArgumentException("Thuộc tính lọc không hợp lệ");
            add(groups, "attr:" + oldId, v);
        }
        for (String entry : params.getOrDefault("attr", List.of())) {
            int sep = entry.indexOf(':');
            if (sep <= 0 || sep == entry.length() - 1)
                throw new IllegalArgumentException("Thuộc tính lọc không hợp lệ");
            Long attr = id(entry.substring(0, sep));
            String value = entry.substring(sep + 1);
            if (attr == null || value.isBlank())
                throw new IllegalArgumentException("Thuộc tính lọc không hợp lệ");
            add(groups, "attr:" + attr, value);
        }
        if (groups.size() > 40 || groups.values().stream().mapToInt(Set::size).sum() > 100)
            throw new IllegalArgumentException("Quá nhiều điều kiện lọc");
        BigDecimal min = decimal(single(params, "minPrice")), max = decimal(single(params, "maxPrice"));
        if (min != null && max != null && min.compareTo(max) > 0)
            throw new IllegalArgumentException("Giá từ không được lớn hơn giá đến");
        String range = single(params, "priceRanges");
        Band band = null;
        if (range != null && !range.isBlank())
            band = RANGES.stream().filter(b -> b.key().equals(range)).findFirst().orElseThrow(() -> new IllegalArgumentException("Chỉ được chọn một khoảng giá hợp lệ"));
        return new Selection(groups, min, max, band);
    }

    private static boolean groupMatches(Row row, String key, Set<String> selected) {
        if (CATEGORY.equals(key))
            return selected.contains(row.category());
        return row.options().getOrDefault(key, Set.of()).stream().anyMatch(v -> selected.stream().anyMatch(s -> v.equalsIgnoreCase(s)));
    }

    private static void increment(Map<String, Map<String, Long>> counts, String group, String value) {
        counts.get(group).merge(value, 1L, Long::sum);
    }

    private static void option(Map<String, Map<String, Long>> counts, String group, String value) {
        counts.computeIfAbsent(group, k -> new LinkedHashMap<>()).putIfAbsent(value, 0L);
    }

    public static Result evaluate(List<Row> rows, Selection selection) {
        Map<String, Map<String, Long>> counts = new LinkedHashMap<>();
        Set<Long> ids = new LinkedHashSet<>();
        String category = selection.category();
        // Keep the category's complete set of options, including zero-count choices.
        for (String key : List.of(CATEGORY, "brands", "color", "material", "origin", "instrument_type", "quickPrices",
            "priceRanges"))
            counts.put(key, new LinkedHashMap<>());
        QUICK.forEach(b -> option(counts, "quickPrices", b.key()));
        RANGES.forEach(b -> option(counts, "priceRanges", b.key()));
        for (Row row : rows) {
            option(counts, CATEGORY, row.category());
            if (category == null || category.equals(row.category()))
                row.options().forEach((key, vs) -> {
                    if (!key.startsWith("attr:") || category != null)
                        vs.forEach(v -> option(counts, key, v));
                });
        }
        selection.groups().forEach((key, vs) -> vs.forEach(v -> option(counts, key, v)));
        for (Row row : rows) {
            if (!row.eligible())
                continue;
            boolean priceOk = selection.priceMatches(row.price());
            // Category switching clears category-dependent selections in the UI.
            if (priceOk && (category == null || !category.equals(row.category())))
                increment(counts, CATEGORY, row.category());
            if (category != null && !category.equals(row.category()))
                continue;
            Set<String> failed = new HashSet<>();
            selection.groups().forEach((key, vs) -> {
                if (!CATEGORY.equals(key) && !groupMatches(row, key, vs))
                    failed.add(key);
            });
            if (!priceOk)
                failed.add(PRICE);
            if (failed.isEmpty()) {
                ids.add(row.id());
                if (category != null)
                    increment(counts, CATEGORY, row.category());
            }
            for (var entry : row.options().entrySet()) {
                String key = entry.getKey();
                if (!counts.containsKey(key))
                    continue;
                if (failed.isEmpty() || (failed.size() == 1 && failed.contains(key)))
                    for (String v : entry.getValue())
                        increment(counts, key, v);
            }
            if (failed.isEmpty() || (failed.size() == 1 && failed.contains(PRICE))) {
                QUICK.stream().filter(b -> b.includes(row.price())).forEach(b -> increment(counts, "quickPrices",
                    b.key()));
                RANGES.stream().filter(b -> b.includes(row.price())).forEach(b -> increment(counts, "priceRanges",
                    b.key()));
            }
        }
        return new Result(ids, counts);
    }
}
