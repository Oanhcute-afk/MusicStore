package vn.edu.iuh.musicstore.repository;

import org.springframework.data.jpa.repository.*;
import vn.edu.iuh.musicstore.model.StockReceiptItem;

public interface StockReceiptItemRepository extends org.springframework.data.jpa.repository.JpaRepository<StockReceiptItem,
    Long> {
    java.util.List<StockReceiptItem> findByReceiptId(Long receiptId);
}
