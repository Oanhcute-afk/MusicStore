package vn.edu.iuh.musicstore.service;

import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class CatalogFacetFilterTest {
    private CatalogFacetFilter.Row row(long id, String category, String brand, String type, String keys, String keyboard,
        long price, boolean eligible, String... colors) {
        return new CatalogFacetFilter.Row(id, category, BigDecimal.valueOf(price), eligible, Map.of("brands",
            Set.of(brand), "instrument_type", Set.of(type), "attr:1", Set.of(keys), "attr:2", Set.of(keyboard),
            "color", new HashSet<>(Arrays.asList(colors))));
    }

    private final List<CatalogFacetFilter.Row> rows = List.of(row(1, "2", "1", "piano dien", "88", "Phím búa",
        9000000, true, "Đen", "Đen", "Trắng"),
        row(2, "2", "2", "piano dien", "88", "Phím búa", 12000000, true, "Đen"),
        row(3, "2", "3", "piano dien", "61", "Phím cảm ứng lực", 6000000, true, "Đen"),
        row(4, "2", "1", "piano co", "88", "Cơ", 130000000, true, "Đen"),
        row(5, "2", "4", "piano dien", "88", "Phím búa", 8000000, false, "Đen"),
        row(6, "1", "1", "guitar acoustic", "6", "Nylon", 3000000, true, "Nâu"));
    private CatalogFacetFilter.Result evaluate(Map<String, List<String>> params) {
        return CatalogFacetFilter.evaluate(rows, CatalogFacetFilter.parse(params));
    }

    private long count(CatalogFacetFilter.Result r, String group, String value) {
        return r.counts().get(group).get(value);
    }

    @Test
    void orWithinGroupAndAcrossGroups() {
        var r = evaluate(Map.of("categoryId", List.of("2"), "brandId", List.of("1", "2"), "instrumentType",
            List.of("piano dien"), "attr", List.of("1:88", "1:76", "2:Phím búa")));
        assertEquals(Set.of(1L, 2L), r.ids());
        assertEquals(1L, count(r, "brands", "1"));
        assertEquals(1L, count(r, "brands", "2"));
        assertEquals(0L, count(r, "brands", "3"));
        assertEquals(0L, count(r, "attr:1", "76"));
        assertEquals(2L, count(r, "categories", "2"));
    }

    @Test
    void selfExcludingCountsAllowSwitching() {
        var r = evaluate(Map.of("categoryId", List.of("2"), "brandId", List.of("1"), "attr", List.of("1:88"),
            "instrumentType", List.of("piano dien")));
        assertEquals(Set.of(1L), r.ids());
        assertEquals(1L, count(r, "brands", "2"));
        assertEquals(1L, count(r, "instrument_type", "piano co"));
        assertEquals(0L, count(r, "brands", "4"));
        assertEquals(1L, count(r, "categories", "1"));
    }

    @Test
    void countsRespectPriceAndIgnoreOwnPriceGroup() {
        var r = evaluate(Map.of("categoryId", List.of("2"), "attr", List.of("1:88", "2:Phím búa"), "maxPrice",
            List.of("10000000")));
        assertEquals(Set.of(1L), r.ids());
        assertEquals(1L, count(r, "quickPrices", "5to10m"));
        assertEquals(1L, count(r, "quickPrices", "10to20m"));
        assertEquals(0L, count(r, "brands", "2"));
    }

    @Test
    void oneProductCountsOncePerColor() {
        var r = evaluate(Map.of("categoryId", List.of("2"), "brandId", List.of("1"), "instrumentType", List.of("piano dien")));
        assertEquals(1L, count(r, "color", "Đen"));
        assertEquals(1L, count(r, "color", "Trắng"));
    }

    @Test
    void legacyAttributeAndEncodedPunctuation() {
        assertEquals(Set.of(1L, 2L, 4L), evaluate(Map.of("categoryId", List.of("2"), "attributeId", List.of("1"),
            "attributeValue", List.of("88"))).ids());
        var sel = CatalogFacetFilter.parse(Map.of("attr", List.of("10:USB: MIDI, Audio")));
        assertEquals(Set.of("USB: MIDI, Audio"), sel.groups().get("attr:10"));
    }

    @Test
    void zeroResultsKeepOptions() {
        var r = evaluate(Map.of("categoryId", List.of("2"), "brandId", List.of("2"), "attr", List.of("1:61")));
        assertTrue(r.ids().isEmpty());
        assertEquals(1L, count(r, "brands", "3"));
        assertEquals(1L, count(r, "attr:1", "88"));
        assertEquals(0L, count(r, "color", "Đen"));
    }

    @Test
    void invalidInputRejected() {
        assertThrows(IllegalArgumentException.class, () -> CatalogFacetFilter.parse(Map.of("attr", List.of("abc:88"))));
        assertThrows(IllegalArgumentException.class, () -> CatalogFacetFilter.parse(Map.of("minPrice", List.of("20"),
            "maxPrice", List.of("10"))));
        assertThrows(IllegalArgumentException.class, () -> CatalogFacetFilter.parse(Map.of("attr", List.of("1:"))));
    }

    @Test
    void emptyAndOutOfRangePrice() {
        var empty = CatalogFacetFilter.evaluate(List.of(), CatalogFacetFilter.parse(Map.of()));
        assertTrue(empty.ids().isEmpty());
        assertEquals(0L, count(empty, "priceRanges", "under10m"));
        assertEquals(Set.of(2L), evaluate(Map.of("categoryId", List.of("2"), "priceRanges", List.of("10to20m"))).ids());
    }
}
