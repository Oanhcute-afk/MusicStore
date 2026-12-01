package vn.edu.iuh.musicstore.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.domain.Sort;
import vn.edu.iuh.musicstore.model.*;
import vn.edu.iuh.musicstore.dto.CheckoutRequest;
import vn.edu.iuh.musicstore.repository.*;
import java.math.*;
import java.time.*;
import java.util.*;

@Service
public class OrderService {
    @org.springframework.beans.factory.annotation.Autowired
    private org.springframework.jdbc.core.JdbcTemplate orderPagingDb;

    @org.springframework.beans.factory.annotation.Autowired
    private AuditLog auditTrail;

    @org.springframework.beans.factory.annotation.Autowired
    private ShippingRules shippingRules;

    @org.springframework.beans.factory.annotation.Autowired
    private LoyaltyLedger loyalty;
    private final OrderRepository orders;
    private final OrderItemRepository lines;
    private final PaymentRepository payments;
    private final OrderStatusHistoryRepository history;
    private final ProductVariantRepository variants;
    private final ProductRepository products;
    private final CouponRepository coupons;
    private final CouponWalletService wallet;
    private final ShipmentRepository shipments;
    private final CartItemRepository carts;
    private final UserRepository users;
    private final CatalogService catalog;
    private final CurrentUser current;
    private final CustomerNotificationService notifications;
    private final InventoryLedger ledger;
    public OrderService(OrderRepository orders, OrderItemRepository lines, PaymentRepository payments, OrderStatusHistoryRepository history,
                        ProductVariantRepository variants, ProductRepository products, CouponRepository coupons, ShipmentRepository shipments,
                        CartItemRepository carts, UserRepository users, CatalogService catalog, CurrentUser current,
                        CustomerNotificationService notifications, CouponWalletService wallet, InventoryLedger ledger) {
        this.orders = orders;
        this.lines = lines;
        this.payments = payments;
        this.history = history;
        this.variants = variants;
        this.products = products;
        this.shipments = shipments;
        this.coupons = coupons;
        this.carts = carts;
        this.users = users;
        this.catalog = catalog;
        this.current = current;
        this.notifications = notifications;
        this.wallet = wallet;
        this.ledger = ledger;
    }

    private static final Set<String> ASSIGNABLE = Set.of("PENDING", "CONFIRMED", "PREPARING", "INFO_INVALID", "CANCEL_REQUESTED", "READY_TO_SHIP");

    private void recordAssignment(Order o, Long target, User actor, String reason) {
        Long previous = o.getProcessingStaffId();
        if (Objects.equals(previous, target)) return;
        o.setProcessingStaffId(target);
        orders.save(o);
        orderPagingDb.update("INSERT INTO order_assignment_history(order_id,previous_staff_id,staff_id,actor_id,reason) VALUES(?,?,?,?,?)",
                o.getId(), previous, target, actor.getId(), reason);
        notifications.employeeNotice(target, o.getId(), "orders", o.getId(), "Đơn hàng được phân công", o.getOrderCode() + " cần xử lý");
    }

    private void requireProcessingOwner(Order o, User actor) {
        if (!"STAFF".equals(actor.getRole()) || !ASSIGNABLE.contains(o.getStatus())) return;
        if (o.getProcessingStaffId() == null) {
            // Backward compatible with the old UI: the first successful mutation claims the order under its row lock.
            recordAssignment(o, actor.getId(), actor, "Tiếp nhận khi xử lý đơn");
        } else if (!Objects.equals(o.getProcessingStaffId(), actor.getId())) {
            throw ErrorUtil.forbidden();
        }
    }

    @Transactional
    public Object assign(Long id, Long staffId, String reason, Long expectedStaffId) {
        User actor = current.get();
        if (!Set.of("STAFF", "STAFF_LEADER", "ADMIN").contains(actor.getRole())) throw ErrorUtil.forbidden();
        Order o = orders.lockById(id).orElseThrow(() -> ErrorUtil.notFound("Không tìm thấy đơn"));
        if (!ASSIGNABLE.contains(o.getStatus())) throw ErrorUtil.bad("Đơn đã qua giai đoạn xử lý");
        if (!Objects.equals(o.getProcessingStaffId(), expectedStaffId)) throw ErrorUtil.bad("Phân công đã thay đổi, vui lòng tải lại");
        if ("STAFF".equals(actor.getRole()) && (!Objects.equals(staffId, actor.getId()) || o.getProcessingStaffId() != null)) throw ErrorUtil.forbidden();
        if (staffId != null) {
            User target = users.findById(staffId).orElseThrow(() -> ErrorUtil.bad("Nhân viên không tồn tại"));
            if (!"STAFF".equals(target.getRole()) || !Boolean.TRUE.equals(target.getIsActive())) throw ErrorUtil.bad("Chọn nhân viên đang hoạt động");
        }
        if (reason == null || reason.isBlank() || reason.length() > 400) throw ErrorUtil.bad("Nhập lý do tối đa 400 ký tự");
        recordAssignment(o, staffId, actor, reason.trim());
        return detail(o);
    }

    public Object assignmentHistory(Long id) {
        if (!current.staff()) throw ErrorUtil.forbidden();
        return orderPagingDb.queryForList("""
            SELECT h.*,p.full_name AS previous_name,s.full_name AS staff_name,a.full_name AS actor_name
            FROM order_assignment_history h LEFT JOIN users p ON p.id=h.previous_staff_id
            LEFT JOIN users s ON s.id=h.staff_id JOIN users a ON a.id=h.actor_id
            WHERE h.order_id=? ORDER BY h.id DESC
            """, id);
    }

    public Object processingStaffOptions() {
        if (!current.staff()) throw ErrorUtil.forbidden();
        return users.findAll().stream().filter(u -> "STAFF".equals(u.getRole()) && Boolean.TRUE.equals(u.getIsActive()))
                .map(u -> Map.of("id", u.getId(), "fullName", u.getFullName())).toList();
    }

    private BigDecimal zero() {
        return BigDecimal.ZERO;
    }
    /** Supports checking out only selected cart lines. All IDs must belong to the current customer. */
    private List<CartItem> selectedCartItems(Long userId, List<Long> requested) {
        List<CartItem> owned = carts.findByUserId(userId);
        if (requested == null)
            return new ArrayList<>(owned);
        if (requested.isEmpty() || requested.stream().anyMatch(Objects::isNull)
                || new HashSet<>(requested).size() != requested.size())
            throw ErrorUtil.bad("Phải chọn ít nhất một món hợp lệ, không được lặp ID");
        Map<Long, CartItem> byId = new HashMap<>();
        for (CartItem item : owned)
            byId.put(item.getId(), item);
        List<CartItem> result = new ArrayList<>();
        for (Long id : requested) {
            CartItem item = byId.get(id);
            if (item == null)
                throw ErrorUtil.bad("Sản phẩm chọn không thuộc giỏ hàng của bạn");
            result.add(item);
        }
        return result;
    }

    public Map<String, Object> preview(String code) {
        return preview(code, null);
    }

    public Map<String, Object> preview(String code, List<Long> selectedIds) {
        return preview(code, selectedIds, null);
    }

    public Map<String, Object> preview(String code, List<Long> selectedIds, String province) {
        User u = current.get();
        var items = selectedCartItems(u.getId(), selectedIds);
        if (items.isEmpty())
            throw ErrorUtil.bad("Vui lòng chọn sản phẩm muốn thanh toán");
        BigDecimal subtotal = zero(), originalSubtotal = zero();
        List<ShippingRules.Line> shippingLines = new ArrayList<>();
        for (var item : items) {
            var v = variants.findById(item.getVariantId()).orElseThrow(() -> ErrorUtil.bad("Biến thể không tồn tại"));
            var p = products.findById(v.getProductId()).orElseThrow(() -> ErrorUtil.bad("Sản phẩm không tồn tại"));
            if (!catalog.isVisible(p) || !Boolean.TRUE.equals(v.getIsActive())
                    || item.getQuantity() > v.getStockQuantity())
                throw ErrorUtil.bad("Sản phẩm trong giỏ không còn bán hoặc không đủ hàng");
            shippingLines.add(new ShippingRules.Line(p, item.getQuantity()));
            originalSubtotal = originalSubtotal.add(v.getPrice().multiply(BigDecimal.valueOf(item.getQuantity())));
            subtotal = subtotal.add(catalog.effectivePrice(p, v).multiply(BigDecimal.valueOf(item.getQuantity())));
        }
        ShippingRules.Quote quote = province == null || province.isBlank() ? null : shippingRules.quote(province,
                subtotal, shippingLines);
        BigDecimal shipping = quote == null ? (subtotal.compareTo(new BigDecimal("2000000")) >= 0 ? zero() : new BigDecimal("30000")) : quote.fee();
        var tier = loyalty.tier(u.getId());
        BigDecimal memberShipping = LoyaltyLedger.shippingBenefit(tier, quote, shippingLines.stream().allMatch(LoyaltyLedger::ordinary));
        shipping = shipping.subtract(memberShipping);
        Coupon coupon = wallet.validateOwned(code, subtotal, u.getId());
        BigDecimal discount = coupon == null ? zero() : CouponWalletService.discount(coupon, subtotal);
        return Map.of("originalSubtotal", originalSubtotal, "promotionDiscount", originalSubtotal.subtract(subtotal),
                "subtotal", subtotal, "discount", discount, "shippingFee", shipping,
                "total", subtotal.subtract(discount).add(shipping), "deliveryMinDays", quote == null ? 0 : quote.minDays(),
                "deliveryMaxDays", quote == null ? 0 : quote.maxDays(), "bulky", quote != null && quote.bulky(), "loyaltyShippingDiscount", memberShipping);
    }

    @Transactional(isolation = org.springframework.transaction.annotation.Isolation.READ_COMMITTED)
    public Object checkout(CheckoutRequest req) {
        return checkout(req, false);
    }

    @Transactional(isolation = org.springframework.transaction.annotation.Isolation.READ_COMMITTED)
    public Object checkout(CheckoutRequest req, boolean requireProvince) {
        User customer = current.get();
        if (!"CUSTOMER".equals(customer.getRole()))
            throw ErrorUtil.forbidden();
        if (req == null)
            throw ErrorUtil.bad("Thiếu dữ liệu đặt hàng");
        String key = CheckoutIdentity.key(req.checkoutKey());
        String fingerprint = CheckoutIdentity.hash(req);
        users.lockCheckoutOwner(customer.getId()).orElseThrow(ErrorUtil::forbidden);
        var previous = orders.findByCustomerIdAndCheckoutKey(customer.getId(), key);
        if (previous.isPresent()) {
            if (!fingerprint.equals(previous.get().getCheckoutHash()))
                throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.CONFLICT,
                        "Lần đặt hàng này đã được sử dụng với nội dung khác");
            Map<String, Object> replay = detail(previous.get());
            replay.put("replayed", true);
            return replay;
        }
        if (requireProvince && (req.province() == null || req.province().isBlank()))
            throw ErrorUtil.bad("Vui lòng chọn tỉnh/thành giao hàng");
        if (req.recipientName() == null || req.recipientName().isBlank() || req.recipientPhone() == null || req.recipientPhone()
                .isBlank() || req.shippingAddress() == null || req.shippingAddress().isBlank())
            throw ErrorUtil.bad("Vui lòng nhập đủ thông tin giao hàng");
        if (req.province() != null)
            ShippingRules.validatedAddress(req.province(), req.shippingAddress());
        String method = req.paymentMethod() == null ? "COD" : req.paymentMethod().toUpperCase();
        if (!Set.of("COD", "BANK_TRANSFER", "VNPAY", "MOMO").contains(method))
            throw ErrorUtil.bad("Phương thức thanh toán không hợp lệ");
        // Giữ kho tại thời điểm tạo đơn; giỏ online chỉ thay đổi sau thanh toán.
        List<CartItem> items = selectedCartItems(customer.getId(), req.cartItemIds());
        if (req.expectedQuantities() != null && (req.expectedQuantities().size() != items.size() || items.stream().anyMatch(i -> !Objects.equals(req.expectedQuantities()
                .get(i.getId()), i.getQuantity()))))
            throw ErrorUtil.bad("Giỏ hàng đã thay đổi; vui lòng kiểm tra lại");
        return checkoutItems(customer, req, items, true, req.expectedTotal());
    }
    /** AI-assisted single product purchase; never changes other cart entries. */
    @Transactional
    public Map<String, Object> checkoutSingle(CheckoutRequest req, Long variantId, int quantity,
                                              BigDecimal expectedTotal) {
        User customer = current.get();
        if (!"CUSTOMER".equals(customer.getRole()))
            throw ErrorUtil.forbidden();
        if (variantId == null || quantity < 1 || quantity > 20) {
            throw ErrorUtil.bad("Biến thể hoặc số lượng không hợp lệ");
        }
        CartItem selected = new CartItem();
        selected.setUserId(customer.getId());
        selected.setVariantId(variantId);
        selected.setQuantity(quantity);
        return checkoutItems(customer, req, new ArrayList<>(List.of(selected)), false, expectedTotal);
    }

    private Map<String, Object> checkoutItems(User customer, CheckoutRequest req,
                                              List<CartItem> items, boolean clearCart, BigDecimal expectedTotal) {
        if (req == null || req.recipientName() == null || req.recipientName().isBlank()
                || req.recipientPhone() == null || !req.recipientPhone().matches("[0-9+ .()-]{9,20}")
                || req.shippingAddress() == null || req.shippingAddress().isBlank()) {
            throw ErrorUtil.bad("Vui lòng nhập đủ thông tin giao hàng hợp lệ");
        }
        if (req.recipientName().length() > 150)
            throw ErrorUtil.bad("Tên người nhận quá dài (tối đa 150 ký tự)");
        if (req.shippingAddress().length() > 500)
            throw ErrorUtil.bad("Địa chỉ giao hàng quá dài (tối đa 500 ký tự)");
        if (req.customerNote() != null && req.customerNote().length() > 1000)
            throw ErrorUtil.bad("Ghi chú đơn hàng tối đa 1000 ký tự");
        if (req.province() != null) {
            ShippingRules.validatedAddress(req.province(), req.shippingAddress());
            PhoneNumbers.normalize(req.recipientPhone());
        }
        String method = req.paymentMethod() == null ? "COD" : req.paymentMethod().toUpperCase(Locale.ROOT);
        if (!Set.of("COD", "BANK_TRANSFER", "VNPAY", "MOMO").contains(method)) {
            throw ErrorUtil.bad("Phương thức thanh toán không hợp lệ");
        }
        if (items.isEmpty())
            throw ErrorUtil.bad("Giỏ hàng trống");
        items.sort(Comparator.comparing(CartItem::getVariantId));
        record Snapshot(ProductVariant variant, Product product, int qty, BigDecimal unitPrice) {}
        List<Snapshot> snapshots = new ArrayList<>();
        BigDecimal subtotal = zero();
        for (CartItem item : items) {
            ProductVariant v = variants.lockById(item.getVariantId()).orElseThrow(() -> ErrorUtil.bad("Sản phẩm không tồn tại"));
            Product p = products.findById(v.getProductId()).orElseThrow(() -> ErrorUtil.bad("Sản phẩm không tồn tại"));
            if (!catalog.isVisible(p) || !Boolean.TRUE.equals(v.getIsActive()) || item.getQuantity() <= 0 || item.getQuantity() > v.getStockQuantity())
                throw ErrorUtil.bad("Sản phẩm " + p.getName() + " không còn kinh doanh hoặc không đủ tồn kho");
            BigDecimal price = catalog.effectivePrice(p, v);
            snapshots.add(new Snapshot(v, p, item.getQuantity(), price));
            subtotal = subtotal.add(price.multiply(BigDecimal.valueOf(item.getQuantity())));
        }
        Coupon coupon = wallet.validateOwnedForCheckout(req.couponCode(), subtotal, customer.getId());
        BigDecimal discount = coupon == null ? zero() : CouponWalletService.discount(coupon, subtotal);
        ShippingRules.Quote shippingQuote = req.province() == null ? null : shippingRules.quote(req.province(),
                subtotal, snapshots.stream().map(s -> new ShippingRules.Line(s.product(), s.qty())).toList());
        BigDecimal shipping = shippingQuote == null ? (subtotal.compareTo(new BigDecimal("2000000")) >= 0 ? zero() : new BigDecimal("30000")) : shippingQuote.fee();
        var membership = loyalty.tier(customer.getId());
        BigDecimal memberShipping = LoyaltyLedger.shippingBenefit(membership, shippingQuote,
                snapshots.stream().map(s -> new ShippingRules.Line(s.product(), s.qty())).allMatch(LoyaltyLedger::ordinary));
        shipping = shipping.subtract(memberShipping);
        BigDecimal total = subtotal.subtract(discount).add(shipping);
        if (expectedTotal != null && total.compareTo(expectedTotal) != 0) {
            throw ErrorUtil.bad("Giá đã thay đổi. Hãy tạo lại bản xem trước trước khi xác nhận.");
        }
        Order o = new Order();
        o.setOrderCode("MS-" + UUID.randomUUID().toString().substring(0, 12).toUpperCase());
        o.setCustomerId(customer.getId());
        o.setCouponId(coupon == null ? null : coupon.getId());
        o.setRecipientName(req.recipientName());
        o.setRecipientPhone(req.province() == null ? req.recipientPhone() : PhoneNumbers.normalize(req.recipientPhone()));
        o.setShippingAddress(req.province() == null ? req.shippingAddress() : ShippingRules.validatedAddress(req.province(),
                req.shippingAddress()));
        o.setCustomerNote(req.customerNote());
        if (req.deliveryWindow() != null && !req.deliveryWindow().isBlank()) {
            if (!Set.of("MORNING", "AFTERNOON", "EVENING").contains(req.deliveryWindow()))
                throw ErrorUtil.bad("Khung giờ nhận hàng không hợp lệ");
            o.setDeliveryWindow(req.deliveryWindow());
        }
        o.setSubtotal(subtotal);
        o.setDiscountAmount(discount);
        o.setShippingFee(shipping);
        o.setLoyaltySpendPerPoint(loyalty.rate());
        o.setLoyaltyTier(membership.name());
        o.setLoyaltyBonusPercent(membership.bonusPercent());
        o.setLoyaltyShippingDiscount(memberShipping);
        if (shippingQuote != null) {
            o.setShippingRegion(shippingQuote.region());
            o.setShippingProvince(ShippingRules.canonical(req.province()));
            o.setDeliveryMinDays(shippingQuote.minDays());
            o.setDeliveryMaxDays(shippingQuote.maxDays());
            o.setShippingPolicySnapshot(shippingQuote.policy());
        }
        o.setTotalAmount(total);
        o.setStatus("PENDING");
        o.setPaymentMethod(method);
        o.setOrderSource(clearCart ? "CART" : "AI");
        // stock_quantity is available stock: both COD and online allocate once here.
        // For online, this allocation is a 10-minute hold until payment succeeds.
        o.setInventoryDeducted(true);
        if (clearCart) {
            o.setCheckoutKey(CheckoutIdentity.key(req.checkoutKey()));
            o.setCheckoutHash(CheckoutIdentity.hash(req));
        }
        o.setCreatedAt(LocalDateTime.now());
        orders.save(o);
        for (Snapshot s : snapshots) {
            OrderItem line = new OrderItem();
            line.setOrderId(o.getId());
            line.setVariantId(s.variant().getId());
            line.setProductName(s.product().getName());
            line.setSku(s.variant().getSku());
            line.setUnitPrice(s.unitPrice());
            line.setQuantity(s.qty());
            BigDecimal costAtSale = s.variant().getUnitCost();
            if (costAtSale == null && s.variant().getPrice() != null)
                costAtSale = s.variant().getPrice().setScale(0, RoundingMode.HALF_UP);
            line.setUnitCostAtSale(costAtSale);
            line.setWarrantyMonths(s.product().getWarrantyMonths());
            line.setLineTotal(s.unitPrice().multiply(BigDecimal.valueOf(s.qty())));
            lines.save(line);
            int before = s.variant().getStockQuantity();
            s.variant().setStockQuantity(before - s.qty());
            variants.save(s.variant());
            ledger.record(s.variant(), before, 0, "COD".equals(method) ? "ALLOCATE_COD" : "HOLD_ONLINE", o.getId(),
                    customer.getId(), "Đặt hàng " + o.getOrderCode());
            if (!clearCart && "COD".equals(method))
                reconcileAiCart(customer.getId(), s.variant());
        }
        Payment pay = new Payment();
        pay.setOrderId(o.getId());
        pay.setMethod(method);
        pay.setStatus("PENDING");
        pay.setAmount(o.getTotalAmount());
        pay.setCreatedAt(LocalDateTime.now());
        payments.save(pay);
        addHistory(o, null, "PENDING", customer.getId(), "Khách hàng đặt hàng");
        notifications.send(customer.getId(), o.getId(), "Đã tạo đơn hàng",
                "Đơn " + o.getOrderCode() + ("COD".equals(method)
                        ? " đã được ghi nhận và đang chờ xử lý." : " đã được tạo. Vui lòng hoàn tất thanh toán trong thời hạn giữ hàng 10 phút."));
        if ("COD".equals(method))
            notifications.staffNotice(o.getId(), "orders", o.getId(), "Đơn hàng mới", o.getOrderCode() + " đang chờ xác nhận", "STAFF", "STAFF_LEADER", "ADMIN");
        if (clearCart && "COD".equals(method))
            carts.deleteAll(items);
        return detail(o);
    }

    void logShipment(Order o, Long actor, String note) {
        addHistory(o, o.getStatus(), o.getStatus(), actor, note);
    }

    private void addHistory(Order o, String old, String next, Long actor, String note) {
        OrderStatusHistory h = new OrderStatusHistory();
        h.setOrderId(o.getId());
        h.setOldStatus(old);
        h.setNewStatus(next);
        h.setChangedBy(actor);
        h.setNote(note == null ? null : note.substring(0, Math.min(note.length(), 500)));
        h.setChangedAt(LocalDateTime.now());
        history.save(h);
    }

    public List<Order> mine() {
        return orders.findByCustomerIdOrderByCreatedAtDesc(current.get().getId());
    }

    @Transactional(readOnly = true)
    public Map<String, Object> mineCards(int page, int size, String status, String keyword, java.time.LocalDate from,
                                         java.time.LocalDate to) {
        page = Math.max(0, page);
        size = Math.max(1, Math.min(30, size));
        if (from != null && to != null && from.isAfter(to))
            throw ErrorUtil.bad("Khoảng ngày không hợp lệ");
        String q = keyword == null ? "" : keyword.trim();
        if (q.length() > 150)
            throw ErrorUtil.bad("Từ khóa quá dài");
        String group = switch (status) {
            case "" -> "1=1";
            case "refunded" -> "o.status='CANCELLED' AND o.completed_at IS NOT NULL AND o.refunded_amount>0";
            case "expired" -> "o.status='CANCELLED' AND NOT(o.completed_at IS NOT NULL AND o.refunded_amount>0) AND COALESCE(o.cancel_reason,'') LIKE '%quá 10 phút%'";
            case "cancelled" -> "o.status='CANCELLED' AND NOT(o.completed_at IS NOT NULL AND o.refunded_amount>0) AND COALESCE(o.cancel_reason,'') NOT LIKE '%quá 10 phút%'";
            case "partial" -> "o.status<>'CANCELLED' AND o.refunded_amount>0";
            case "completed" -> "o.status='DELIVERED' AND o.finalized_at IS NOT NULL AND COALESCE(o.refunded_amount,0)=0";
            case "delivered" -> "o.status='DELIVERED' AND o.finalized_at IS NULL AND COALESCE(o.refunded_amount,0)=0";
            case "ready" -> "o.status='READY_TO_SHIP' AND COALESCE(o.refunded_amount,0)=0";
            case "shipping" -> "o.status IN ('SHIPPING','DELIVERY_FAILED','WAITING_REDELIVERY') AND COALESCE(o.refunded_amount,0)=0";
            case "processing" -> "o.status NOT IN ('CANCELLED','DELIVERED','READY_TO_SHIP','SHIPPING','DELIVERY_FAILED','WAITING_REDELIVERY') AND COALESCE(o.refunded_amount,0)=0";
            default -> throw ErrorUtil.bad("Bộ lọc không hợp lệ");
        };
        var args = new ArrayList<Object>();
        args.add(current.get().getId());
        String where = " FROM orders o WHERE o.customer_id=? AND " + group;
        if (from != null) {
            where += " AND o.created_at>=?";
            args.add(from.atStartOfDay());
        }
        if (to != null) {
            where += " AND o.created_at<?";
            args.add(to.plusDays(1).atStartOfDay());
        }
        if (!q.isBlank()) {
            String pattern = "%" + q.replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
            where += " AND (o.order_code LIKE ? ESCAPE '!' OR EXISTS(SELECT 1 FROM order_items i WHERE i.order_id=o.id AND (i.product_name LIKE ? ESCAPE '!' OR i.sku LIKE ? ESCAPE '!')))";
            args.add(pattern);
            args.add(pattern);
            args.add(pattern);
        }
        long total = orderPagingDb.queryForObject("SELECT COUNT(*)" + where, Long.class, args.toArray());
        args.add(size);
        args.add((long) page * size);
        List<Long> ids = orderPagingDb.queryForList("SELECT o.id" + where + " ORDER BY o.created_at DESC,o.id DESC LIMIT ? OFFSET ?",
                Long.class, args.toArray());
        var byId = orders.findAllById(ids).stream().collect(java.util.stream.Collectors.toMap(Order::getId,
                x -> x));
        var allItems = ids.isEmpty() ? List. < OrderItem > of() : lines.findByOrderIdInOrderByIdAsc(ids);
        var grouped = allItems.stream().collect(java.util.stream.Collectors.groupingBy(OrderItem::getOrderId));
        var vs = variants.findAllById(allItems.stream().map(OrderItem::getVariantId).distinct().toList()).stream().collect(java.util.stream.Collectors.toMap(ProductVariant::getId,
                x -> x));
        var ps = products.findAllById(vs.values().stream().map(ProductVariant::getProductId).distinct().toList()).stream()
                .collect(java.util.stream.Collectors.toMap(Product::getId, x -> x));
        List<Map<String, Object>> result = new ArrayList<>();
        for (Long id : ids) {
            var items = grouped.getOrDefault(id, List.of());
            Map<Long, Map<String, Object>> media = new LinkedHashMap<>();
            for (var item : items) {
                var v = vs.get(item.getVariantId());
                var product = v == null ? null : ps.get(v.getProductId());
                if (product != null) {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", product.getId());
                    m.put("name", product.getName());
                    m.put("image", product.getMainImageUrl());
                    m.put("slug", product.getSlug());
                    media.put(item.getId(), m);
                }
            }
            result.add(Map.of("order", byId.get(id), "items", items, "productMediaByItem", media));
        }
        return Map.of("items", result, "page", page, "size", size, "total", total, "totalPages", (total + size - 1) / size);
    }

    public Object mine(Long id) {
        Order o = orders.findByIdAndCustomerId(id, current.get().getId()).orElseThrow(() -> ErrorUtil.notFound("Không tìm thấy đơn"));
        return detail(o);
    }

    public Object adminDetail(Long id) {
        return detail(orders.findById(id).orElseThrow(() -> ErrorUtil.notFound("Không tìm thấy đơn")));
    }

    public Map<String, Object> detail(Order o) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("order", o);
        var orderItems = lines.findByOrderId(o.getId());
        result.put("items", orderItems);
        Map<Long, Long> productIds = new LinkedHashMap<>();
        for (OrderItem line : orderItems)
            variants.findById(line.getVariantId()).ifPresent(v -> productIds.put(line.getId(), v.getProductId()));
        result.put("productIdsByItem", productIds);
        Map<Long, Map<String, Object>> media = new LinkedHashMap<>();
        productIds.forEach((itemId, productId) -> products.findById(productId).ifPresent(product -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", productId);
            m.put("name", product.getName());
            m.put("slug", product.getSlug());
            m.put("image", product.getMainImageUrl());
            media.put(itemId, m);
        }));
        result.put("productMediaByItem", media);
        result.put("paymentExpiresAt", o.getCreatedAt() == null ? null : o.getCreatedAt().plusMinutes(10).atZone(ZoneId.systemDefault())
                .toInstant().toEpochMilli());
        result.put("serverNow", System.currentTimeMillis());
        result.put("complaintDeadlineAt", o.getCompletedAt() == null ? null : o.getCompletedAt().plusDays(7).atZone(ZoneId.systemDefault())
                .toInstant().toEpochMilli());
        result.put("payments", payments.findByOrderIdOrderByCreatedAtDesc(o.getId()));
        result.put("timeline", history.findByOrderIdOrderByChangedAtAsc(o.getId()));
        if (orderPagingDb != null) {
            var delivery = orderPagingDb.queryForList("""
                SELECT status,tracking_code,retry_at,failure_reason,delay_reason,delivered_at
                FROM shipments WHERE order_id=? AND status<>'CANCELLED' ORDER BY id DESC LIMIT 1
                """, o.getId());
            result.put("delivery", delivery.isEmpty() ? null : delivery.get(0));
        }
        return result;
    }

    public List<Order> all() {
        return orders.findAll(Sort.by(Sort.Direction.DESC, "createdAt"));
    }

    private static final Map<String, Set<String>> FLOW = Map.ofEntries(Map.entry("PENDING", Set.of("CONFIRMED", "INFO_INVALID")),
            Map.entry("CONFIRMED", Set.of("PREPARING", "INFO_INVALID")),
            Map.entry("INFO_INVALID", Set.of("PENDING", "CONFIRMED")),
            Map.entry("CANCEL_REQUESTED", Set.of()),
            Map.entry("PREPARING", Set.of("READY_TO_SHIP")),
            Map.entry("READY_TO_SHIP", Set.of("SHIPPING")),
            Map.entry("SHIPPING", Set.of("DELIVERED", "DELIVERY_FAILED")),
            Map.entry("DELIVERY_FAILED", Set.of("WAITING_REDELIVERY")),
            Map.entry("WAITING_REDELIVERY", Set.of("SHIPPING")),
            Map.entry("DELIVERED", Set.of()), Map.entry("CANCELLED", Set.of()));
    public static boolean canTransition(String from, String to) {
        return FLOW.getOrDefault(from, Set.of()).contains(to);
    }

    @Transactional
    public Object transition(Long id, String to, String note) {
        User actor = current.get();
        if (!Set.of("ADMIN", "STAFF", "STAFF_LEADER").contains(actor.getRole()))
            throw ErrorUtil.forbidden();
        Order o = orders.lockById(id).orElseThrow(() -> ErrorUtil.notFound("Không tìm thấy đơn hàng"));
        if (Set.of("CANCELLED", "CANCEL_REQUESTED").contains(Objects.toString(to, "")) ||
                "CANCEL_REQUESTED".equals(o.getStatus())) {
            throw ErrorUtil.bad("Vui lòng sử dụng quy trình yêu cầu và xét duyệt hủy đơn");
        }
        if (!"SHIPPING".equals(to)) requireProcessingOwner(o, actor);
        return applyTransition(o, actor, to, note);
    }

    private Object applyTransition(Order o, User actor, String to, String note) {
        Long id = o.getId();
        if (!"CANCELLED".equals(to) && !"COD".equals(o.getPaymentMethod()) && !hasPaidOnline(o))
            requirePaymentWindow(o);
        String from = o.getStatus();
        boolean approvedCancellation = "CANCELLED".equals(to)
                && Set.of("CANCEL_REQUESTED", "WAITING_REDELIVERY").contains(from);
        if (to == null || (!approvedCancellation && !canTransition(from, to)))
            throw ErrorUtil.bad("Không được chuyển từ " + from + " sang " + to);
        if ("CONFIRMED".equals(to) && !"COD".equals(o.getPaymentMethod()) && payments.lockByOrderId(id).stream().noneMatch(p -> "PAID".equals(p.getStatus())))
            throw ErrorUtil.bad("Đơn trực tuyến cần được xác nhận thanh toán trước khi xử lý");
        if ("CANCELLED".equals(to) && activeShipment(id))
            throw ErrorUtil.bad("Đã lập vận chuyển: phải hủy chuyến giao trước khi hủy đơn");
        if ("INFO_INVALID".equals(to) && (note == null || note.isBlank()))
            throw ErrorUtil.bad("Phải nhập lý do thông tin giao hàng không hợp lệ");
        if ("SHIPPING".equals(to) && shipments.lockByOrderId(id).filter(s -> !"CANCELLED".equals(s.getStatus())).isEmpty())
            throw ErrorUtil.bad("Phải tạo đơn vận chuyển trước khi giao");
        o.setStatus(to);
        o.setHandledBy(actor.getId());
        if ("SHIPPING".equals(to) && "READY_TO_SHIP".equals(from)) {
            for (var item : lines.findByOrderId(id).stream().sorted(Comparator.comparing(OrderItem::getVariantId)).toList()) {
                var v = variants.lockById(item.getVariantId()).orElseThrow(() -> ErrorUtil.bad("Không thấy biến thể"));
                ledger.record(v, v.getStockQuantity(), 0, "SHIP_OUT", id, actor.getId(), "Xuất giao x" + item.getQuantity()
                        + "; tồn khả dụng đã trừ khi tạo đơn");
            }
        }
        if ("DELIVERED".equals(to)) {
            o.setCompletedAt(LocalDateTime.now());
            if ("COD".equals(o.getPaymentMethod())) {
                payments.lockByOrderId(id).stream().filter(p -> "PENDING".equals(p.getStatus())).findFirst().ifPresent(p -> {
                    p.setStatus("PAID");
                    p.setPaidAt(LocalDateTime.now());
                    payments.save(p);
                });
            }
        }
        if ("CANCELLED".equals(to)) {
            o.setCancelledAt(LocalDateTime.now());
            o.setCancelReason(note);
            if (stockCommitted(o)) {
                restock(o, "CANCEL_RELEASE", actor.getId());
                o.setInventoryDeducted(false);
            }
            for (Payment p : payments.lockByOrderId(id)) {
                if ("PENDING".equals(p.getStatus()))
                    p.setStatus("CANCELLED");
                else if ("PAID".equals(p.getStatus()) && !"COD".equals(o.getPaymentMethod()))
                    p.setStatus("REFUND_PENDING");
                    // Chưa hoàn tiền thật.
                else
                    continue;
                payments.save(p);
            }
            notifications.send(o.getCustomerId(), id, "Đơn hàng đã hủy",
                    "Đơn " + o.getOrderCode() + " đã hủy. Lý do: " + note
                            + (hasRefundPending(id) ? "; tiền đang chờ hoàn (mô phỏng)." : ""));
        }
        if ("INFO_INVALID".equals(to))
            notifications.send(o.getCustomerId(), id, "Thông tin nhận hàng chưa hợp lệ",
                    "Đơn " + o.getOrderCode() + ": " + note + ". Vui lòng liên hệ hỗ trợ để cập nhật.");
        orders.save(o);
        addHistory(o, from, to, actor.getId(), note);
        // One notification for each successful transition. ShipmentService already handles failed/redelivery.
        if ("READY_TO_SHIP".equals(to))
            notifications.staffNotice(id, "shipments", null, "Đơn chờ giao", o.getOrderCode() + " cần lập chuyến giao", "STAFF_LEADER", "ADMIN");
        OrderUpdateMessage update = OrderUpdateMessage.forStatus(to, o.getOrderCode());
        if (update != null && !"CANCELLED".equals(to)) {
            notifications.send(o.getCustomerId(), id, update.title(), update.message());
        }
        if (auditTrail != null)
            auditTrail.record("ORDER_STATUS", "orders", id, Map.of("status", from), Map.of("status", to, "reason",
                    Objects.toString(note, ""), "orderCode", o.getOrderCode()));
        return detail(o);
    }

    private boolean activeShipment(Long orderId) {
        return shipments.lockByOrderId(orderId)
                .filter(s -> Set.of("WAITING", "SHIPPING", "WAITING_REDELIVERY", "DELIVERED").contains(s.getStatus()))
                .isPresent();
    }

    private void restock(Order o, String kind, Long actor) {
        for (OrderItem item : lines.findByOrderId(o.getId()).stream().sorted(Comparator.comparing(OrderItem::getVariantId))
                .toList()) {
            var v = variants.lockById(item.getVariantId()).orElseThrow(() -> ErrorUtil.bad("Biến thể không tồn tại"));
            int before = v.getStockQuantity();
            v.setStockQuantity(Math.addExact(before, item.getQuantity()));
            variants.save(v);
            ledger.record(v, before, 0, kind, o.getId(), actor, o.getCancelReason());
        }
    }

    private boolean hasPaidOnline(Order o) {
        return !"COD".equals(o.getPaymentMethod()) && payments.lockByOrderId(o.getId()).stream()
                .anyMatch(p -> Set.of("PAID", "REFUND_PENDING", "REFUNDED").contains(p.getStatus()));
    }

    private boolean stockCommitted(Order o) {
        return Boolean.TRUE.equals(o.getInventoryDeducted());
    }

    private boolean hasRefundPending(Long id) {
        return payments.lockByOrderId(id).stream().anyMatch(p -> "REFUND_PENDING".equals(p.getStatus()));
    }

    private static final Set<String> CUSTOMER_CANCEL_STATES = Set.of("CONFIRMED", "PREPARING");
    private static final Set<String> STAFF_CANCEL_STATES = Set.of(
            "PENDING", "INFO_INVALID", "CONFIRMED", "PREPARING", "READY_TO_SHIP");

    public static boolean canRequestCancellation(String origin, String status) {
        return status != null && ("CUSTOMER".equals(origin) ? CUSTOMER_CANCEL_STATES.contains(status)
                : "STAFF".equals(origin) && STAFF_CANCEL_STATES.contains(status));
    }

    public static boolean canDecideCancellation(String origin, String role) {
        return "CUSTOMER".equals(origin)
                ? Set.of("STAFF", "STAFF_LEADER", "ADMIN").contains(role)
                : "STAFF".equals(origin) && Set.of("STAFF_LEADER", "ADMIN").contains(role);
    }

    private String cancellationReason(String reason) {
        if (reason == null || reason.trim().length() < 5 || reason.trim().length() > 500) {
            throw ErrorUtil.bad("Lý do phải từ 5 đến 500 ký tự");
        }
        return reason.trim();
    }

    @Transactional
    public Object cancelMine(Long id, String reason) {
        User actor = current.get();
        if (!"CUSTOMER".equals(actor.getRole())) {
            throw ErrorUtil.forbidden();
        }
        Order order = orders.lockById(id).orElseThrow(() -> ErrorUtil.notFound("Không tìm thấy đơn"));
        if (!actor.getId().equals(order.getCustomerId())) {
            throw ErrorUtil.forbidden();
        }
        return requestCancellation(order, actor, "CUSTOMER", reason);
    }

    @Transactional
    public Object requestStaffCancellation(Long id, String reason) {
        User actor = current.get();
        if (!"STAFF".equals(actor.getRole())) {
            throw ErrorUtil.forbidden();
        }
        Order order = orders.lockById(id).orElseThrow(() -> ErrorUtil.notFound("Không tìm thấy đơn"));
        requireProcessingOwner(order, actor);
        return requestCancellation(order, actor, "STAFF", reason);
    }

    private Object requestCancellation(Order order, User actor, String origin, String reason) {
        String explanation = cancellationReason(reason);
        String previous = order.getStatus();
        if (!canRequestCancellation(origin, previous)) {
            throw ErrorUtil.bad("Không thể yêu cầu hủy ở trạng thái hiện tại");
        }
        if (activeShipment(order.getId())) {
            throw ErrorUtil.bad("Đã lập vận chuyển: cần xử lý chuyến giao trước");
        }
        order.setCancelReason(null);
        order.setCancelRequestOrigin(origin);
        order.setCancelPreviousStatus(previous);
        order.setCancelRequestReason(explanation);
        order.setCancelRequestedBy(actor.getId());
        order.setCancelRequestedAt(LocalDateTime.now().truncatedTo(java.time.temporal.ChronoUnit.MICROS));
        order.setCancelDecision("PENDING");
        order.setCancelDecidedBy(null);
        order.setCancelDecidedAt(null);
        order.setCancelDecisionNote(null);
        order.setStatus("CANCEL_REQUESTED");
        orders.save(order);
        addHistory(order, previous, "CANCEL_REQUESTED", actor.getId(),
                ("CUSTOMER".equals(origin) ? "Customer yêu cầu hủy: " : "Staff đề nghị hủy: ") + explanation);
        notifications.send(order.getCustomerId(), order.getId(), "Yêu cầu hủy đang chờ duyệt",
                "Đơn " + order.getOrderCode() + " đang chờ xét duyệt hủy. Đơn chưa bị hủy.");
        if ("CUSTOMER".equals(origin))
            notifications.staffNotice(order.getId(), "orders", order.getId(), "Yêu cầu hủy đơn", order.getOrderCode() + " cần xét duyệt", "STAFF", "STAFF_LEADER", "ADMIN");
        else
            notifications.staffNotice(order.getId(), "orders", order.getId(), "Đề nghị hủy đơn", order.getOrderCode() + " cần xét duyệt", "STAFF_LEADER", "ADMIN");
        if (auditTrail != null) {
            auditTrail.record("ORDER_CANCEL_REQUEST", "orders", order.getId(), Map.of("status", previous),
                    Map.of("status", "CANCEL_REQUESTED", "reason", explanation, "origin", origin));
        }
        return detail(order);
    }

    @Transactional
    public Object decideCancellation(Long id, boolean approve, String note, String expectedRequestAt) {
        User actor = current.get();
        Order order = orders.lockById(id).orElseThrow(() -> ErrorUtil.notFound("Không tìm thấy đơn"));
        if (!"CANCEL_REQUESTED".equals(order.getStatus()) || !"PENDING".equals(order.getCancelDecision())) {
            throw ErrorUtil.bad("Không còn yêu cầu hủy đang chờ xử lý");
        }
        if (!canDecideCancellation(order.getCancelRequestOrigin(), actor.getRole())) {
            throw ErrorUtil.forbidden();
        }
        if (order.getCancelRequestedAt() == null || expectedRequestAt == null) {
            throw ErrorUtil.bad("Vui lòng tải lại yêu cầu hủy");
        }
        try {
            if (!order.getCancelRequestedAt().equals(LocalDateTime.parse(expectedRequestAt))) {
                throw ErrorUtil.bad("Yêu cầu hủy đã thay đổi, vui lòng tải lại");
            }
        } catch (java.time.format.DateTimeParseException ex) {
            throw ErrorUtil.bad("Mã phiên yêu cầu hủy không hợp lệ");
        }
        requireProcessingOwner(order, actor);
        String previous = order.getCancelPreviousStatus();
        if (previous == null || !STAFF_CANCEL_STATES.contains(previous)) {
            throw ErrorUtil.bad("Yêu cầu cũ thiếu trạng thái gốc; cần kiểm tra lịch sử trước khi xử lý");
        }
        String decisionNote = approve && (note == null || note.isBlank()) ? "Đồng ý hủy đơn" : cancellationReason(note);
        order.setCancelDecision(approve ? "APPROVED" : "REJECTED");
        order.setCancelDecisionNote(decisionNote);
        order.setCancelDecidedBy(actor.getId());
        order.setCancelDecidedAt(LocalDateTime.now());
        if (auditTrail != null) {
            auditTrail.record("ORDER_CANCEL_DECISION", "orders", id, Map.of("status", "CANCEL_REQUESTED"),
                    Map.of("decision", order.getCancelDecision(), "reason", order.getCancelRequestReason(), "note", decisionNote));
        }
        if (approve) {
            return applyTransition(order, actor, "CANCELLED", order.getCancelRequestReason());
        }
        order.setStatus(previous);
        order.setCancelReason(null);
        order.setHandledBy(actor.getId());
        orders.save(order);
        addHistory(order, "CANCEL_REQUESTED", previous, actor.getId(), "Từ chối hủy: " + decisionNote);
        notifications.send(order.getCustomerId(), id, "Yêu cầu hủy không được chấp nhận",
                "Đơn " + order.getOrderCode() + " tiếp tục xử lý. Lý do: " + decisionNote);
        return detail(order);
    }

    /** Only the approved return-to-stock shipment workflow may cancel a failed delivery. */
    @Transactional
    public Object cancelFailedShipment(Long id, String reason) {
        User actor = current.get();
        if (!Set.of("ADMIN", "STAFF_LEADER").contains(actor.getRole())) {
            throw ErrorUtil.forbidden();
        }
        Order order = orders.lockById(id).orElseThrow(() -> ErrorUtil.notFound("Không tìm thấy đơn"));
        if (!"WAITING_REDELIVERY".equals(order.getStatus()) ||
                shipments.lockByOrderId(id).filter(shipment -> "CANCELLED".equals(shipment.getStatus())).isEmpty()) {
            throw ErrorUtil.bad("Chuyến giao chưa được xác nhận hủy và trả kho");
        }
        return applyTransition(order, actor, "CANCELLED", cancellationReason(reason));
    }

    /** Customer confirms receipt or closes the order after all complaints are resolved. */
    @Transactional
    public Object confirmReceived(Long id) {
        User customer = current.get();
        Order order = orders.lockById(id).orElseThrow(() -> ErrorUtil.notFound("Không tìm thấy đơn"));
        if (!customer.getId().equals(order.getCustomerId()))
            throw ErrorUtil.forbidden();
        if (!"DELIVERED".equals(order.getStatus()))
            throw ErrorUtil.bad("Chỉ xác nhận khi nhân viên đã giao thành công");
        if (order.getFinalizedAt() != null)
            return detail(order);
        if (complaintOpen(order))
            throw ErrorUtil.bad("Đơn có khiếu nại đang xử lý");
        boolean afterComplaint = order.getComplaintAt() != null && order.getComplaintResolvedAt() != null;
        if (afterComplaint) {
            finalizeReceipt(order, customer.getId(), "Hoàn tất sau xử lý khiếu nại: Khách đã xác nhận hoàn tất đơn hàng");
            notifications.send(customer.getId(), id, "Đơn đã hoàn tất", "Đơn " + order.getOrderCode() + " đã hoàn tất sau khi xử lý khiếu nại.");
        } else {
            order.setCustomerConfirmedAt(LocalDateTime.now());
            finalizeReceipt(order, customer.getId(), "Khách đã xác nhận nhận đủ hàng");
            notifications.send(customer.getId(), id, "Đã xác nhận nhận hàng", "Cảm ơn bạn đã xác nhận đơn "
                    + order.getOrderCode());
        }
        return detail(order);
    }

    private boolean expired(Order o, LocalDateTime now) {
        return o.getCreatedAt() != null && !now.isBefore(o.getCreatedAt().plusMinutes(10));
    }

    private void requirePaymentWindow(Order o) {
        if (expired(o, LocalDateTime.now()))
            throw ErrorUtil.bad("Đã hết 10 phút thanh toán; đơn sẽ tự hủy và trả lượt voucher nếu chưa thanh toán");
    }

    private boolean complaintOpen(Order o) {
        return o.getComplaintAt() != null && o.getComplaintResolvedAt() == null;
    }

    private void finalizeReceipt(Order o, Long actor, String note) {
        if (o.getFinalizedAt() != null || complaintOpen(o))
            return;
        if (!Boolean.TRUE.equals(o.getLoyaltyAwarded())) {
            int points = LoyaltyLedger.points(o.getTotalAmount().subtract(o.getRefundedAmount()), o.getLoyaltySpendPerPoint(), o.getLoyaltyBonusPercent());
            loyalty.change(o.getCustomerId(), points, "EARN", o.getOrderCode(), null);
            o.setLoyaltyAwarded(true);
        }
        o.setFinalizedAt(LocalDateTime.now());
        orders.save(o);
        addHistory(o, "DELIVERED", "DELIVERED", actor, note);
    }

    @Transactional
    public void expireUnpaid(Long id) {
        Order o = orders.lockById(id).orElse(null);
        if (o == null || "COD".equals(o.getPaymentMethod())) {
            return;
        }
        boolean pendingReview = "CANCEL_REQUESTED".equals(o.getStatus())
                && Set.of("PENDING", "INFO_INVALID").contains(Objects.toString(o.getCancelPreviousStatus(), ""));
        if ((!pendingReview && !Set.of("PENDING", "INFO_INVALID").contains(o.getStatus()))
                || !expired(o, LocalDateTime.now()) || hasPaidOnline(o)) {
            return;
        }
        if (pendingReview && activeShipment(o.getId())) {
            return;
        }
        if (pendingReview) {
            o.setCancelDecision("EXPIRED");
            o.setCancelDecidedAt(LocalDateTime.now());
            o.setCancelDecisionNote("Đơn tự hết hạn thanh toán, yêu cầu hủy không còn hiệu lực");
        }
        String old = o.getStatus();
        o.setStatus("CANCELLED");
        o.setCancelledAt(LocalDateTime.now());
        o.setCancelReason("Quá 10 phút chưa thanh toán");
        if (stockCommitted(o)) {
            restock(o, "EXPIRED_RELEASE", null);
            o.setInventoryDeducted(false);
        }
        for (Payment payment : payments.lockByOrderId(id))
            if ("PENDING".equals(payment.getStatus())) {
                payment.setStatus("CANCELLED");
                payments.save(payment);
            }
        orders.save(o);
        addHistory(o, old, "CANCELLED", null, "Tự hủy do quá hạn thanh toán; giải phóng lượt voucher");
        notifications.send(o.getCustomerId(), id, "Đơn đã hết hạn thanh toán", "Đơn " + o.getOrderCode() + " đã tự hủy. Voucher được dùng lại nếu còn hiệu lực.");
    }

    @Transactional
    public void autoFinalize(Long id) {
        Order o = orders.lockById(id).orElse(null);
        if (o == null || !"DELIVERED".equals(o.getStatus()) || o.getFinalizedAt() != null || complaintOpen(o)
                || o.getCompletedAt() == null || LocalDateTime.now().isBefore(o.getCompletedAt().plusDays(7)))
            return;
        finalizeReceipt(o, null, "Hệ thống tự chốt đơn sau 7 ngày kể từ khi giao; kết thúc thời hạn khiếu nại");
        notifications.send(o.getCustomerId(), id, "Đơn đã hoàn tất", "Đơn " + o.getOrderCode() + " đã tự chốt sau thời hạn 7 ngày.");
    }

    @Transactional
    public Object complain(Long id, String reason) {
        User customer = current.get();
        Order o = orders.lockById(id).orElseThrow(() -> ErrorUtil.notFound("Không tìm thấy đơn"));
        if (!customer.getId().equals(o.getCustomerId()) || !"CUSTOMER".equals(customer.getRole()))
            throw ErrorUtil.forbidden();
        if (!"DELIVERED".equals(o.getStatus()) || o.getFinalizedAt() != null || o.getCompletedAt() == null
                || !LocalDateTime.now().isBefore(o.getCompletedAt().plusDays(7)))
            throw ErrorUtil.bad("Đã hết thời hạn khiếu nại hoặc đơn chưa giao");
        if (complaintOpen(o))
            throw ErrorUtil.bad("Đã có khiếu nại đang xử lý");
        if (reason == null || reason.trim().length() < 5 || reason.trim().length() > 480)
            throw ErrorUtil.bad("Nội dung khiếu nại từ 5 đến 480 ký tự");
        o.setComplaintReason(reason.trim());
        o.setComplaintAt(LocalDateTime.now());
        o.setComplaintResolvedAt(null);
        orders.save(o);
        addHistory(o, "DELIVERED", "DELIVERED", customer.getId(), "Khiếu nại: " + reason.trim().substring(0,
                Math.min(480, reason.trim().length())));
        return detail(o);
    }

    @Transactional
    public Object resolveComplaint(Long id, String note) {
        User actor = current.get();
        if (!Set.of("STAFF_LEADER", "ADMIN").contains(actor.getRole()))
            throw ErrorUtil.forbidden();
        Order o = orders.lockById(id).orElseThrow(() -> ErrorUtil.notFound("Không tìm thấy đơn"));
        if (!complaintOpen(o))
            throw ErrorUtil.bad("Không có khiếu nại đang xử lý");
        if (note == null || note.trim().length() < 5 || note.trim().length() > 480)
            throw ErrorUtil.bad("Nhập kết quả xử lý từ 5 đến 480 ký tự");
        o.setComplaintResolvedAt(LocalDateTime.now());
        orders.save(o);
        addHistory(o, "DELIVERED", "DELIVERED", actor.getId(), "Đã xử lý khiếu nại: " + note.trim());
        notifications.send(o.getCustomerId(), id, "Đã xử lý khiếu nại", note.trim());
        return detail(o);
    }
    // AI purchases are separate from cart checkout: only cap the existing quantity to remaining stock.
    static int aiCartQuantity(int currentQuantity, int remainingStock) {
        return Math.min(currentQuantity, Math.max(0, remainingStock));
    }

    private void reconcileAiCart(Long userId, ProductVariant variant) {
        carts.lockByUserAndVariant(userId, variant.getId()).ifPresent(cart -> {
            int remaining = aiCartQuantity(cart.getQuantity(), variant.getStockQuantity());
            if (remaining == 0)
                carts.delete(cart);
            else if (remaining != cart.getQuantity()) {
                cart.setQuantity(remaining);
                carts.save(cart);
            }
        });
    }
    // Order lock is acquired by ComplaintCaseService before this method; original order totals remain immutable.
    @Transactional
    public BigDecimal finishItemCase(Long id, String decision, Long itemId, int quantity, boolean sellable,
                                     String note, boolean lastOpenComplaint) {
        User actor = current.get();
        if (!Set.of("STAFF_LEADER", "ADMIN").contains(actor.getRole()))
            throw ErrorUtil.forbidden();
        Order o = orders.lockById(id).orElseThrow(() -> ErrorUtil.notFound("Không thấy đơn"));
        if (!"DELIVERED".equals(o.getStatus()) || o.getFinalizedAt() != null || !complaintOpen(o))
            throw ErrorUtil.bad("Đơn không có khiếu nại đang mở");
        BigDecimal refund = zero();
        if (!"REJECT".equals(decision)) {
            OrderItem line = lines.lockByOrderId(id).stream().filter(x -> itemId.equals(x.getId())).findFirst().orElseThrow(() -> ErrorUtil.bad("Chọn sản phẩm thuộc đơn"));
            if (quantity < 1 || quantity > line.getQuantity() - line.getRefundedQuantity())
                throw ErrorUtil.bad("Số lượng yêu cầu vượt số lượng còn sở hữu");
            ProductVariant v = variants.lockById(line.getVariantId()).orElseThrow(() -> ErrorUtil.bad("Không thấy biến thể"));
            if ("EXCHANGE".equals(decision)) {
                if (!Boolean.TRUE.equals(v.getIsActive()) || v.getStockQuantity() < quantity)
                    throw ErrorUtil.bad("Không đủ hàng để đổi cùng SKU");
                int before = v.getStockQuantity();
                v.setStockQuantity(before - quantity + (sellable ? quantity : 0));
                variants.save(v);
                ledger.record(v, before, sellable ? 0 : quantity, "EXCHANGE", o.getId(), actor.getId(), "Đổi dòng #"
                        + itemId + " x" + quantity + (sellable ? "; hàng trả bán được" : "; hàng trả cách ly"));
                // Replacement is an extra cost, with recovery of the original only if saleable.
                if (v.getUnitCost() == null || line.getUnitCostAtSale() == null)
                    line.setCostUnknown(true);
                else
                    line.setCostAdjustment(line.getCostAdjustment().add(v.getUnitCost().multiply(BigDecimal.valueOf(quantity)))
                            .subtract(sellable ? line.getUnitCostAtSale().multiply(BigDecimal.valueOf(quantity)) : BigDecimal.ZERO));
                lines.save(line);
            } else if ("REFUND".equals(decision)) {
                if (!stockCommitted(o))
                    throw ErrorUtil.bad("Đơn chưa ghi nhận xuất kho");
                var paid = payments.lockByOrderId(id).stream().filter(x -> "PAID".equals(x.getStatus())).toList();
                if (paid.size() != 1 || paid.get(0).getAmount().compareTo(o.getTotalAmount()) != 0)
                    throw ErrorUtil.bad("Cần đối soát thanh toán trước khi hoàn tiền");
                int newQty = line.getRefundedQuantity() + quantity;
                boolean allReturned = lines.lockByOrderId(id).stream().allMatch(x -> x.getId().equals(line.getId())
                        ? newQty == x.getQuantity() : x.getRefundedQuantity().equals(x.getQuantity()));
                refund = RefundMath.cumulative(line.getLineTotal(), o.getSubtotal(), o.getDiscountAmount(),
                        line.getQuantity(), newQty).subtract(line.getRefundedAmount());
                BigDecimal remaining = o.getTotalAmount().subtract(o.getRefundedAmount());
                // Last returned item receives remaining rounding difference and original delivery fee.
                if (allReturned)
                    refund = remaining;
                if (refund.signum() < 0 || refund.compareTo(remaining) > 0)
                    throw ErrorUtil.bad("Số tiền hoàn không hợp lệ; cần đối soát");
                int before = v.getStockQuantity();
                if (sellable) {
                    v.setStockQuantity(Math.addExact(before, quantity));
                    variants.save(v);
                    if (line.getUnitCostAtSale() != null)
                        line.setCostAdjustment(line.getCostAdjustment().subtract(line.getUnitCostAtSale().multiply(BigDecimal.valueOf(quantity))));
                }
                ledger.record(v, before, sellable ? 0 : quantity, "RETURN", o.getId(), actor.getId(), "Hoàn dòng #"
                        + itemId + " x" + quantity + (sellable ? "; hàng trả bán được" : "; hàng trả cách ly"));
                line.setRefundedQuantity(newQty);
                line.setRefundedAmount(line.getRefundedAmount().add(refund));
                lines.save(line);
                if (Boolean.TRUE.equals(o.getLoyaltyAwarded())) {
                    int oldPoints = LoyaltyLedger.points(remaining, o.getLoyaltySpendPerPoint(), o.getLoyaltyBonusPercent());
                    int newPoints = LoyaltyLedger.points(remaining.subtract(refund), o.getLoyaltySpendPerPoint(), o.getLoyaltyBonusPercent());
                    if (oldPoints > newPoints)
                        loyalty.change(o.getCustomerId(), newPoints - oldPoints, "REFUND", o.getOrderCode(),
                                null);
                }
                o.setRefundedAmount(o.getRefundedAmount().add(refund));
                if (allReturned) {
                    paid.get(0).setStatus("REFUNDED");
                    paid.get(0).setRefundedAt(LocalDateTime.now());
                    payments.save(paid.get(0));
                    o.setStatus("CANCELLED");
                    o.setCancelledAt(LocalDateTime.now());
                    o.setCancelReason("Đã hoàn tiền toàn bộ hàng (mô phỏng)");
                    o.setInventoryDeducted(false);
                    o.setLoyaltyAwarded(false);
                }
            } else
                throw ErrorUtil.bad("Phương án không hợp lệ");
        }
        if (lastOpenComplaint || "CANCELLED".equals(o.getStatus()))
            o.setComplaintResolvedAt(LocalDateTime.now());
        orders.save(o);
        addHistory(o, "DELIVERED", o.getStatus(), actor.getId(), "Xử lý " + decision + " cho dòng #" + itemId
                + " x" + quantity + (refund.signum() > 0 ? "; hoàn mô phỏng " + refund.toPlainString() + " đ" : "")
                + "; " + note);
        // Do not finalize early: other products may still need a complaint before the original deadline.
        return refund;
    }
    /** Online payment DEMO: deliberately no VNPay/MoMo network call or real money transfer. */
    private Map<String, Object> completeOnlinePayment(Order order, Payment payment) {
        requirePaymentWindow(order);
        if ("COD".equals(order.getPaymentMethod()))
            throw ErrorUtil.bad("COD không được thanh toán trực tuyến");
        if (!"PENDING".equals(order.getStatus()))
            throw ErrorUtil.bad("Đơn hiện không ở trạng thái chờ thanh toán");
        if (!"PENDING".equals(payment.getStatus()))
            throw ErrorUtil.bad("Giao dịch không còn chờ thanh toán");
        List<OrderItem> orderItems = new ArrayList<>(lines.findByOrderId(order.getId()));
        orderItems.sort(Comparator.comparing(OrderItem::getVariantId));
        if (!stockCommitted(order)) {
            // Lock variants by id to avoid selling the same item twice.
            for (OrderItem line : orderItems) {
                ProductVariant variant = variants.lockById(line.getVariantId())
                        .orElseThrow(() -> ErrorUtil.bad("Biến thể sản phẩm không tồn tại"));
                Product product = products.findById(variant.getProductId())
                        .orElseThrow(() -> ErrorUtil.bad("Sản phẩm không còn tồn tại"));
                if (!Boolean.TRUE.equals(variant.getIsActive()) || !catalog.isVisible(product)
                        || variant.getStockQuantity() < line.getQuantity())
                    throw ErrorUtil.bad("Không đủ tồn kho cho " + line.getProductName() + "; chưa ghi nhận thanh toán mô phỏng");
                int before = variant.getStockQuantity();
                variant.setStockQuantity(before - line.getQuantity());
                variants.save(variant);
                ledger.record(variant, before, 0, "ALLOCATE_ONLINE", order.getId(), current.get().getId(),
                        "Thanh toán đơn cũ chưa giữ hàng");
            }
            order.setInventoryDeducted(true);
            orders.save(order);
        }
        payment.setStatus("PAID");
        payment.setPaidAt(LocalDateTime.now());
        payment.setTransactionCode("SIM-" + payment.getMethod() + "-" + UUID.randomUUID());
        payments.save(payment);
        for (OrderItem line : orderItems) {
            var v = variants.lockById(line.getVariantId()).orElseThrow(() -> ErrorUtil.bad("Không thấy biến thể"));
            ledger.record(v, v.getStockQuantity(), 0, "ONLINE_PAID", order.getId(), current.get().getId(),
                    "Chuyển hàng giữ chỗ sang phân bổ; không trừ kho lần hai");
        }
        // Remove only the ordered quantity; do not delete later cart additions blindly.
        for (OrderItem line : orderItems) {
            if ("AI".equals(order.getOrderSource())) {
                reconcileAiCart(order.getCustomerId(), variants.lockById(line.getVariantId()).orElseThrow());
                continue;
            }
            carts.lockByUserAndVariant(order.getCustomerId(), line.getVariantId()).ifPresent(cart -> {
                int remaining = cart.getQuantity() - line.getQuantity();
                if (remaining <= 0)
                    carts.delete(cart);
                else {
                    cart.setQuantity(remaining);
                    carts.save(cart);
                }
            });
        }
        addHistory(order, order.getStatus(), order.getStatus(), order.getCustomerId(),
                "Đã thanh toán mô phỏng qua " + payment.getMethod() + " (không phát sinh tiền thật)");
        notifications.send(order.getCustomerId(), order.getId(), "Thanh toán mô phỏng thành công",
                "Đơn " + order.getOrderCode() + " đã xác nhận thanh toán trong môi trường demo.");
        notifications.staffNotice(order.getId(), "orders", order.getId(), "Đơn đã thanh toán", order.getOrderCode() + " đang chờ xác nhận", "STAFF", "STAFF_LEADER", "ADMIN");
        return detail(order);
    }

    private Payment pendingPayment(Long orderId) {
        return payments.lockByOrderId(orderId).stream()
                .filter(p -> "PENDING".equals(p.getStatus())).findFirst()
                .orElseThrow(() -> ErrorUtil.bad("Không có giao dịch chờ thanh toán; hãy tạo lần thanh toán mới"));
    }

    @Transactional
    public Object payByCustomer(Long id) {
        User customer = current.get();
        Order o = orders.lockById(id).orElseThrow(() -> ErrorUtil.notFound("Không tìm thấy đơn"));
        if (!customer.getId().equals(o.getCustomerId()))
            throw ErrorUtil.forbidden();
        if (!"COD".equals(o.getPaymentMethod()) && payments.lockByOrderId(id).stream().anyMatch(p -> "PAID".equals(p.getStatus()))) {
            var replay = detail(o);
            replay.put("replayed", true);
            return replay;
        }
        return completeOnlinePayment(o, pendingPayment(id));
    }

    @Transactional
    public Object failPaymentByCustomer(Long id) {
        User customer = current.get();
        Order o = orders.lockById(id).orElseThrow(() -> ErrorUtil.notFound("Không tìm thấy đơn"));
        if (!customer.getId().equals(o.getCustomerId()))
            throw ErrorUtil.forbidden();
        requirePaymentWindow(o);
        if ("COD".equals(o.getPaymentMethod()) || !"PENDING".equals(o.getStatus()))
            throw ErrorUtil.bad("Đơn không thể mô phỏng thanh toán thất bại");
        Payment p = pendingPayment(id);
        p.setStatus("FAILED");
        payments.save(p);
        return detail(o);
    }

    @Transactional
    public Object retryPaymentByCustomer(Long id) {
        User customer = current.get();
        Order o = orders.lockById(id).orElseThrow(() -> ErrorUtil.notFound("Không tìm thấy đơn"));
        if (!customer.getId().equals(o.getCustomerId()))
            throw ErrorUtil.forbidden();
        requirePaymentWindow(o);
        if ("COD".equals(o.getPaymentMethod()) || !"PENDING".equals(o.getStatus()))
            throw ErrorUtil.bad("Chỉ có thể thanh toán lại đơn online đang chờ");
        if (payments.lockByOrderId(id).stream().anyMatch(p -> "PAID".equals(p.getStatus())))
            throw ErrorUtil.bad("Đơn đã thanh toán");
        if (payments.lockByOrderId(id).stream().noneMatch(p -> "PENDING".equals(p.getStatus()))) {
            Payment p = new Payment();
            p.setOrderId(id);
            p.setMethod(o.getPaymentMethod());
            p.setStatus("PENDING");
            p.setAmount(o.getTotalAmount());
            p.setCreatedAt(LocalDateTime.now());
            payments.save(p);
        }
        return detail(o);
    }

    @Transactional
    public Object changePaymentByCustomer(Long id, String method) {
        User customer = current.get();
        Order o = orders.lockById(id).orElseThrow(() -> ErrorUtil.notFound("Không tìm thấy đơn"));
        if (!customer.getId().equals(o.getCustomerId()))
            throw ErrorUtil.forbidden();
        requirePaymentWindow(o);
        if (!"PENDING".equals(o.getStatus()) || "COD".equals(o.getPaymentMethod()))
            throw ErrorUtil.bad("Chỉ đổi phương thức khi đơn online chưa thanh toán");
        if (!Set.of("BANK_TRANSFER", "MOMO", "VNPAY").contains(method))
            throw ErrorUtil.bad("Phương thức mới phải là một phương thức online");
        if (payments.lockByOrderId(id).stream().anyMatch(p -> "PAID".equals(p.getStatus())))
            throw ErrorUtil.bad("Đơn đã thanh toán, không thể đổi phương thức");
        payments.lockByOrderId(id).stream().filter(p -> "PENDING".equals(p.getStatus())).forEach(p -> {
            p.setStatus("CANCELLED");
            payments.save(p);
        });
        o.setPaymentMethod(method);
        orders.save(o);
        Payment p = new Payment();
        p.setOrderId(id);
        p.setAmount(o.getTotalAmount());
        p.setMethod(method);
        p.setStatus("PENDING");
        p.setCreatedAt(LocalDateTime.now());
        payments.save(p);
        return detail(o);
    }

    @Transactional
    public Object confirmRefundDemo(Long id) {
        User admin = current.get();
        if (!"ADMIN".equals(admin.getRole()))
            throw ErrorUtil.forbidden();
        Order o = orders.lockById(id).orElseThrow(() -> ErrorUtil.notFound("Không tìm thấy đơn"));
        if (!"CANCELLED".equals(o.getStatus()))
            throw ErrorUtil.bad("Đơn chưa hủy");
        Payment p = payments.lockByOrderId(id).stream()
                .filter(x -> "REFUND_PENDING".equals(x.getStatus())).findFirst()
                .orElseThrow(() -> ErrorUtil.bad("Không có giao dịch chờ hoàn tiền"));
        p.setStatus("REFUNDED");
        p.setRefundedAt(LocalDateTime.now());
        payments.save(p);
        notifications.send(o.getCustomerId(), id, "Hoàn tiền mô phỏng đã hoàn tất",
                "Giao dịch của đơn " + o.getOrderCode() + " được đánh dấu REFUNDED (không chuyển tiền thật).");
        return detail(o);
    }

    @Transactional
    public Object updateRecipient(Long id, String name, String phone, String address) {
        User actor = current.get();
        if (!Set.of("STAFF", "STAFF_LEADER", "ADMIN").contains(actor.getRole()))
            throw ErrorUtil.forbidden();
        if (name == null || name.isBlank() || phone == null || !phone.matches("^(?:0[35789][0-9]{8}|\\+84[35789][0-9]{8})$")
                || address == null || address.isBlank())
            throw ErrorUtil.bad("Tên/SĐT/địa chỉ chưa hợp lệ");
        Order o = orders.lockById(id).orElseThrow(() -> ErrorUtil.notFound("Không thấy đơn"));
        requireProcessingOwner(o, actor);
        if (!"INFO_INVALID".equals(o.getStatus()))
            throw ErrorUtil.bad("Chỉ sửa thông tin khi đang chờ bổ sung thông tin");
        if (o.getShippingProvince() != null)
            ShippingRules.validatedAddress(o.getShippingProvince(), address);
        o.setRecipientName(name.trim());
        o.setRecipientPhone(phone.trim());
        o.setShippingAddress(address.trim());
        String old = o.getStatus();
        if (!"COD".equals(o.getPaymentMethod()) && !hasPaidOnline(o))
            requirePaymentWindow(o);
        String next = "COD".equals(o.getPaymentMethod()) || hasPaidOnline(o) ? "CONFIRMED" : "PENDING";
        o.setStatus(next);
        o.setHandledBy(actor.getId());
        orders.save(o);
        addHistory(o, old, next, actor.getId(), "Đã sửa thông tin nhận hàng và kiểm tra lại");
        notifications.send(o.getCustomerId(), id, "Đã cập nhật thông tin nhận hàng",
                "Nhân viên đã cập nhật thông tin đơn " + o.getOrderCode() + ".");
        if (auditTrail != null)
            auditTrail.record("ORDER_RECIPIENT", "orders", id, Map.of("status", old), Map.of("status", next,
                    "orderCode", o.getOrderCode()));
        return detail(o);
    }

    @Transactional
    public Object payDemo(Long id) {
        User admin = current.get();
        if (!"ADMIN".equals(admin.getRole()))
            throw ErrorUtil.forbidden();
        Order o = orders.lockById(id).orElseThrow(() -> ErrorUtil.notFound("Không thấy đơn"));
        return completeOnlinePayment(o, pendingPayment(id));
    }

    @Transactional
    public Object buyAgain(Long id) {
        Order o = orders.findByIdAndCustomerId(id, current.get().getId()).orElseThrow(() -> ErrorUtil.notFound("Không tìm thấy đơn"));
        if (!"DELIVERED".equals(o.getStatus()) || o.getFinalizedAt() == null)
            throw ErrorUtil.bad("Chỉ có thể mua lại đơn hàng đã hoàn tất");
        int added = 0;
        int skipped = 0;
        for (OrderItem item : lines.findByOrderId(o.getId())) {
            var v = variants.findById(item.getVariantId()).orElse(null);
            if (v == null || v.getStockQuantity() <= 0 || !Boolean.TRUE.equals(v.getIsActive())) {
                skipped++;
                continue;
            }
            Product product = products.findById(v.getProductId()).orElse(null);
            if (product == null || !catalog.isVisible(product)) {
                skipped++;
                continue;
            }
            CartItem cart = carts.findByUserIdAndVariantId(o.getCustomerId(), v.getId()).orElse(null);
            if (cart == null) {
                cart = new CartItem();
                cart.setUserId(o.getCustomerId());
                cart.setVariantId(v.getId());
                cart.setQuantity(0);
            }
            cart.setQuantity(Math.min(v.getStockQuantity(), cart.getQuantity() + item.getQuantity()));
            carts.save(cart);
            added++;
        }
        if (added == 0)
            throw ErrorUtil.bad("Không có sản phẩm nào còn kinh doanh và đủ tồn kho để mua lại");
        return Map.of("message", "Đã thêm " + added + " sản phẩm vào giỏ" + (skipped > 0 ? "; bỏ qua " + skipped
                        + " sản phẩm ngừng bán hoặc hết hàng" : ""),
                "added", added, "skipped", skipped);
    }
}
