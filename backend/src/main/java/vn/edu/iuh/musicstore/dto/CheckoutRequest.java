package vn.edu.iuh.musicstore.dto;

public record CheckoutRequest(String recipientName, String recipientPhone, String shippingAddress, String customerNote,
    String paymentMethod, String couponCode, java.util.List<Long> cartItemIds, String checkoutKey, java.math.BigDecimal expectedTotal,
    java.util.Map<Long, Integer> expectedQuantities, String province, String deliveryWindow) {
    public CheckoutRequest(String recipientName, String recipientPhone, String shippingAddress, String customerNote,
        String paymentMethod, String couponCode, java.util.List<Long> cartItemIds, String checkoutKey, java.math.BigDecimal expectedTotal,
        java.util.Map<Long, Integer> expectedQuantities, String province) {
        this(recipientName, recipientPhone, shippingAddress, customerNote, paymentMethod, couponCode, cartItemIds,
            checkoutKey, expectedTotal, expectedQuantities, province, null);
    }

    public CheckoutRequest(String recipientName, String recipientPhone, String shippingAddress, String customerNote,
        String paymentMethod, String couponCode, java.util.List<Long> cartItemIds, String checkoutKey, java.math.BigDecimal expectedTotal,
        java.util.Map<Long, Integer> expectedQuantities) {
        this(recipientName, recipientPhone, shippingAddress, customerNote, paymentMethod, couponCode, cartItemIds,
            checkoutKey, expectedTotal, expectedQuantities, null);
    }

    public CheckoutRequest(String recipientName, String recipientPhone, String shippingAddress, String customerNote,
        String paymentMethod, String couponCode, java.util.List<Long> cartItemIds) {
        this(recipientName, recipientPhone, shippingAddress, customerNote, paymentMethod, couponCode, cartItemIds,
            null, null, null);
    }

    public CheckoutRequest(String recipientName, String recipientPhone, String shippingAddress, String customerNote,
        String paymentMethod, String couponCode, java.util.List<Long> cartItemIds, String checkoutKey) {
        this(recipientName, recipientPhone, shippingAddress, customerNote, paymentMethod, couponCode, cartItemIds,
            checkoutKey, null, null);
    }
}
