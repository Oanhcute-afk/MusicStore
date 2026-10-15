package vn.edu.iuh.musicstore.service;

import java.util.*;

public final class InstrumentTaxonomy {
    private InstrumentTaxonomy() {}

    private static final Map<Long, Set<String>> TYPES = Map.ofEntries(Map.entry(1L, Set.of("guitar acoustic",
        "guitar classic", "guitar dien", "guitar bass", "smart guitar")),
        Map.entry(2L, Set.of("piano dien", "piano co", "grand piano")),
        Map.entry(3L, Set.of("keyboard", "synthesizer")),
        Map.entry(4L, Set.of("trong dien", "trong co", "cajon", "snare", "bo go", "drum pad")),
        Map.entry(5L, Set.of("violin", "violin dien", "cello")),
        Map.entry(6L, Set.of("ukulele")),
        Map.entry(7L, Set.of("saxophone", "harmonica", "trumpet", "trombone", "flute", "recorder", "sao")),
        Map.entry(8L, Set.of("dan toc")),
        Map.entry(9L, Set.of("day guitar", "phu kien")),
        Map.entry(10L, Set.of("ampli guitar", "ampli bass", "ampli acoustic", "ampli keyboard", "microphone",
        "tai nghe", "audio interface", "loa kiem am", "mixer", "midi controller")));
    private static final Set<String> PORTS = Set.of("INSTRUMENT_635", "HEADPHONE_35", "HEADPHONE_635", "XLR",
        "USB", "LINE_635", "MIDI");
    public static void validate(vn.edu.iuh.musicstore.model.Product p) {
        if (p.getInstrumentType() != null && !p.getInstrumentType().isBlank() && !TYPES.getOrDefault(p.getCategoryId() == null
            ? - 1L : p.getCategoryId(), Set.of()).contains(p.getInstrumentType()))
            throw ErrorUtil.bad("Dòng nhạc cụ không thuộc danh mục đã chọn");
        p.setInstrumentType(blank(p.getInstrumentType()));
        p.setInputPorts(ports(p.getInputPorts()));
        p.setOutputPorts(ports(p.getOutputPorts()));
        p.setStringSpec(blank(p.getStringSpec()));
        if (p.getStringSpec() != null && !Set.of("STEEL6", "NYLON6", "ELECTRIC6", "BASS4", "BASS5").contains(p.getStringSpec()))
            throw ErrorUtil.bad("Loại dây không hợp lệ");
        p.setMicType(blank(p.getMicType()));
        if (p.getMicType() != null && !Set.of("DYNAMIC", "CONDENSER").contains(p.getMicType()))
            throw ErrorUtil.bad("Loại microphone không hợp lệ");
    }

    private static String blank(String s) {
        return s == null || s.isBlank() ? null : s.strip();
    }

    private static String ports(String value) {
        if (blank(value) == null)
            return null;
        var out = new TreeSet<String>();
        for (String x : value.split(",")) {
            String v = x.strip().toUpperCase(Locale.ROOT);
            if (!PORTS.contains(v))
                throw ErrorUtil.bad("Cổng kết nối không hợp lệ: " + v);
            out.add(v);
        }
        return String.join(",", out);
    }

    public static String group(Long category, String type, String name, String description) {
        return type != null && !type.isBlank() ? category + ":" + type : ComparisonGroup.of(category, name,
            description);
    }

    public static String type(Map<String, Object> row) {
        return Objects.toString(row.get("instrumentType"), "");
    }
}
