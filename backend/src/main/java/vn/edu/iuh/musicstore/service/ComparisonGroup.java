package vn.edu.iuh.musicstore.service;

import java.util.*;

public final class ComparisonGroup {
    private ComparisonGroup() {}

    public static String of(Long categoryId, String name, String description) {
        String n = CatalogText.normalize(name), d = CatalogText.normalize(description), c = Objects.toString(categoryId,
            "");
        List<String> keys = switch (c) {
            case "1" -> List.of("smart guitar", "guitar bass|bass", "guitar dien|electric guitar", "guitar classic|classical guitar|classic",
                "guitar acoustic|acoustic guitar|acoustic");
            case "2" -> List.of("grand piano|grand", "piano co|upright", "piano dien|digital piano");
            case "3" -> List.of("synthesizer|workstation", "keyboard|organ");
            case "4" -> List.of("snare", "cajon", "trong dien|electronic drum|trong pad", "trong co|bo trong|acoustic drum");
            case "5" -> List.of("cello", "violin dien|electric violin", "violin");
            case "6" -> List.of("ukulele");
            case "7" -> List.of("saxophone", "harmonica", "trumpet", "trombone", "flute", "recorder", "sao");
            case "10" -> List.of("ampli bass", "ampli acoustic", "ampli keyboard", "ampli guitar|ampli", "microphone|micro",
                "tai nghe", "audio interface", "loa kiem am|loa", "mixer", "midi controller|midi");
            default -> List.of();
        };
        for (String source : List.of(n, d))
            for (String key : keys)
                for (String alias : key.split("\\|"))
                    if ((" " + source + " ").contains(" " + alias + " "))
                        return c + ":" + key.split("\\|")[0];
        return c + ":other";
    }
}
