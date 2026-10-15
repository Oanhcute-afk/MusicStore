package vn.edu.iuh.musicstore.service;

import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import vn.edu.iuh.musicstore.model.*;
import vn.edu.iuh.musicstore.repository.ProductVariantRepository;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class InventoryLedgerTest {
    private final JdbcTemplate db = mock(JdbcTemplate.class);
    private final ProductVariantRepository repo = mock(ProductVariantRepository.class);
    private final CurrentUser current = mock(CurrentUser.class);
    private final InventoryLedger svc = new InventoryLedger(db, repo, current);

    @org.junit.jupiter.api.BeforeEach
    void auditSetup() {
        org.springframework.test.util.ReflectionTestUtils.setField(svc, "audit", mock(AuditLog.class));
    }

    private ProductVariant setup() {
        User actor = new User();
        actor.setRole("ADMIN");
        actor.setId(7L);
        when(current.get()).thenReturn(actor);
        ProductVariant v = new ProductVariant();
        v.setId(1L);
        v.setStockQuantity(5);
        when(repo.lockById(1L)).thenReturn(Optional.of(v));
        when(db.queryForObject(anyString(), eq(Long.class), eq(1L))).thenReturn(2L);
        return v;
    }

    @Test
    void quarantineMovesOnlyAvailable() {
        var v = setup();
        svc.adjust(1L, "QUARANTINE", 2, "Lỗi ngoại hình");
        assertEquals(3, v.getStockQuantity());
        verify(db).update(anyString(), eq(1L), eq(5), eq(3), eq(2), eq("QUARANTINE"), isNull(), eq(7L), eq("Lỗi ngoại hình"));
    }

    @Test
    void recoverCannotExceedDamaged() {
        var v = setup();
        assertThrows(org.springframework.web.server.ResponseStatusException.class, () -> svc.adjust(1L, "RECOVER",
            3, "Đã sửa xong"));
        assertEquals(5, v.getStockQuantity());
        verify(repo, never()).save(any());
    }

    @Test
    void negativeStockRejected() {
        var v = setup();
        assertThrows(org.springframework.web.server.ResponseStatusException.class, () -> svc.adjust(1L, "ADJUST_OUT",
            6, "Kiểm kê thực tế"));
        assertEquals(5, v.getStockQuantity());
    }

    @Test
    void onlyAdminCanAdjust() {
        setup();
        current.get().setRole("STAFF");
        assertThrows(org.springframework.web.server.ResponseStatusException.class, () -> svc.adjust(1L, "ADJUST_IN",
            1, "Kiểm kê thực tế"));
    }
}
