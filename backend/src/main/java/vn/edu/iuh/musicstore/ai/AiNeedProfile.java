package vn.edu.iuh.musicstore.ai;

import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Deterministic Vietnamese intent/need extraction. This is a relevance filter,
 * not a claim that a product has technical specifications absent from MariaDB.
 */
public record AiNeedProfile(String text, Set<Long> categories, String brand,
    boolean compact, boolean portable, boolean beginner,
    boolean children, boolean quiet, boolean aesthetic,
    boolean explicitlyAll, boolean accessoryRequested,
    boolean audioRequested, String preferredBrand, boolean headphonePreferred, boolean headphoneRequired, String alternativeBrand,
    boolean keyFeelPreferred) {
    // Compatibility with existing callers/tests; preferences are explicit separate fields.
    public AiNeedProfile(String text, Set<Long> categories, String brand, boolean compact, boolean portable,
        boolean beginner, boolean children, boolean quiet, boolean aesthetic, boolean explicitlyAll, boolean accessoryRequested,
        boolean audioRequested) {
        this(text, categories, brand, compact, portable, beginner, children, quiet, aesthetic, explicitlyAll,
            accessoryRequested, audioRequested, "", false, false, "", false);
    }

    static boolean brandPreference(String s) {
        return has(s, "uu tien", "thich hang", "thich yamaha", "thich roland", "thich fender", "thi cung duoc",
            "van can nhac", "hang khac cung duoc", "thuong hieu khac cung duoc");
    }

    static boolean releaseBrand(String s) {
        return has(s, "khong can hang", "khong gioi han hang", "hang nao cung duoc", "thuong hieu nao cung duoc",
            "bo thuong hieu", "khong uu tien hang", "khong can uu tien hang", "bo uu tien hang", "khong can uu tien thuong hieu");
    }

    public boolean brandMatches(Map<String, Object> row, String value) {
        String actual = AiPriceConstraint.normalize(Objects.toString(row.get("brandName"), ""));
        return value.isBlank() || (!actual.isBlank() ? actual.equals(value) : AiPriceConstraint.normalize(Objects.toString(row.get("name"),
            "")).contains(value));
    }

    static boolean hasHeadphone(Map<String, Object> row) {
        return java.util.Arrays.stream(Objects.toString(row.get("outputPorts"), "").split("[,;|\\s]+")).anyMatch(p -> p.equals("HEADPHONE_35")
            || p.equals("HEADPHONE_635"));
    }

    public static AiNeedProfile parse(String question) {
        String s = AiPriceConstraint.normalize(question);
        Set<Long> categories = new LinkedHashSet<>();
        boolean accessories = has(s, "phu kien", "day guitar", "day dan", "bo day", "day thay", "pedal", "bao dan");
        boolean audio = has(s, "ampli", "amply", "amplifier", "loa guitar", "tai nghe", "microphone", "audio interface",
            "mixer", "loa kiem am");
        boolean headphone = has(s, "tai nghe", "headphone");
        boolean headphoneFeature = headphone && has(s, "co tai nghe", "cam tai nghe", "cong tai nghe", "jack tai nghe",
            "dung tai nghe", "qua tai nghe", "tap voi tai nghe", "ket noi tai nghe");
        boolean headphoneRequired = headphoneFeature && has(s, "bat buoc co tai nghe", "bat buoc co cong tai nghe",
            "bat buoc co jack tai nghe", "phai co tai nghe", "phai co cong tai nghe", "phai co jack tai nghe",
            "bat buoc cam tai nghe", "phai cam tai nghe");
        if (headphoneFeature && has(s, "piano", "keyboard", "organ", "guitar", "trong dien") && !has(s, "bo thu am",
            "mua tai nghe", "kem tai nghe", "combo"))
            audio = has(s, "ampli", "amply", "amplifier", "loa guitar", "microphone", "audio interface", "mixer",
                "loa kiem am");
        if (accessories)
            categories.add(9L);
        if (audio)
            categories.add(10L);
        if (!accessories && !audio && has(s, "guitar", "ghi ta"))
            categories.add(1L);
        if (has(s, "piano", "duong cam"))
            categories.add(2L);
        if (has(s, "keyboard", "organ", "dan phim dien"))
            categories.add(3L);
        // 'trong' without diacritics often means 'inside', not 'drums'.
        if ((question != null && question.toLowerCase().contains("trống"))
            || has(s, "bo trong", "trong dien", "trong co", "drum kit", "drumset", "cajon", "snare"))
            categories.add(4L);
        if (has(s, "violin", "vi o long", "violin", "dan vi"))
            categories.add(5L);
        if (has(s, "ukulele", "uku le le"))
            categories.add(6L);
        if ((question != null && question.toLowerCase().contains("sáo"))
            || has(s, "recorder", "harmonica", "ken harmonica", "ken sao", "saxophone", "trumpet", "trombone",
            "flute"))
            categories.add(7L);
        if (has(s, "dan tranh", "dan bau", "dan toc", "truyen thong"))
            categories.add(8L);
        String brand = "";
        int firstBrand = Integer.MAX_VALUE;
        java.util.Map<String, Integer> mentioned = new java.util.HashMap<>();
        for (String b : new String[] {
            "yamaha", "fender", "roland", "casio", "suzuki",
                "kala", "ibanez", "cordoba", "pearl", "daddario", "kawai", "korg", "nux", "taylor", "martin",
                "marshall", "boss", "lava", "shure", "focusrite", "audio-technica", "akai", "hohner", "meinl",
                "stentor", "tama"
        }) {
            int at = s.indexOf(b);
            if (at >= 0) {
                mentioned.put(b, at);
                if (at < firstBrand) {
                    brand = b;
                    firstBrand = at;
                }
            }
        }
        boolean strict = has(s, "chi mua " + brand, "chi chon " + brand, "chi lay " + brand, "chi hang " + brand,
            "chi " + brand, "bat buoc hang " + brand, "bat buoc " + brand, "phai la " + brand, "phai hang "
            + brand, "chi tim " + brand);
        String preferred = !brand.isBlank() && !strict && (has(s, "uu tien " + brand, "uu tien hang " + brand,
            "thich " + brand, "thich hang " + brand, "nghieng ve " + brand, "uu tien thuong hieu " + brand,
            "van can nhac", "hang khac cung duoc", "thuong hieu khac cung duoc")) ? brand : "";
        final String first = brand;
        String alternative = !preferred.isBlank() && has(s, "nhung", "hoac", "neu", "can nhac") ? mentioned.entrySet()
            .stream().filter(e -> !e.getKey().equals(first)).min(Map.Entry.comparingByValue()).map(Map.Entry::getKey)
            .orElse("") : "";
        if (releaseBrand(s) || !brand.isBlank() && has(s, "khong uu tien " + brand, "khong can uu tien " + brand)) {
            brand = "";
            preferred = "";
            alternative = "";
        } else if (!preferred.isBlank())
            brand = "";
        return new AiNeedProfile(s, Set.copyOf(categories), brand,
            has(s, "nho gon", "gon nhe", "kich thuoc nho", "nho xinh", "it chiem cho", "nha chat", "khong gian hep"),
            has(s, "de mang", "mang theo", "di dong", "du lich", "di chuyen", "xach tay", "mang di", "di cong tac",
            "dem theo", "thuong xuyen di xa", "khong muon dan qua nang", "khong qua nang", "khong muon qua nang",
            "dan nhe", "trong luong nhe"),
            has(s, "moi bat dau", "nguoi moi", "de hoc", "nhap mon", "tap choi", "de choi"),
            has(s, "tre em", "tre nho", "cho be", "hoc sinh", "cho con", "be 8 tuoi", "be 6 tuoi", "be 7 tuoi"),
            has(s, "it on", "khong on", "yen tinh", "chung cu", "phong ngu", "hang xom", "khong lam phien",
            "tap ban dem", "khong danh thuc", "tap vao buoi toi", "tap buoi toi", "tap vao ban dem", "tap toi"),
            has(s, "dep", "xinh", "sang trong", "bat mat", "thiet ke"),
            has(s, "tat ca", "toan bo", "liet ke het", "xem het", "day du danh sach"),
            accessories, audio, preferred, headphoneFeature && !headphoneRequired, headphoneRequired, alternative,
            has(s, "phim tot", "cam giac phim", "phim that", "phim nang", "phim nhay"));
    }

    private static boolean has(String text, String... phrases) {
        for (String phrase : phrases)
            if (text.contains(phrase))
                return true;
        return false;
    }

    public boolean hasSpecificNeed() {
        return !categories.isEmpty() || !brand.isBlank() || compact || portable || beginner || children || quiet
            || aesthetic || !preferredBrand.isBlank() || headphonePreferred || headphoneRequired || keyFeelPreferred;
    }

    public boolean eligible(Map<String, Object> row) {
        long category = number(row.get("categoryId"));
        if (!categories.isEmpty() && !categories.contains(category))
            return false;
        String name = AiPriceConstraint.normalize(String.valueOf(row.getOrDefault("name", "")));
        if (!brandMatches(row, brand))
            return false;
        if (headphoneRequired && !hasHeadphone(row))
            return false;
        String subtype = AiConversationContext.subtype(text);
        String configured = vn.edu.iuh.musicstore.service.InstrumentTaxonomy.type(row);
        if (!subtype.isBlank() && !configured.isBlank() && !configured.equals(subtype))
            return false;
        if (!subtype.isBlank() && configured.isBlank() && !AiConversationContext.matchesSubtype(subtype, name)) {
            String group = vn.edu.iuh.musicstore.service.ComparisonGroup.of(category, name, Objects.toString(row.get("description"),
                ""));
            if (!group.endsWith(":" + subtype))
                return false;
        }
        // Unless requested, guitar strings and amps should NOT be offered as musical instruments.
        if (categories.isEmpty() && (category == 9 || category == 10))
            return false;
        // Portable/compact results cannot include full-size pianos or drum kits by default.
        if (categories.isEmpty() && (compact || portable) && has(text, "nho gon", "de mang", "mang theo", "di dong",
            "gon nhe", "it chiem cho") && (category == 2 || category == 4 || category == 8))
            return false;
        // 4/4 violin is not automatically an appropriate instrument for a small child.
        if (children && categories.isEmpty() && has(text, "tre em", "tre nho", "cho be", "cho tre") && category == 5)
            return false;
        return true;
    }

    public int relevance(Map<String, Object> row) {
        long category = number(row.get("categoryId"));
        String name = AiPriceConstraint.normalize(String.valueOf(row.getOrDefault("name", "")));
        String description = AiPriceConstraint.normalize(String.valueOf(row.getOrDefault("description", "")));
        String skill = AiPriceConstraint.normalize(String.valueOf(row.getOrDefault("skillLevel", "")));
        String context = name + " " + description;
        int score = 10;
        if (!categories.isEmpty() && categories.contains(category))
            score += 65;
        if (!brand.isBlank() && brandMatches(row, brand))
            score += 20;
        if (!preferredBrand.isBlank() && brandMatches(row, preferredBrand))
            score += 65;
        if ((headphonePreferred || quiet) && hasHeadphone(row))
            score += 45;
        if (!alternativeBrand.isBlank() && brandMatches(row, alternativeBrand))
            score += 35;
        if (compact)
            score += switch ((int) category) {
                case 6 -> 95;
                case 7 -> 90;
                case 5 -> 50;
                case 3 -> 28;
                case 1 -> 20;
                default -> 0;
            };
        if (portable)
            score += switch ((int) category) {
                case 6, 7 -> 90;
                case 5 -> 68;
                case 1 -> 48;
                case 3 -> 36;
                default -> 0;
            };
        if (context.contains("di dong") && portable)
            score += 28;
        if (beginner) {
            if (skill.contains("moi bat dau"))
                score += 55;
            else if (skill.contains("moi trinh do"))
                score += 26;
            else if (skill.contains("trung cap"))
                score -= 35;
            if (context.contains("cho nguoi moi") || context.contains("hoc sinh"))
                score += 15;
        }
        if (children)
            score += switch ((int) category) {
                case 7 -> 75;
                case 6 -> 70;
                case 3 -> 45;
                case 1 -> 15;
                default -> 0;
            };
        if (quiet) {
            if (category == 3 || (category == 2 && name.contains("dien")))
                score += 45;
            if (category == 4 && name.contains("dien"))
                score += 40;
            if (category == 4 && !name.contains("dien"))
                score -= 50;
        }
        // Aesthetic preference is subjective; make no unverifiable claims of beauty.
        // Use product diversity in the calling service rather than guessing a beauty score.
        return score;
    }

    public String why() {
        if (compact && portable)
            return "nhỏ gọn, dễ mang theo";
        if (compact)
            return "nhỏ gọn";
        if (portable)
            return "dễ mang theo";
        if (children)
            return "phù hợp để bắt đầu học nhạc cho trẻ";
        if (beginner)
            return "dễ bắt đầu học";
        if (quiet)
            return "phù hợp luyện tập trong không gian nhỏ";
        if (aesthetic)
            return "có thiết kế đáng tham khảo (vẻ đẹp tùy sở thích)";
        if (!categories.isEmpty())
            return "đúng loại nhạc cụ bạn yêu cầu";
        return "theo yêu cầu của bạn";
    }

    private static long number(Object n) {
        return n instanceof Number v ? v.longValue() : - 1;
    }
}
