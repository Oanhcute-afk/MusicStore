package vn.edu.iuh.musicstore.service;

/** Customer-facing text only; staff-only notes are not copied into notifications. */
public record OrderUpdateMessage(String title, String message) {
    public static OrderUpdateMessage forStatus(String status, String code) {
        String order = "Đơn " + code + " ";
        return switch (status) {
            case "CONFIRMED" -> new OrderUpdateMessage("Đơn hàng đã được xác nhận", order + "đã được xác nhận và sẽ được chuẩn bị.");
            case "PREPARING" -> new OrderUpdateMessage("Đơn hàng đang được chuẩn bị", order + "đang được nhân viên chuẩn bị và đóng gói.");
            case "READY_TO_SHIP" -> new OrderUpdateMessage("Đơn hàng chờ giao hàng", order + "đã sẵn sàng để giao đến bạn.");
            case "SHIPPING" -> new OrderUpdateMessage("Đơn hàng đang được giao", order + "đang trên đường giao đến bạn.");
            case "DELIVERED" -> new OrderUpdateMessage("Giao hàng thành công", order + "đã giao thành công. Vui lòng kiểm tra sản phẩm và xác nhận đã nhận đủ hàng.");
            case "CANCELLED" -> new OrderUpdateMessage("Đơn hàng đã hủy", order + "đã được hủy.");
            default -> null;
        };
    }

    public static OrderUpdateMessage forCase(String status, long id, String kind, String code) {
        String type = "WARRANTY".equals(kind) ? "bảo hành" : "khiếu nại / đổi trả";
        String subject = "Hồ sơ " + type + " #" + id + " của đơn " + code;
        return switch (status) {
            case "RECEIVED" -> new OrderUpdateMessage("Đã tiếp nhận " + type, subject + " đã được tiếp nhận và đang trong quá trình xử lý.");
            case "INSPECTED" -> new OrderUpdateMessage("Đã kiểm tra sản phẩm", subject + " đã được kiểm tra và chuyển lên trưởng nhóm để đưa ra phương án xử lý cuối cùng.");
            default -> null;
        };
    }
}
