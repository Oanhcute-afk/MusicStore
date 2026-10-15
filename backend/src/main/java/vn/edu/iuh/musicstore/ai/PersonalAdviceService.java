package vn.edu.iuh.musicstore.ai;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.iuh.musicstore.model.User;
import vn.edu.iuh.musicstore.service.CatalogText;
import java.util.*;
import java.util.regex.Pattern;

@Service
public class PersonalAdviceService {
    private final JdbcTemplate db;
    // Bounded, short-lived, per-account/per-conversation state. Never stored in Gemini or persistent chat history.
    private record Key(long user, String conversation) {}

    private record Context(Long orderId, String intent, long expires) {}

    private final Map<Key, Context> contexts = new LinkedHashMap<>();
    private static final Pattern ORDER_CODE = Pattern.compile("(?i)\\b(?:MS|ORD)-[A-Z0-9]+(?:-[A-Z0-9]+)*\\b");
    private synchronized Context context(Key key) {
        if (key == null)
            return null;
        Context c = contexts.get(key);
        if (c != null && c.expires() < System.currentTimeMillis()) {
            contexts.remove(key);
            return null;
        }
        return c;
    }

    private synchronized void clear(Key key) {
        if (key != null)
            contexts.remove(key);
    }

    private synchronized void remember(Key key, Long order, String intent) {
        if (key == null)
            return;
        long now = System.currentTimeMillis();
        contexts.entrySet().removeIf(e -> e.getValue().expires() < now);
        contexts.remove(key);
        while (contexts.size() >= 2048)
            contexts.remove(contexts.keySet().iterator().next());
        contexts.put(key, new Context(order, intent, now + 20 * 60 * 1000L));
    }

    private Key key(User u, String conversation) {
        return u == null || conversation == null ? null : new Key(u.getId(), UUID.fromString(conversation).toString());
    }

    public static boolean refersBack(String q) {
        return q.matches(".*\\b(don do|don nay|don vua roi|don truoc do|don truoc|don hang do|don hang nay|trong don|cay dan do|cay piano do|cay guitar do|nhac cu do|san pham do|ma do|voucher do|ho so do|cai do|no|con lai|bao lau|den dau|khi nao|may ngay)\\b.*");
    }

    private static String followup(String q) {
        if (q.contains("bao hanh"))
            return "warranty";
        if (q.contains("khieu nai") || q.contains("ho so") || q.contains("doi tra") || q.contains("hoan tien"))
            return "case";
        if (q.contains("voucher") || q.contains("coupon") || q.contains("ma giam gia"))
            return "coupon";
        if (q.contains("diem"))
            return "points";
        if (q.contains("mua") || q.contains("nhung gi") || q.contains("gom") || q.contains("san pham") || q.contains("nhac cu"))
            return "purchase";
        if (q.contains("thanh toan") || q.contains("tong tien") || q.contains("bao nhieu tien"))
            return "payment";
        if (q.contains("giao") || q.contains("den dau") || q.contains("don") || q.contains("trang thai"))
            return "order";
        return "";
    }

    private Long order(long id, String code) {
        var rows = db.queryForList("SELECT id FROM orders WHERE customer_id=? AND order_code=?", Long.class,
            id, code);
        return rows.isEmpty() ? null : rows.get(0);
    }

    private Long latest(long id) {
        var rows = db.queryForList("SELECT id FROM orders WHERE customer_id=? ORDER BY created_at DESC,id DESC LIMIT 1",
            Long.class, id);
        return rows.isEmpty() ? null : rows.get(0);
    }

    private Long previous(long id, Long anchor) {
        if (anchor == null)
            return null;
        var rows = db.queryForList("SELECT p.id FROM orders p JOIN orders a ON a.id=? AND a.customer_id=? WHERE p.customer_id=? AND (p.created_at<a.created_at OR (p.created_at=a.created_at AND p.id<a.id)) ORDER BY p.created_at DESC,p.id DESC LIMIT 1",
            Long.class, anchor, id, id);
        return rows.isEmpty() ? null : rows.get(0);
    }
    /** null means a public non-personal question; personal follow-ups never reach provider. */
    @Transactional(readOnly = true)
    public Map<String, Object> answerTurn(String raw, User user, String conversation, boolean reset) {
        String q = CatalogText.normalize(raw);
        Key key = key(user, conversation);
        if (reset) {
            clear(key);
            return null;
        }
        Context old = context(key);
        String intent = intent(raw);
        var matcher = ORDER_CODE.matcher(Objects.toString(raw, ""));
        String code = matcher.find() ? matcher.group() : null;
        boolean back = refersBack(q), continuation = old != null && (q.startsWith("con ") || q.startsWith("the ")
            || q.startsWith("vay "));
        boolean privateQuestion = !intent.isEmpty() || code != null || q.contains("don cua toi") || q.contains("don cua minh")
            || q.contains("lich su don") || q.contains("tai khoan cua toi") || q.contains("don hang cua") || q.contains("diem cua toi")
            || q.contains("diem cua minh");
        String next = followup(q);
        if (intent.equals("order") && Set.of("payment", "purchase").contains(next))
            intent = next;
        if (code == null && old == null && back && (q.contains("don do") || q.contains("don hang do") || q.contains("trong don")
            || q.contains("ho so do") || q.contains("don nay") || (privateQuestion && (q.contains("cay piano do")
            || q.contains("cay guitar do") || q.contains("nhac cu do")))))
            return result("Hãy hỏi mã đơn hàng hoặc đơn gần nhất của bạn trước để xác định ngữ cảnh tra cứu.");
        if (!privateQuestion && old != null && (back || (!next.isEmpty() && q.length() < 75 && continuation)))
            privateQuestion = true;
        if (!privateQuestion) {
            clear(key);
            return null;
        }
        if (user == null || !"CUSTOMER".equals(user.getRole()) || !Boolean.TRUE.equals(user.getIsActive()))
            return result("Vui lòng đăng nhập bằng tài khoản Customer đang hoạt động để tra cứu dữ liệu của chính bạn.");
        long id = user.getId();
        Long selected = null;
        if (code != null) {
            selected = order(id, code);
            if (selected == null) {
                clear(key);
                return result("Không tìm thấy mã đơn trong tài khoản của bạn. Vui lòng kiểm tra lại.");
            }
        } else if (q.contains("gan nhat") || q.contains("moi nhat")) {
            if (Set.of("order", "payment", "purchase").contains(intent) || next.equals("order") || back)
                selected = latest(id);
        } else if (old != null && (back || continuation))
            selected = old.orderId();
        if (intent.isEmpty())
            intent = next.isEmpty() ? (old != null ? old.intent() : "order") : next;
        if (q.contains("don truoc") || q.contains("don hang truoc")) {
            selected = previous(id, old == null ? latest(id) : old.orderId());
            if (selected == null) {
                clear(key);
                return result("Không tìm thấy đơn trước đó trong tài khoản.");
            }
            intent = "order";
        }
        if (q.contains("ma don") && code == null && old == null && !q.contains("gan nhat"))
            return result("Bạn hãy nhập mã đơn hàng cần tra cứu (ví dụ mã hiển thị tại Đơn đã mua).");
        if ((back || continuation) && old != null && selected == null && Set.of("order", "payment", "purchase",
            "warranty", "case").contains(intent))
            return result("Bạn muốn tra cứu đơn nào? Hãy gửi mã đơn hoặc hỏi đơn gần nhất.");
        if (Set.of("order", "payment").contains(intent) && selected == null)
            selected = latest(id);
        if (!Set.of("order", "payment", "purchase", "warranty", "case", "coupon", "points").contains(intent))
            return result("Bạn muốn xem đơn hàng, nhạc cụ đã mua, bảo hành, voucher, điểm hay khiếu nại?");
        Map<String, Object> answer = answerScoped(intent, user, selected);
        remember(key, Set.of("coupon", "points").contains(intent) ? null : selected, intent);
        return answer;
    }

    public PersonalAdviceService(JdbcTemplate db) {
        this.db = db;
    }

    public static String intent(String raw) {
        String q = CatalogText.normalize(raw);
        boolean own = q.matches(".*\\b(toi|minh|cua em|cua anh|cua chi|cua ban)\\b.*");
        if (!own)
            return "";
        if (q.contains("khieu nai") || q.contains("doi tra") || q.contains("hoan tien"))
            return "case";
        if (q.contains("bao hanh"))
            return "warranty";
        if (q.contains("voucher") || q.contains("coupon") || q.contains("ma giam gia"))
            return "coupon";
        if (q.contains("tung mua") || q.contains("da mua") || q.contains("lich su mua"))
            return "purchase";
        if (q.contains("thanh toan") && (q.contains("don") || q.contains("giao dich")))
            return "payment";
        if (q.contains("diem tich luy") || q.contains("khach hang than thiet") || q.contains("diem cua toi")
            || q.contains("diem cua minh"))
            return "points";
        if (q.contains("don hang") || q.contains("don gan nhat") || q.contains("don cua toi") || q.contains("don cua minh"))
            return "order";
        return "";
    }

    @Transactional(readOnly = true)
    public Map<String, Object> answer(String intent, User user) {
        return answerScoped(intent, user, null);
    }

    private Map<String, Object> answerScoped(String intent, User user, Long selected) {
        if (user == null || !"CUSTOMER".equals(user.getRole()) || !Boolean.TRUE.equals(user.getIsActive()))
            return Map.of("reply", "Vui lòng đăng nhập bằng tài khoản Customer đang hoạt động để tra cứu dữ liệu của chính bạn.",
                "mode", "personal-data", "products", List.of(), "sources", List.of());
        long id = user.getId();
        List<Map<String, Object>> rows;
        String heading;
        String scope = selected == null ? "" : " AND o.id=?";
        Object[] args = selected == null ? new Object[] {
            id
        }
        : new Object[] {
            id, selected
        };
        switch (intent) {
            case "order" -> {
                heading = "Đơn hàng của bạn (trạng thái hệ thống, không phải GPS):";
                rows = db.queryForList("SELECT o.order_code,o.status,o.created_at,s.status AS shipping_status,s.tracking_code,o.delivery_min_days,o.delivery_max_days FROM orders o LEFT JOIN shipments s ON s.order_id=o.id WHERE o.customer_id=?"
                    + scope + " ORDER BY o.created_at DESC,o.id DESC LIMIT 1", args);
            }
            case "payment" -> {
                heading = "Thanh toán của đơn hàng:";
                rows = db.queryForList("SELECT o.order_code,o.total_amount,o.refunded_amount,p.method,p.status,p.amount FROM orders o LEFT JOIN payments p ON p.order_id=o.id WHERE o.customer_id=?"
                    + scope + " ORDER BY o.created_at DESC,p.id DESC LIMIT 15", args);
            }
            case "warranty" -> {
                heading = "Bảo hành của bạn (tính từ ngày giao, chỉ đơn đã hoàn tất):";
                rows = db.queryForList("SELECT i.product_name,o.order_code,i.warranty_months,CASE WHEN i.warranty_months>0 THEN DATE(DATE_ADD(o.completed_at,INTERVAL i.warranty_months MONTH)) END AS expires_on,CASE WHEN i.warranty_months>0 THEN GREATEST(0,DATEDIFF(DATE_ADD(o.completed_at,INTERVAL i.warranty_months MONTH),CURRENT_DATE)) END AS remaining_days FROM order_items i JOIN orders o ON o.id=i.order_id WHERE o.customer_id=? AND o.status='DELIVERED' AND o.finalized_at IS NOT NULL AND i.quantity>i.refunded_quantity"
                    + scope + " ORDER BY o.completed_at DESC LIMIT 15", args);
            }
            case "coupon" -> {
                heading = "Voucher chưa sử dụng và còn hiệu lực (cần đáp ứng điều kiện đơn hàng):";
                rows = db.queryForList("SELECT c.code,c.discount_type,c.discount_value,c.min_order_amount,c.max_discount,c.end_at FROM customer_coupons w JOIN coupons c ON c.id=w.coupon_id WHERE w.customer_id=? AND c.is_active=1 AND NOW() BETWEEN c.start_at AND c.end_at AND NOT EXISTS(SELECT 1 FROM orders o WHERE o.customer_id=w.customer_id AND o.coupon_id=c.id AND (o.status<>'CANCELLED' OR o.completed_at IS NOT NULL)) AND (c.usage_limit IS NULL OR c.usage_limit>(SELECT COUNT(*) FROM orders o WHERE o.coupon_id=c.id AND (o.status<>'CANCELLED' OR o.completed_at IS NOT NULL))) ORDER BY c.end_at LIMIT 15",
                    id);
            }
            case "case" -> {
                heading = "Yêu cầu khiếu nại/đổi trả/bảo hành gần nhất:";
                rows = db.queryForList("SELECT c.id AS case_id,o.order_code,c.kind,c.status,c.closed_at FROM order_cases c JOIN orders o ON o.id=c.order_id WHERE o.customer_id=?"
                    + scope + " ORDER BY c.created_at DESC LIMIT 15", args);
            }
            case "purchase" -> {
                heading = selected == null ? "Nhạc cụ đã mua (đã hoàn tất, chưa trả hết):" : "Sản phẩm trong đơn được chọn (số lượng đặt và đã hoàn):";
                rows = db.queryForList("SELECT i.product_name,i.sku,i.quantity AS quantity,i.refunded_quantity,o.order_code FROM order_items i JOIN orders o ON o.id=i.order_id WHERE o.customer_id=?"
                    + (selected == null ? " AND o.status='DELIVERED' AND o.finalized_at IS NOT NULL AND i.quantity>i.refunded_quantity" : scope)
                    + " ORDER BY o.created_at DESC,i.id LIMIT 15", args);
            }
            default -> {
                heading = "Điểm tích lũy có thể sử dụng:";
                rows = db.queryForList("SELECT u.loyalty_points,COALESCE(a.rank_points,u.loyalty_points) AS rank_points,COALESCE(a.recovery_points,0) AS recovery_points FROM users u LEFT JOIN loyalty_accounts a ON a.customer_id=u.id WHERE u.id=?",
                    id);
            }
        }
        StringBuilder out = new StringBuilder(heading);
        if (rows.isEmpty())
            out.append("\nChưa có dữ liệu phù hợp.");
        else
            for (var row : rows) {
                out.append("\n• ");
                var fields = new ArrayList<String>();
                row.forEach((k, v) -> fields.add(label(k) + ": " + (v == null ? "Chưa có / chưa xác minh" : status(v.toString()))));
                out.append(String.join(" · ", fields));
            }
        if (rows.size() == 15)
            out.append("\nHiển thị tối đa 15 kết quả gần nhất. Xem đầy đủ trong Tài khoản của tôi.");
        return result(out.toString());
    }

    private static Map<String, Object> result(String s) {
        return Map.of("reply", s, "mode", "personal-data", "products", List.of(), "sources", List.of("MARIADB"));
    }

    private static String label(String k) {
        return switch (k) {
            case "order_code" -> "Mã đơn";
            case "status" -> "Trạng thái";
            case "created_at" -> "Ngày tạo";
            case "shipping_status" -> "Vận chuyển";
            case "tracking_code" -> "Mã theo dõi";
            case "product_name" -> "Nhạc cụ";
            case "warranty_months" -> "Tháng bảo hành";
            case "expires_on" -> "Hạn bảo hành";
            case "remaining_days" -> "Số ngày còn lại";
            case "code" -> "Mã voucher";
            case "discount_type" -> "Loại giảm";
            case "discount_value" -> "Mức giảm";
            case "min_order_amount" -> "Đơn tối thiểu";
            case "max_discount" -> "Giảm tối đa";
            case "end_at" -> "Hết hạn";
            case "kind" -> "Loại yêu cầu";
            case "case_id" -> "Mã hồ sơ";
            case "closed_at" -> "Ngày kết thúc";
            case "quantity" -> "Số lượng";
            case "loyalty_points" -> "Điểm khả dụng";
            case "rank_points" -> "Điểm xét hạng";
            case "recovery_points" -> "Điểm cần thu hồi";
            case "delivery_min_days" -> "Dự kiến tối thiểu (ngày)";
            case "delivery_max_days" -> "Dự kiến tối đa (ngày)";
            case "total_amount" -> "Tổng tiền";
            case "refunded_amount" -> "Đã hoàn";
            case "amount" -> "Giá trị giao dịch";
            case "method" -> "Phương thức";
            case "refunded_quantity" -> "Đã trả";
            default -> k;
        };
    }

    private static String status(String v) {
        return switch (v) {
            case "PENDING" -> "Chờ xử lý";
            case "CONFIRMED" -> "Đã xác nhận";
            case "PREPARING" -> "Đang chuẩn bị";
            case "READY_TO_SHIP" -> "Sẵn sàng giao";
            case "SHIPPING" -> "Đang giao";
            case "DELIVERED" -> "Đã giao";
            case "CANCELLED" -> "Đã hủy";
            case "DELIVERY_FAILED", "FAILED" -> "Giao thất bại";
            case "WAITING_REDELIVERY" -> "Chờ giao lại";
            case "SUBMITTED" -> "Đã tiếp nhận";
            case "CLOSED" -> "Đã kết thúc";
            case "PERCENT" -> "Phần trăm";
            case "FIXED" -> "Số tiền (đ)";
            default -> v;
        };
    }
}
