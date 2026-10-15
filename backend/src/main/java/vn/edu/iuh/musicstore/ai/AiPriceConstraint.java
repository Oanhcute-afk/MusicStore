package vn.edu.iuh.musicstore.ai;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Price conditions extracted from Vietnamese customer questions; no LLM guesswork. */
public record AiPriceConstraint(BigDecimal min, boolean minExclusive,
    BigDecimal max, boolean maxExclusive) {
    private static final Pattern MONEY = Pattern.compile("(?i)(?<![\\p{L}\\p{N}.,])(\\d{1,3}(?:[.,]\\d{3}){1,3}|\\d+(?:[.,]\\d+)?)\\s*"
        + "(trieu|tr|ty|nghin|ngan|ngan|k|vnd|dong|d)(?![a-z])");
    private static final Pattern SHARED_UNIT_RANGE = Pattern.compile("(?i)(?:tu|khoang|trong khoang)\\s+(\\d+(?:[.,]\\d+)?)\\s*(?:den|toi|-)\\s*"
        + "(\\d+(?:[.,]\\d+)?)\\s*(trieu|tr|ty|nghin|ngan|k|vnd|dong|d)(?![a-z])");
    public static AiPriceConstraint none() {
        return new AiPriceConstraint(null, false, null, false);
    }

    public boolean specified() {
        return min != null || max != null;
    }

    public boolean matches(Object price) {
        if (!(price instanceof Number n))
            return false;
        BigDecimal amount = new BigDecimal(n.toString());
        if (min != null) {
            int c = amount.compareTo(min);
            if (c < 0 || (c == 0 && minExclusive))
                return false;
        }
        if (max != null) {
            int c = amount.compareTo(max);
            if (c > 0 || (c == 0 && maxExclusive))
                return false;
        }
        return true;
    }

    public static String normalize(String s) {
        if (s == null)
            return "";
        return Normalizer.normalize(s.toLowerCase(Locale.ROOT), Normalizer.Form.NFD)
            .replaceAll("\\p{M}", "").replace('đ', 'd');
    }

    private record Amount(BigDecimal value, int start, int end) {}

    private static BigDecimal number(String text, String unit) {
        String raw = text.trim();
        if (raw.matches("\\d{1,3}([.,]\\d{3})+"))
            raw = raw.replace(".", "").replace(",", "");
        else
            raw = raw.replace(',', '.');
        BigDecimal value = new BigDecimal(raw);
        String u = unit.toLowerCase(Locale.ROOT);
        if (u.startsWith("tr"))
            return value.multiply(BigDecimal.valueOf(1_000_000));
        if (u.equals("ty"))
            return value.multiply(BigDecimal.valueOf(1_000_000_000L));
        if (u.equals("k") || u.startsWith("ng"))
            return value.multiply(BigDecimal.valueOf(1_000));
        return value;
    }

    public static AiPriceConstraint parse(String sentence) {
        String text = normalize(sentence);
        Matcher shared = SHARED_UNIT_RANGE.matcher(text);
        if (shared.find()) {
            try {
                BigDecimal a = number(shared.group(1), shared.group(3));
                BigDecimal b = number(shared.group(2), shared.group(3));
                return new AiPriceConstraint(a.min(b), false, a.max(b), false);
            } catch (NumberFormatException ignored) {
                /* Fall through to regular parsing. */
            }
        }
        Matcher matcher = MONEY.matcher(text);
        List<Amount> amounts = new ArrayList<>();
        while (matcher.find()) {
            try {
                amounts.add(new Amount(number(matcher.group(1), matcher.group(2)),
                    matcher.start(), matcher.end()));
            } catch (NumberFormatException ignored) {
                /* Ignore malformed amount. */
            }
        }
        if (amounts.isEmpty())
            return none();
        Amount first = amounts.get(0);
        if (amounts.size() > 1) {
            Amount second = amounts.get(1);
            String between = text.substring(first.end(), second.start());
            String beforeFirst = text.substring(Math.max(0, first.start() - 24), first.start());
            boolean firstAbove = beforeFirst.matches(".*(?:tren|hon|tu|it nhat|>)\\s*$");
            boolean firstBelow = beforeFirst.matches(".*(?:duoi|toi da|khong qua|<)\\s*$");
            boolean secondBelow = between.matches(".*(?:duoi|khong qua|toi da|den|toi|<)\\s*$");
            boolean secondAbove = between.matches(".*(?:tren|hon|tu|it nhat|>)\\s*$");
            if (firstAbove && secondBelow && first.value().compareTo(second.value()) <= 0) {
                return new AiPriceConstraint(first.value(),
                    beforeFirst.matches(".*(?:tren|hon|>)\\s*$"),
                    second.value(), between.matches(".*(?:duoi|<)\\s*$"));
            }
            if (firstBelow && secondAbove && second.value().compareTo(first.value()) <= 0) {
                return new AiPriceConstraint(second.value(), between.matches(".*(?:tren|hon|>)\\s*$"),
                    first.value(), beforeFirst.matches(".*(?:duoi|<)\\s*$"));
            }
            if (between.matches(".*(?:den|toi|-).*")) {
                return new AiPriceConstraint(first.value().min(second.value()), false,
                    first.value().max(second.value()), false);
            }
        }
        String before = text.substring(Math.max(0, first.start() - 34), first.start()).strip();
        // Lower bound: 'trên 7 triệu' EXCLUDES 7 million; 'từ 7 triệu' INCLUDES it.
        if (before.matches(".*(?:tren|hon|lon hon|cao hon|vuot|>)\\s*$"))
            return new AiPriceConstraint(first.value(), true, null, false);
        if (before.matches(".*(?:tu|it nhat|toi thieu|khong duoi|>=)\\s*$")
            || text.substring(first.end()).stripLeading().startsWith("tro len"))
            return new AiPriceConstraint(first.value(), false, null, false);
        if (before.matches(".*(?:duoi|nho hon|thap hon|<)\\s*$"))
            return new AiPriceConstraint(null, false, first.value(), true);
        // Prices described as a budget, 'tối đa', 'không quá', etc. are inclusive upper bounds.
        if (before.matches(".*(?:toi da|khong qua|khong vuot|<=|den|tam|khoang|ngan sach|gia)\\s*$")
            || text.contains("tro xuong"))
            return new AiPriceConstraint(null, false, first.value(), false);
        // For generic search queries, a stated amount is treated as a budget cap.
        return new AiPriceConstraint(null, false, first.value(), false);
    }
}
