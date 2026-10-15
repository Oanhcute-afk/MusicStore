package vn.edu.iuh.musicstore.service;

import org.junit.jupiter.api.Test;
import vn.edu.iuh.musicstore.model.*;
import vn.edu.iuh.musicstore.repository.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CatalogPageAdviceTest {
    @Test
    void liveFactsReadVariantsAndPromotionOnceAndSkipHeavyTables() {
        var products = mock(ProductRepository.class);
        var variants = mock(ProductVariantRepository.class);
        var images = mock(ProductImageRepository.class);
        var values = mock(ProductAttributeValueRepository.class);
        var attrs = mock(ProductAttributeRepository.class);
        var promotions = mock(PromotionRepository.class);
        var reviews = mock(ReviewRepository.class);
        var brands = mock(BrandRepository.class);
        var categories = mock(CategoryRepository.class);
        var service = new CatalogService(products, variants, images, values, attrs, promotions, reviews, brands,
            categories, mock(org.springframework.jdbc.core.JdbcTemplate.class));
        Product product = new Product();
        product.setId(76L);
        product.setName("Yamaha GB1K");
        product.setIsActive(true);
        product.setCategoryId(1L);
        product.setBrandId(2L);
        product.setPromotionId(3L);
        Category category = new Category();
        category.setIsActive(true);
        category.setName("Grand Piano");
        Brand brand = new Brand();
        brand.setIsActive(true);
        brand.setName("Yamaha");
        Promotion promo = new Promotion();
        promo.setIsActive(true);
        promo.setDiscountType("PERCENT");
        promo.setDiscountValue(BigDecimal.TEN);
        promo.setStartAt(LocalDateTime.now().minusDays(1));
        promo.setEndAt(LocalDateTime.now().plusDays(1));
        ProductVariant a = variant(1, 325000000, 2, true), b = variant(2, 350000000, 1, true), hidden = variant(3,
            1000, 50, false);
        when(products.findById(76L)).thenReturn(Optional.of(product));
        when(categories.findById(1L)).thenReturn(Optional.of(category));
        when(brands.findById(2L)).thenReturn(Optional.of(brand));
        when(promotions.findById(3L)).thenReturn(Optional.of(promo));
        when(variants.findByProductId(76L)).thenReturn(List.of(b, a, hidden));
        var result = service.pageAdviceDetail(76L);
        assertEquals(0, new BigDecimal("292500000").compareTo((BigDecimal) result.get("price")));
        assertEquals(3, result.get("stock"));
        assertEquals(2, ((List<?>) result.get("variants")).size());
        verify(variants, times(1)).findByProductId(76L);
        verify(promotions, times(1)).findById(3L);
        verifyNoInteractions(images, values, attrs, reviews);
        promo.setEndAt(LocalDateTime.now().minusSeconds(1));
        assertEquals(0, new BigDecimal("325000000").compareTo((BigDecimal) service.pageAdviceDetail(76L).get("price")));
        brand.setIsActive(false);
        assertThrows(org.springframework.web.server.ResponseStatusException.class, () -> service.pageAdviceDetail(76L));
    }

    private ProductVariant variant(long id, long price, int stock, boolean active) {
        ProductVariant v = new ProductVariant();
        v.setId(id);
        v.setPrice(BigDecimal.valueOf(price));
        v.setStockQuantity(stock);
        v.setIsActive(active);
        return v;
    }
}
