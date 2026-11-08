package vn.edu.iuh.musicstore.service;

import vn.edu.iuh.musicstore.dto.CheckoutRequest;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;

public final class CheckoutIdentity {
    private CheckoutIdentity() {}

    public static String key(String key) {
        try {
            if (key == null || key.length() != 36)
                throw new IllegalArgumentException();
            return UUID.fromString(key).toString();
        } catch (IllegalArgumentException e) {
            throw ErrorUtil.bad("Mã lần đặt hàng không hợp lệ; vui lòng tải lại trang Checkout");
        }
    }

    public static String hash(CheckoutRequest req) {
        List<String> fields = new ArrayList<>(Arrays.asList(req.recipientName(), req.recipientPhone(), req.shippingAddress(),
            req.customerNote(), req.paymentMethod(), req.couponCode()));
        fields.add(req.cartItemIds() == null ? null : req.cartItemIds().toString());
        fields.add(req.expectedTotal() == null ? null : req.expectedTotal().stripTrailingZeros().toPlainString());
        fields.add(req.expectedQuantities() == null ? null : new TreeMap<>(req.expectedQuantities()).toString());
        if (req.province() != null)
            fields.add(req.province());
        if (req.deliveryWindow() != null && !req.deliveryWindow().isBlank())
            fields.add(req.deliveryWindow());
        // Legacy replay hash remains stable.
        StringBuilder canonical = new StringBuilder();
        for (String s : fields) {
            if (s == null)
                canonical.append("-1:");
            else
                canonical.append(s.length()).append(':').append(s);
        }
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(canonical.toString().getBytes(StandardCharsets.UTF_8)));
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
