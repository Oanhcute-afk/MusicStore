package vn.edu.iuh.musicstore.service;

import java.text.Normalizer;
import java.util.*;

/** Accent-insensitive lookup; all query tokens must match. A single edit is allowed for words >=4 characters. */
public final class CatalogText {
    private CatalogText() {}

    public static String normalize(String value) {
        return Normalizer.normalize(Objects.toString(value, ""), Normalizer.Form.NFD).replaceAll("\\p{M}+",
            "")
            .toLowerCase(Locale.ROOT).replace('đ', 'd').replaceAll("[^a-z0-9]+", " ").trim();
    }

    static int distance(String a, String b) {
        int[] row = new int[b.length() + 1];
        for (int j = 0; j < row.length; j++)
            row[j] = j;
        for (int i = 1; i <= a.length(); i++) {
            int prev = row[0];
            row[0] = i;
            for (int j = 1; j <= b.length(); j++) {
                int old = row[j];
                row[j] = Math.min(Math.min(row[j] + 1, row[j - 1] + 1), prev + (a.charAt(i - 1) == b.charAt(j - 1)
                    ? 0 : 1));
                prev = old;
            }
        }
        return row[b.length()];
    }

    private static boolean transposition(String a, String b) {
        if (a.length() != b.length())
            return false;
        for (int i = 0; i < a.length() - 1; i++)
            if (a.charAt(i) != a.charAt(i + 1) && (a.substring(0, i) + a.charAt(i + 1) + a.charAt(i) + a.substring(i
                + 2)).equals(b))
                return true;
        return false;
    }

    private static String aliases(String s) {
        return s.replaceAll("\\borgan\\b", "keyboard").replaceAll("\\bkey board\\b", "keyboard");
    }

    public static int score(String query, String searchable) {
        String q = aliases(normalize(query)), text = aliases(normalize(searchable));
        if (q.isEmpty())
            return 0;
        if (text.contains(q))
            return 0;
        String compact = text.replace(" ", "");
        if (q.replace(" ", "").length() >= 3 && compact.contains(q.replace(" ", "")))
            return 1;
        int sum = 0;
        for (String token : q.split(" ")) {
            int best = 100;
            for (String word : text.split(" ")) {
                if (word.equals(token))
                    best = 0;
                else if (word.startsWith(token) && token.length() >= 2)
                    best = Math.min(best, 1);
                else if (token.length() >= 4 && token.chars().allMatch(Character::isLetter) && (distance(token,
                    word) <= 1 || transposition(token, word)))
                    best = Math.min(best, 3);
            }
            if (best == 100)
                return - 1;
            sum += best;
        }
        return sum + 1;
    }
}
