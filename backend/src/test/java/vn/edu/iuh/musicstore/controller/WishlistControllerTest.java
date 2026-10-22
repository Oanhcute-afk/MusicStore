package vn.edu.iuh.musicstore.controller;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import vn.edu.iuh.musicstore.model.*;
import vn.edu.iuh.musicstore.repository.*;
import vn.edu.iuh.musicstore.service.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class WishlistControllerTest {
    private final WishlistRepository repo = mock(WishlistRepository.class);
    private final ProductRepository products = mock(ProductRepository.class);
    private final CatalogService catalog = mock(CatalogService.class);
    private final CurrentUser current = mock(CurrentUser.class);
    private final WishlistController controller = new WishlistController(repo, products, catalog, current);
    private final User user = mock(User.class);
    private final Product product = mock(Product.class);

    @BeforeEach
    void setup() {
        when(current.get()).thenReturn(user);
        when(user.getId()).thenReturn(4L);
        when(user.getRole()).thenReturn("CUSTOMER");
        when(product.getId()).thenReturn(5L);
        when(catalog.isVisible(product)).thenReturn(true);
        when(catalog.summary(product)).thenReturn(Map.of("id", 5L, "price", new BigDecimal("900000")));
    }

    @Test
    void storesServerPriceAndNeverAcceptsCustomerPrice() {
        when(products.findById(5L)).thenReturn(Optional.of(product));
        controller.add(5L);
        verify(repo).insertIfAbsent(4L, 5L, new BigDecimal("900000"));
    }

    @Test
    void listPreservesOldUnknownPriceAndTimestamp() {
        Wishlist wish = new Wishlist();
        wish.setUserId(4L);
        wish.setProductId(5L);
        wish.setCreatedAt(LocalDateTime.of(2026, 11, 1, 10, 0));
        when(repo.findByUserIdOrderByCreatedAtDescProductIdDesc(4L)).thenReturn(List.of(wish));
        when(products.findAllById(List.of(5L))).thenReturn(List.of(product));
        var result = controller.list().get(0);
        assertNull(result.get("savedPrice"));
        assertEquals(wish.getCreatedAt(), result.get("savedAt"));
        assertEquals(new BigDecimal("900000"), result.get("price"));
    }

    @Test
    void bulkDeleteIsScopedToSignedInCustomerAndDeduplicatesIds() {
        when(repo.deleteOwned(4L, Set.of(5L, 6L))).thenReturn(2);
        assertEquals(Map.of("removed", 2), controller.removeMany(new WishlistController.BulkRemoval(List.of(5L, 6L, 5L))));
        verify(repo).deleteOwned(4L, Set.of(5L, 6L));
    }

    @Test
    void rejectsInvalidIdsAndNonCustomer() {
        assertThrows(ResponseStatusException.class, () -> controller.removeMany(new WishlistController.BulkRemoval(List.of(-1L))));
        when(user.getRole()).thenReturn("STAFF");
        assertThrows(ResponseStatusException.class, () -> controller.remove(5L));
        verifyNoInteractions(repo);
    }
}
