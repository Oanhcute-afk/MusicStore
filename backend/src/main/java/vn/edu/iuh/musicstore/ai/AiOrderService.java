package vn.edu.iuh.musicstore.ai;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import vn.edu.iuh.musicstore.dto.CheckoutRequest;
import vn.edu.iuh.musicstore.model.Product;
import vn.edu.iuh.musicstore.model.ProductVariant;
import vn.edu.iuh.musicstore.model.User;
import vn.edu.iuh.musicstore.repository.ProductRepository;
import vn.edu.iuh.musicstore.repository.ProductVariantRepository;
import vn.edu.iuh.musicstore.service.CatalogService;
import vn.edu.iuh.musicstore.service.CurrentUser;
import vn.edu.iuh.musicstore.service.ErrorUtil;
import vn.edu.iuh.musicstore.service.OrderService;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.List;
import java.util.UUID;

@Service
public class AiOrderService {
    private final JdbcTemplate jdbc;
    private final CurrentUser current;
    private final ProductRepository products;
    private final ProductVariantRepository variants;
    private final CatalogService catalog;
    private final OrderService orders;
    public AiOrderService(JdbcTemplate jdbc, CurrentUser current, ProductRepository products,
        ProductVariantRepository variants, CatalogService catalog, OrderService orders) {
        this.jdbc = jdbc;
        this.current = current;
        this.products = products;
        this.variants = variants;
        this.catalog = catalog;
        this.orders = orders;
    }

    private User customer() {
        User user = current.get();
        if (!"CUSTOMER".equals(user.getRole()) || !Boolean.TRUE.equals(user.getIsActive())) {
            throw ErrorUtil.forbidden();
        }
        return user;
    }

    @org.springframework.beans.factory.annotation.Autowired
    private vn.edu.iuh.musicstore.service.ShippingRules shippingRules;
    @org.springframework.beans.factory.annotation.Autowired
    private vn.edu.iuh.musicstore.service.LoyaltyLedger loyalty;
    public record DraftRequest(Long productId, Long variantId, Integer quantity, String province) {
        public DraftRequest(Long p, Long v, Integer q) {
            this(p, v, q, null);
        }
    }

    public record ConfirmRequest(String recipientName, String recipientPhone, String shippingAddress, String customerNote,
        String paymentMethod, String province) {
        public ConfirmRequest(String n, String p, String a, String note, String method) {
            this(n, p, a, note, method, null);
        }
    }

    private record Draft(String token, long userId, long variantId, int quantity, BigDecimal quotedTotal, String status,
        Long orderId, LocalDateTime expiresAt) {}

    @Transactional
    public Map<String, Object> draft(DraftRequest request) {
        User user = customer();
        if (request == null || request.productId() == null)
            throw ErrorUtil.bad("Thiếu mã sản phẩm");
        Integer recentCount = jdbc.queryForObject("""
            SELECT COUNT(*) FROM ai_order_drafts
            WHERE user_id = ? AND created_at >= DATE_SUB(NOW(6), INTERVAL 1 HOUR)
            """,
            Integer.class, user.getId());
        if (recentCount != null && recentCount >= 30) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
                "Bạn đã tạo quá nhiều bản nháp trong một giờ");
        }
        int quantity = request.quantity() == null ? 1 : request.quantity();
        if (quantity < 1 || quantity > 20)
            throw ErrorUtil.bad("Số lượng phải từ 1 đến 20");
        Product product = products.findById(request.productId())
            .orElseThrow(() -> ErrorUtil.notFound("Không tìm thấy sản phẩm"));
        if (!catalog.isVisible(product))
            throw ErrorUtil.bad("Sản phẩm đã ngừng bán");
        ProductVariant variant;
        if (request.variantId() == null) {
            variant = variants.findByProductId(product.getId()).stream()
                .filter(v -> Boolean.TRUE.equals(v.getIsActive()) && v.getStockQuantity() >= quantity)
                .findFirst().orElseThrow(() -> ErrorUtil.bad("Sản phẩm không đủ tồn kho"));
        } else {
            variant = variants.findById(request.variantId())
                .orElseThrow(() -> ErrorUtil.notFound("Không tìm thấy biến thể"));
        }
        if (!product.getId().equals(variant.getProductId()) || !Boolean.TRUE.equals(variant.getIsActive())
            || variant.getStockQuantity() == null || variant.getStockQuantity() < quantity) {
            throw ErrorUtil.bad("Biến thể không hợp lệ hoặc không đủ tồn kho");
        }
        BigDecimal unitPrice = catalog.effectivePrice(product, variant);
        BigDecimal subtotal = unitPrice.multiply(BigDecimal.valueOf(quantity));
        var quote = shippingRules.quote(request.province(), subtotal, List.of(new vn.edu.iuh.musicstore.service.ShippingRules.Line(product,
            quantity)));
        BigDecimal shipping = quote.fee().subtract(vn.edu.iuh.musicstore.service.LoyaltyLedger.shippingBenefit(
            loyalty.tier(user.getId()), quote, vn.edu.iuh.musicstore.service.LoyaltyLedger.ordinary(new vn.edu.iuh.musicstore.service.ShippingRules.Line(product, quantity))));
        BigDecimal total = subtotal.add(shipping);
        String token = UUID.randomUUID().toString();
        LocalDateTime expires = LocalDateTime.now().plusMinutes(10);
        jdbc.update("""
            INSERT INTO ai_order_drafts
              (draft_token,user_id,variant_id,quantity,quoted_total,expires_at)
            VALUES(?,?,?,?,?,?)
            """,
            token, user.getId(), variant.getId(), quantity, total, Timestamp.valueOf(expires));
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("token", token);
        response.put("expiresAt", expires);
        response.put("productId", product.getId());
        response.put("productName", product.getName());
        response.put("variantId", variant.getId());
        response.put("variantName", variant.getVariantName());
        response.put("quantity", quantity);
        response.put("unitPrice", unitPrice);
        response.put("subtotal", subtotal);
        response.put("shippingFee", shipping);
        response.put("province", vn.edu.iuh.musicstore.service.ShippingRules.canonical(request.province()));
        response.put("deliveryMinDays", quote.minDays());
        response.put("deliveryMaxDays", quote.maxDays());
        response.put("total", total);
        response.put("paymentStatus", "NOT_PAID");
        response.put("message", "Đây mới là bản xem trước, chưa tạo đơn hàng và chưa thu tiền.");
        return response;
    }

    @Transactional
    public Map<String, Object> confirm(String token, ConfirmRequest request) {
        User user = customer();
        if (token == null || token.length() != 36)
            throw ErrorUtil.bad("Mã bản nháp không hợp lệ");
        // InnoDB row lock guarantees that concurrent confirm calls for one draft cannot create two orders.
        Draft draft = jdbc.query("""
            SELECT draft_token,user_id,variant_id,quantity,quoted_total,status,order_id,expires_at
            FROM ai_order_drafts WHERE draft_token = ? FOR UPDATE
            """,
            rs -> rs.next() ? new Draft(rs.getString("draft_token"), rs.getLong("user_id"),
            rs.getLong("variant_id"), rs.getInt("quantity"), rs.getBigDecimal("quoted_total"),
            rs.getString("status"), rs.getObject("order_id") == null ? null : rs.getLong("order_id"),
            rs.getTimestamp("expires_at").toLocalDateTime()) : null, token);
        if (draft == null || draft.userId() != user.getId()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy bản nháp của bạn");
        }
        if ("PLACED".equals(draft.status())) {
            // Idempotent retry: return the existing order without placing another one.
            return Map.of("alreadyPlaced", true, "orderId", draft.orderId(),
                "message", "Đơn đã tạo trước đó. Bạn có thể tiếp tục thanh toán.");
        }
        if (LocalDateTime.now().isAfter(draft.expiresAt())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Bản nháp đã hết hạn, hãy tạo lại");
        }
        if (request == null)
            throw ErrorUtil.bad("Thiếu thông tin xác nhận");
        CheckoutRequest checkout = new CheckoutRequest(request.recipientName(), request.recipientPhone(),
            request.shippingAddress(), request.customerNote(), request.paymentMethod(), null, null, null, null,
            null, vn.edu.iuh.musicstore.service.ShippingRules.canonical(request.province()));
        Map<String, Object> placed = orders.checkoutSingle(checkout, draft.variantId(),
            draft.quantity(), draft.quotedTotal());
        vn.edu.iuh.musicstore.model.Order order = (vn.edu.iuh.musicstore.model.Order) placed.get("order");
        jdbc.update("UPDATE ai_order_drafts SET status='PLACED',order_id=? WHERE draft_token=?",
            order.getId(), token);
        ProductVariant purchasedVariant = variants.findById(draft.variantId())
            .orElseThrow(() -> ErrorUtil.notFound("Biến thể không tồn tại"));
        return Map.of("alreadyPlaced", false, "orderId", order.getId(),
            "orderCode", order.getOrderCode(), "paymentStatus", "PENDING",
            "productId", purchasedVariant.getProductId(), "quantity", draft.quantity(),
            "message", "Đã tạo đơn, chưa thanh toán. Khách hàng tự thực hiện thanh toán.");
    }
}
