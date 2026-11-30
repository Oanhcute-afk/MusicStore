package vn.edu.iuh.musicstore.dto;

import java.math.BigDecimal;
import java.util.List;

public record StockReceiptRequest(String note, List<ReceiptLine> items) {
    public record ReceiptLine(Long variantId, String variantSku, Integer quantity, BigDecimal unitCost) {}
}
