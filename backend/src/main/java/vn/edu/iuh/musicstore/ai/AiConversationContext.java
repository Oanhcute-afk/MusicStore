package vn.edu.iuh.musicstore.ai;

import java.time.Instant;
import java.util.*;
import java.math.BigDecimal;

/** Bounded, temporary search criteria; independent of Gemini's message window and analytics consent. */
final class AiConversationContext {
    record Criteria(AiNeedProfile need, AiPriceConstraint price, String bundle, BigDecimal lastBundleTotal,
        Instant expires) {}

    private final LinkedHashMap<String, Criteria> sessions = new LinkedHashMap<>(16, .75f, true);
    synchronized Criteria get(String key) {
        Criteria c = sessions.get(key);
        if (c != null && !c.expires().isAfter(Instant.now())) {
            sessions.remove(key);
            return null;
        }
        return c;
    }

    synchronized void put(String key, Criteria c) {
        sessions.entrySet().removeIf(e -> !e.getValue().expires().isAfter(Instant.now()));
        sessions.put(key, c);
        while (sessions.size() > 500)
            sessions.remove(sessions.keySet().iterator().next());
    }

    synchronized void prune() {
        sessions.entrySet().removeIf(e -> !e.getValue().expires().isAfter(Instant.now()));
    }

    synchronized void clearPrefix(String prefix) {
        sessions.keySet().removeIf(k -> k.startsWith(prefix));
    }

    synchronized void clear(String key) {
        sessions.remove(key);
    }

    static boolean has(String s, String... words) {
        for (String w : words)
            if (s.contains(w))
                return true;
        return false;
    }

    static boolean reset(String s) {
        return has(s, "bat dau lai", "xoa ngu canh", "cuoc tro chuyen moi", "doi chu de", "tim lai tu dau");
    }

    static String subtype(String s) {
        if (has(s, "guitar dien", "electric guitar"))
            return "guitar dien";
        if (has(s, "guitar bass", "bass guitar"))
            return "guitar bass";
        if (has(s, "guitar acoustic", "acoustic guitar", "guitar day thep"))
            return "guitar acoustic";
        if (has(s, "guitar classic", "guitar classical", "guitar nylon"))
            return "guitar classic";
        if (has(s, "smart guitar", "guitar thong minh"))
            return "smart guitar";
        if (has(s, "grand piano"))
            return "grand piano";
        if (has(s, "piano dien", "digital piano"))
            return "piano dien";
        if (has(s, "piano co", "upright piano"))
            return "piano co";
        if (has(s, "trong dien", "electronic drum"))
            return "trong dien";
        if (has(s, "trong co", "acoustic drum"))
            return "trong co";
        if (has(s, "cajon"))
            return "cajon";
        if (has(s, "snare"))
            return "snare";
        if (has(s, "trumpet"))
            return "trumpet";
        if (has(s, "trombone"))
            return "trombone";
        if (has(s, "saxophone"))
            return "saxophone";
        if (has(s, "harmonica"))
            return "harmonica";
        return "";
    }

    static boolean matchesSubtype(String type, String name) {
        return switch (type) {
            case "piano co" -> has(name, "piano co", "upright") && !has(name, "dien", "grand");
            case "trong co" -> !has(name, "dien", "cajon", "snare", "pad") && has(name, "bo trong", "trong co");
            case "guitar classic" -> has(name, "guitar classic", "guitar classical", "guitar nylon");
            default -> name.contains(type);
        };
    }

    static boolean bundleRequest(String s) {
        return has(s, "combo", "tron bo", "ca bo", "bo nhac cu", "bo guitar", "bo piano", "bo thu am", "bo thiet bi",
            "bo organ", "bo keyboard", "set up", "setup", "can mua nhung gi", "can mua gi", "can nhung gi",
            "can them gi", "kem ampli", "kem amply", "kem amplifier");
    }

    static String bundleKind(String s) {
        if (has(s, "guitar bass", "bass guitar"))
            return "bass";
        if (has(s, "guitar dien", "electric guitar"))
            return "electric";
        if (has(s, "guitar acoustic", "guitar day thep"))
            return "acoustic";
        if (has(s, "thu am", "home studio", "phong thu", "recording"))
            return "studio";
        if (has(s, "piano dien", "digital piano"))
            return "digital-piano";
        if (has(s, "organ", "keyboard"))
            return "keyboard";
        if (has(s, "trong dien", "electronic drum"))
            return "electronic-drum";
        return "";
    }

    static boolean refinement(String s, AiNeedProfile n, AiPriceConstraint p) {
        return AiNeedProfile.brandPreference(s) || AiNeedProfile.releaseBrand(s) || has(s, "khong uu tien",
            "khong can uu tien", "bo uu tien", "khong can phim", "khong quan trong phim", "khong can mang theo",
            "khong can de mang", "khong uu tien nhe", "khong bat buoc", "tap vao buoi toi", "tap buoi toi",
            "tap vao ban dem", "tap ban dem", "tap toi", "dem khuya", "buoi toi", "khong muon dan qua nang",
            "khong qua nang", "dan nhe", "trong luong nhe", "nang ngan sach", "tang ngan sach", "giam ngan sach",
            "them yeu cau", "chi ", "them dieu kien", "giu nguyen", "re hon", "dat hon", "cao hon", "thap hon",
            "ngan sach", "bo gioi han", "khong gioi han", "khong can hang", "khong gioi han hang", "hang nao cung duoc",
            "thuong hieu nao cung duoc", "bo thuong hieu", "doi sang hang", "doi sang", "chuyen sang", "con hang",
            "cho nguoi moi", "cho tre", "nho gon", "de mang theo", "yen tinh", "trung cap", "khong can nho gon",
            "khong can di dong", "khong can cho nguoi moi", "khong can yen tinh", "khong can cho tre", "khong can combo",
            "khong can tron bo", "tai nghe", "cong tai nghe", "cam giac phim", "chi mua dan", "chi tim tung",
            "bat ky dong", "khong gioi han dong")
            || (s.length() < 85 && (p.specified() || !n.brand().isBlank()) && n.categories().isEmpty());
    }

    static Criteria resolve(String question, Criteria old, BigDecimal previousLowest) {
        return resolve(question, old, previousLowest, question);
    }
    // Only the original customer text determines hard constraints. Semantic expansion may supply soft signals only.
    static Criteria resolve(String question, Criteria old, BigDecimal previousLowest, String semanticQuestion) {
        String s = AiPriceConstraint.normalize(question).strip();
        AiNeedProfile next = AiNeedProfile.parse(question);
        AiNeedProfile soft = AiNeedProfile.parse(semanticQuestion);
        AiPriceConstraint price = AiPriceConstraint.parse(question);
        boolean bundle = bundleRequest(s);
        String kind = bundleKind(s);
        boolean keep = old != null && !reset(s) && (refinement(s, next, price) || (old.bundle().equals("unknown")
            && !kind.isBlank()) || (bundle && next.categories().isEmpty()) || (!old.bundle().isBlank() && !kind.isBlank()
            && !bundle && s.length() < 85 && has(s, "doi sang", "chuyen sang", "con ", "chi ")));
        if (keep && !old.bundle().equals("unknown") && !next.categories().isEmpty() && !old.need().categories().isEmpty()
            && Collections.disjoint(next.categories(), old.need().categories()) && !bundle && !(next.categories().equals(Set.of(10L))
            && (next.headphonePreferred() || next.headphoneRequired())) && !has(s, "doi sang", "chuyen sang",
            "con "))
            keep = false;
        boolean newFamily = old != null && !next.categories().isEmpty() && !old.need().categories().isEmpty()
            && Collections.disjoint(next.categories(), old.need().categories()) && !(next.categories().equals(Set.of(10L))
            && (next.headphonePreferred() || next.headphoneRequired()));
        boolean explicitNewTopic = old != null && has(s, "bay gio tim", "tim loai khac", "chuyen chu de", "doi chu de",
            "khong tim nua", "bat dau lai", "tu van sang");
        // New instrument family starts a new search. Retain budget only on an explicit request.
        if ((newFamily && !bundle && !old.bundle().equals("unknown")) || explicitNewTopic)
            keep = false;
        AiNeedProfile prev = keep ? old.need() : null;
        Set<Long> cats = prev != null && (next.categories().isEmpty() || next.categories().equals(Set.of(10L))
            && (next.headphonePreferred() || next.headphoneRequired())) ? prev.categories() : next.categories();
        String brand = next.brand().isBlank() && next.preferredBrand().isBlank() && prev != null ? prev.brand() : next.brand();
        String preferred = next.preferredBrand().isBlank() && next.brand().isBlank() && prev != null ? prev.preferredBrand() : next.preferredBrand();
        String alternative = next.alternativeBrand().isBlank() && next.preferredBrand().isBlank() && next.brand().isBlank()
            && prev != null ? prev.alternativeBrand() : next.alternativeBrand();
        if (AiNeedProfile.releaseBrand(s) || has(s, "khong uu tien", "khong can uu tien", "bo uu tien") && prev != null
            && (!prev.preferredBrand().isBlank() && s.contains(prev.preferredBrand()) || !prev.brand().isBlank()
            && s.contains(prev.brand()))) {
            brand = "";
            preferred = "";
            alternative = "";
        }
        if (has(s, "chi can", "chi mua", "chi chon", "bat buoc", "phai la") && !next.brand().isBlank()) {
            brand = next.brand();
            preferred = "";
            alternative = "";
        }
        boolean keyFeel = (next.keyFeelPreferred() || prev != null && prev.keyFeelPreferred()) && !has(s, "khong can phim",
            "khong quan trong phim", "khong uu tien phim", "bo uu tien phim");
        boolean headphoneRequired = (next.headphoneRequired() || prev != null && prev.headphoneRequired())
            && !has(s, "khong can tai nghe", "khong can cong tai nghe", "khong bat buoc tai nghe", "khong bat buoc co tai nghe",
            "khong bat buoc co cong tai nghe", "khong bat buoc co jack tai nghe");
        boolean headphonePreferred = (next.headphonePreferred() || prev != null && prev.headphonePreferred()
            || prev != null && prev.headphoneRequired() && has(s, "khong bat buoc")) && !headphoneRequired
            && !has(s, "khong can tai nghe", "khong can cong tai nghe");
        if (has(s, "khong can hang", "khong gioi han hang", "hang nao cung duoc", "thuong hieu nao cung duoc",
            "bo thuong hieu"))
            brand = "";
        String sub = subtype(s);
        if (sub.isBlank() && prev != null && (next.categories().isEmpty() || cats.equals(prev.categories())))
            sub = subtype(prev.text());
        if (has(s, "bat ky dong", "khong gioi han dong"))
            sub = "";
        boolean compact = (next.compact() || soft.compact() || prev != null && prev.compact()) && !has(s, "khong can nho gon");
        boolean portable = (next.portable() || soft.portable() || prev != null && prev.portable()) && !has(s,
            "khong can di dong", "khong can mang theo", "khong can de mang", "khong uu tien nhe");
        boolean beginner = (next.beginner() || soft.beginner() || prev != null && prev.beginner()) && !has(s,
            "khong can cho nguoi moi", "trung cap", "chuyen nghiep");
        boolean children = (next.children() || soft.children() || prev != null && prev.children()) && !has(s,
            "khong can cho tre");
        boolean quiet = (next.quiet() || soft.quiet() || prev != null && prev.quiet()) && !has(s, "khong can yen tinh",
            "khong uu tien yen tinh", "khong can it on");
        boolean aesthetic = (next.aesthetic() || soft.aesthetic() || prev != null && prev.aesthetic()) && !has(s,
            "khong can dep", "khong uu tien thiet ke");
        String needText = (has(s, "bat ky dong", "khong gioi han dong") ? "" : sub)
            + (compact && next.compact() ? " nho gon" : "") + (portable && next.portable() ? " de mang" : "")
            + (children && next.children() ? " cho tre" : "");
        AiNeedProfile need = new AiNeedProfile(needText, cats, brand, compact, portable, beginner, children,
            quiet, aesthetic, next.explicitlyAll(), next.accessoryRequested() || prev != null && prev.accessoryRequested(),
            next.audioRequested() || prev != null && prev.audioRequested(), preferred, headphonePreferred,
            headphoneRequired, alternative, keyFeel);
        if (!price.specified() && (keep || old != null && has(s, "giu nguyen ngan sach", "giu ngan sach", "cung ngan sach",
            "ngan sach nhu cu")))
            price = old.price();
        if (has(s, "bo gioi han gia", "khong gioi han gia", "khong gioi han ngan sach", "bo ngan sach"))
            price = AiPriceConstraint.none();
        else if (!AiPriceConstraint.parse(question).specified() && keep && previousLowest != null && has(s,
            "re hon", "thap hon"))
            price = new AiPriceConstraint(null, false, previousLowest, true);
        String plan = bundle ? (kind.isBlank() && prev != null ? (!old.bundle().isBlank() ? old.bundle() : bundleKind(prev.text())) : kind) : keep
            ? old.bundle() : "";
        if (bundle && plan.isBlank())
            plan = "unknown";
        if ("unknown".equals(plan) && !kind.isBlank())
            plan = kind;
        if (keep && !old.bundle().isBlank() && !kind.isBlank() && !bundle)
            plan = kind;
        if (has(s, "chi tim tung", "khong can combo", "khong can tron bo", "chi mua dan"))
            plan = "";
        if (!plan.isBlank() && !plan.equals("unknown")) {
            long primary = switch (plan) {
                case "electric", "bass", "acoustic" -> 1L;
                case "digital-piano" -> 2L;
                case "keyboard" -> 3L;
                case "electronic-drum" -> 4L;
                case "studio" -> 10L;
                default -> 0L;
            };
            if (primary > 0)
                need = new AiNeedProfile(need.text(), Set.of(primary), need.brand(), need.compact(), need.portable(),
                    need.beginner(), need.children(), need.quiet(), need.aesthetic(), need.explicitlyAll(),
                    need.accessoryRequested(), need.audioRequested(), need.preferredBrand(), need.headphonePreferred(),
                    need.headphoneRequired(), need.alternativeBrand(), need.keyFeelPreferred());
        }
        return new Criteria(need, price, plan, null, Instant.now().plusSeconds(1800));
    }
}
