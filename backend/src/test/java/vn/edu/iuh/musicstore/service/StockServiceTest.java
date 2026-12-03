package vn.edu.iuh.musicstore.service;

import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.springframework.web.server.ResponseStatusException;
import vn.edu.iuh.musicstore.dto.StockReceiptRequest;
import vn.edu.iuh.musicstore.dto.StockReceiptRequest.ReceiptLine;
import vn.edu.iuh.musicstore.model.*;
import vn.edu.iuh.musicstore.repository.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class StockServiceTest {

    @Test
    void weightedAverageCostRoundsToIntegerVnd() {
        // (10 * 1_000_000 + 5 * 1_300_000) / 15 = 1_100_000
        assertEquals(new BigDecimal("1100000"),
            StockService.calculateWeightedAverageUnitCost(10, new BigDecimal("1000000"), 5, new BigDecimal("1300000")));

        // (1 * 100 + 2 * 101) / 3 = 100.666... -> 101
        assertEquals(new BigDecimal("101"),
            StockService.calculateWeightedAverageUnitCost(1, new BigDecimal("100"), 2, new BigDecimal("101")));
    }

    @Test
    void fallsBackToImportCostWhenOldStockNonPositiveOrMissingUnitCost() {
        assertEquals(new BigDecimal("1250000"),
            StockService.calculateWeightedAverageUnitCost(0, new BigDecimal("900000"), 5, new BigDecimal("1250000")));
        assertEquals(new BigDecimal("1250000"),
            StockService.calculateWeightedAverageUnitCost(-2, new BigDecimal("900000"), 5, new BigDecimal("1250000")));
        assertEquals(new BigDecimal("1250000"),
            StockService.calculateWeightedAverageUnitCost(10, null, 5, new BigDecimal("1250000")));
    }

    @Test
    void completeUpdatesUnitCostBeforeStockAndNeverChangesSellingPrice() {
        StockReceiptRepository receipts = mock(StockReceiptRepository.class);
        StockReceiptItemRepository lines = mock(StockReceiptItemRepository.class);
        ProductVariantRepository variants = mock(ProductVariantRepository.class);
        ProductRepository products = mock(ProductRepository.class);
        CurrentUser current = mock(CurrentUser.class);
        InventoryLedger ledger = mock(InventoryLedger.class);

        User leader = new User();
        leader.setId(2L);
        leader.setRole("STAFF_LEADER");
        when(current.get()).thenReturn(leader);

        StockReceipt receipt = new StockReceipt();
        receipt.setId(10L);
        receipt.setReceiptCode("NK-TEST-01");
        receipt.setStatus("DRAFT");
        when(receipts.lockById(10L)).thenReturn(Optional.of(receipt));
        when(receipts.findById(10L)).thenReturn(Optional.of(receipt));

        StockReceiptItem item = new StockReceiptItem();
        item.setId(100L);
        item.setReceiptId(10L);
        item.setVariantId(1L);
        item.setQuantity(5);
        item.setUnitCost(new BigDecimal("1300000"));
        when(lines.findByReceiptId(10L)).thenReturn(List.of(item));

        ProductVariant variant = spy(new ProductVariant());
        variant.setId(1L);
        variant.setPrice(new BigDecimal("3200000"));
        variant.setUnitCost(new BigDecimal("1000000"));
        variant.setStockQuantity(10);
        reset(variant);
        when(variant.getId()).thenReturn(1L);
        when(variant.getPrice()).thenReturn(new BigDecimal("3200000"));
        when(variant.getUnitCost()).thenReturn(new BigDecimal("1000000"));
        when(variant.getStockQuantity()).thenReturn(10);
        when(variants.lockById(1L)).thenReturn(Optional.of(variant));

        StockService service = new StockService(receipts, lines, variants, products, current, ledger);
        service.complete(10L);

        InOrder order = inOrder(variant, variants);
        order.verify(variant).setUnitCost(new BigDecimal("1100000"));
        order.verify(variant).setStockQuantity(15);
        order.verify(variants).save(variant);
        verify(variant, never()).setPrice(any());
        assertEquals("COMPLETED", receipt.getStatus());
    }

    @Test
    @SuppressWarnings("unchecked")
    void detailReturnsEnrichedItemsAndSummary() {
        StockReceiptRepository receipts = mock(StockReceiptRepository.class);
        StockReceiptItemRepository lines = mock(StockReceiptItemRepository.class);
        ProductVariantRepository variants = mock(ProductVariantRepository.class);
        ProductRepository products = mock(ProductRepository.class);
        CurrentUser current = mock(CurrentUser.class);
        InventoryLedger ledger = mock(InventoryLedger.class);

        User leader = new User();
        leader.setId(2L);
        leader.setRole("ADMIN");
        when(current.get()).thenReturn(leader);

        StockReceipt receipt = new StockReceipt();
        receipt.setId(20L);
        receipt.setReceiptCode("NK-DETAIL-01");
        receipt.setStatus("DRAFT");
        receipt.setNote("Đợt nhập thử");
        when(receipts.findById(20L)).thenReturn(Optional.of(receipt));

        StockReceiptItem item = new StockReceiptItem();
        item.setId(201L);
        item.setReceiptId(20L);
        item.setVariantId(5L);
        item.setQuantity(4);
        item.setUnitCost(new BigDecimal("500000"));
        when(lines.findByReceiptId(20L)).thenReturn(List.of(item));

        ProductVariant variant = new ProductVariant();
        variant.setId(5L);
        variant.setProductId(50L);
        variant.setSku("GTR-F310-NAT");
        variant.setVariantName("Natural");
        variant.setColor("Gỗ tự nhiên");
        variant.setStockQuantity(12);
        when(variants.findById(5L)).thenReturn(Optional.of(variant));

        Product product = new Product();
        product.setId(50L);
        product.setName("Yamaha F310");
        when(products.findAllById(any())).thenReturn(List.of(product));

        StockService service = new StockService(receipts, lines, variants, products, current, ledger);
        Map<String, Object> result = service.detail(20L);

        List<Map<String, Object>> items = (List<Map<String, Object>>) result.get("items");
        assertEquals(1, items.size());
        assertEquals("GTR-F310-NAT", items.get(0).get("variantSku"));
        assertEquals("Yamaha F310", items.get(0).get("productName"));
        assertEquals(new BigDecimal("2000000"), items.get(0).get("lineTotal"));

        Map<String, Object> summary = (Map<String, Object>) result.get("summary");
        assertEquals(1, summary.get("totalLines"));
        assertEquals(4, summary.get("totalQuantity"));
        assertEquals(new BigDecimal("2000000"), summary.get("totalAmount"));
    }

    @Test
    void updateDraftReplacesItemsAndRejectsCompleted() {
        StockReceiptRepository receipts = mock(StockReceiptRepository.class);
        StockReceiptItemRepository lines = mock(StockReceiptItemRepository.class);
        ProductVariantRepository variants = mock(ProductVariantRepository.class);
        ProductRepository products = mock(ProductRepository.class);
        CurrentUser current = mock(CurrentUser.class);
        InventoryLedger ledger = mock(InventoryLedger.class);

        User leader = new User();
        leader.setId(2L);
        leader.setRole("STAFF_LEADER");
        when(current.get()).thenReturn(leader);

        StockReceipt draft = new StockReceipt();
        draft.setId(30L);
        draft.setReceiptCode("NK-EDIT-01");
        draft.setStatus("DRAFT");
        draft.setNote("Cũ");
        when(receipts.lockById(30L)).thenReturn(Optional.of(draft));
        when(receipts.findById(30L)).thenReturn(Optional.of(draft));

        StockReceiptItem oldItem = new StockReceiptItem();
        oldItem.setId(301L);
        oldItem.setReceiptId(30L);
        oldItem.setVariantId(1L);
        oldItem.setQuantity(2);
        oldItem.setUnitCost(new BigDecimal("100000"));
        when(lines.findByReceiptId(30L)).thenReturn(List.of(oldItem));

        ProductVariant variant = new ProductVariant();
        variant.setId(2L);
        variant.setSku("SKU-NEW");
        when(variants.findBySkuIgnoreCase("SKU-NEW")).thenReturn(Optional.of(variant));

        StockService service = new StockService(receipts, lines, variants, products, current, ledger);
        StockReceiptRequest req = new StockReceiptRequest("Mới",
            List.of(new ReceiptLine(null, "SKU-NEW", 7, new BigDecimal("250000"))));
        service.update(30L, req);

        InOrder order = inOrder(lines, receipts);
        order.verify(lines).deleteAll(List.of(oldItem));
        order.verify(lines).flush();
        order.verify(lines).save(argThat(saved ->
            saved.getReceiptId().equals(30L)
                && saved.getVariantId().equals(2L)
                && saved.getQuantity().equals(7)
                && saved.getUnitCost().compareTo(new BigDecimal("250000")) == 0));
        order.verify(receipts).save(draft);
        assertEquals("Mới", draft.getNote());

        StockReceipt completed = new StockReceipt();
        completed.setId(31L);
        completed.setStatus("COMPLETED");
        when(receipts.lockById(31L)).thenReturn(Optional.of(completed));
        assertThrows(ResponseStatusException.class, () -> service.update(31L, req));
    }

    @Test
    void deleteDraftDeletesReceiptAndRejectsCompleted() {
        StockReceiptRepository receipts = mock(StockReceiptRepository.class);
        StockReceiptItemRepository lines = mock(StockReceiptItemRepository.class);
        ProductVariantRepository variants = mock(ProductVariantRepository.class);
        ProductRepository products = mock(ProductRepository.class);
        CurrentUser current = mock(CurrentUser.class);
        InventoryLedger ledger = mock(InventoryLedger.class);

        User leader = new User();
        leader.setId(2L);
        leader.setRole("ADMIN");
        when(current.get()).thenReturn(leader);

        StockReceipt draft = new StockReceipt();
        draft.setId(40L);
        draft.setReceiptCode("NK-DEL-01");
        draft.setStatus("DRAFT");
        when(receipts.lockById(40L)).thenReturn(Optional.of(draft));

        StockReceiptItem item = new StockReceiptItem();
        item.setId(401L);
        item.setReceiptId(40L);
        when(lines.findByReceiptId(40L)).thenReturn(List.of(item));

        StockService service = new StockService(receipts, lines, variants, products, current, ledger);
        Map<String, Object> res = service.delete(40L);

        assertEquals(Boolean.TRUE, res.get("deleted"));
        assertEquals("NK-DEL-01", res.get("receiptCode"));
        verify(lines).deleteAll(List.of(item));
        verify(receipts).delete(draft);

        StockReceipt completed = new StockReceipt();
        completed.setId(41L);
        completed.setStatus("COMPLETED");
        when(receipts.lockById(41L)).thenReturn(Optional.of(completed));
        assertThrows(ResponseStatusException.class, () -> service.delete(41L));
    }
}
