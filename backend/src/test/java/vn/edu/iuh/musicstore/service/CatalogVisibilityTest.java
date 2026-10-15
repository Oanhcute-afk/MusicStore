package vn.edu.iuh.musicstore.service;

import java.util.Optional;
import org.junit.jupiter.api.Test;
import vn.edu.iuh.musicstore.model.*;
import vn.edu.iuh.musicstore.repository.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CatalogVisibilityTest {
    final ProductRepository products = mock(ProductRepository.class);
    final CategoryRepository categories = mock(CategoryRepository.class);
    final BrandRepository brands = mock(BrandRepository.class);
    final CatalogService catalog = new CatalogService(products, mock(ProductVariantRepository.class),
        mock(ProductImageRepository.class), mock(ProductAttributeValueRepository.class), mock(ProductAttributeRepository.class),
        mock(PromotionRepository.class), mock(ReviewRepository.class), brands, categories, mock(org.springframework.jdbc.core.JdbcTemplate.class));

    @Test
    void hiddenParentDoesNotMutateProductAndReactivationRestoresVisibility() {
        Product p = new Product();
        p.setId(7L);
        p.setIsActive(true);
        p.setCategoryId(2L);
        p.setBrandId(3L);
        Category c = new Category();
        c.setIsActive(true);
        Brand b = new Brand();
        b.setIsActive(true);
        when(categories.findById(2L)).thenReturn(Optional.of(c));
        when(brands.findById(3L)).thenReturn(Optional.of(b));
        when(products.findById(7L)).thenReturn(Optional.of(p));
        assertTrue(catalog.isVisible(p));
        c.setIsActive(false);
        assertFalse(catalog.isVisible(p));
        assertTrue(p.getIsActive());
        assertThrows(org.springframework.web.server.ResponseStatusException.class, () -> catalog.detail(7L));
        c.setIsActive(true);
        b.setIsActive(false);
        assertFalse(catalog.isVisible(p));
        assertThrows(org.springframework.web.server.ResponseStatusException.class, () -> catalog.detail(7L));
        b.setIsActive(true);
        assertTrue(catalog.isVisible(p));
        p.setIsActive(false);
        assertFalse(catalog.isVisible(p));
    }

    @Test
    void optionalBrandAllowedButInvalidParentNotAllowed() {
        Product p = new Product();
        p.setCategoryId(2L);
        p.setIsActive(true);
        Category c = new Category();
        c.setIsActive(true);
        when(categories.findById(2L)).thenReturn(Optional.of(c));
        assertTrue(catalog.isVisible(p));
        p.setBrandId(9L);
        assertFalse(catalog.isVisible(p));
        p.setBrandId(null);
        p.setCategoryId(null);
        assertFalse(catalog.isVisible(p));
        assertFalse(catalog.isVisible(null));
    }
}
