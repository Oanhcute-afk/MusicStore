package vn.edu.iuh.musicstore.ai;

import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class ComparisonOutputTest {
    private final Map<String, Object> a = Map.of("id", 1L, "name", "Korg B2");
    private final Map<String, Object> b = Map.of("id", 2L, "name", "Yamaha YDP-145");
    private final Map<String, Object> c = Map.of("id", 3L, "name", "Kawai ES120");

    @Test
    void acceptsOnlyExactSelectionAndOrder() {
        var two = List.of(a, b);
        var three = List.of(a, b, c);
        assertEquals(5, ComparisonOutput.parse(ComparisonGeminiTest.fullAnswer(two), two).orElseThrow().size());
        assertEquals(6, ComparisonOutput.parse(ComparisonGeminiTest.fullAnswer(three), three).orElseThrow().size());
        assertTrue(ComparisonOutput.parse(ComparisonGeminiTest.fullAnswer(two), three).isEmpty());
        assertTrue(ComparisonOutput.parse(ComparisonGeminiTest.fullAnswer(three), List.of(a, c, b)).isEmpty());
    }

    @Test
    void rejectsWrongModelNameOrDuplicateMarker() {
        var three = List.of(a, b, c);
        String valid = ComparisonGeminiTest.fullAnswer(three);
        assertTrue(ComparisonOutput.parse(valid.replace("Kawai ES120", "Yamaha YDP-145"), three).isEmpty());
        assertTrue(ComparisonOutput.parse(valid.replace("[[MODEL_3]]", "[[MODEL_2]]"), three).isEmpty());
        assertTrue(ComparisonOutput.parse(valid.replace("[[BEFORE_BUYING]]", ""), three).isEmpty());
    }
}
