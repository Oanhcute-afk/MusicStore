package vn.edu.iuh.musicstore.service;

import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import vn.edu.iuh.musicstore.model.*;
import vn.edu.iuh.musicstore.repository.*;

import java.math.BigDecimal;
import java.util.List;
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
}
