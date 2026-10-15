package vn.edu.iuh.musicstore.service;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PredeployFeaturesTest {
    @Test
    void aiCartIsOnlyCappedByStock() {
        assertEquals(1, OrderService.aiCartQuantity(2, 1));
        assertEquals(2, OrderService.aiCartQuantity(2, 3));
        assertEquals(0, OrderService.aiCartQuantity(2, 0));
        assertEquals(0, OrderService.aiCartQuantity(0, 5));
    }

    @Test
    void searchSupportsAccentSkuAndSmallTypo() {
        assertTrue(CatalogText.score("piano dien", "Piano Điện Yamaha P-225") >= 0);
        assertTrue(CatalogText.score("yamha", "Guitar Acoustic Yamaha F310") >= 0);
        assertTrue(CatalogText.score("F310", "Guitar Acoustic Yamaha F310 GTR001") >= 0);
        assertTrue(CatalogText.score("GTR001", "Guitar Yamaha F310 GTR001") >= 0);
        assertEquals( - 1, CatalogText.score("piano dien", "Guitar Acoustic Yamaha F310"));
    }

    @Test
    void comparisonGroupsSeparateAcousticAndElectric() {
        assertEquals(ComparisonGroup.of(1L, "Guitar Acoustic Yamaha F310", ""), ComparisonGroup.of(1L, "Guitar Fender FA-125",
            "Guitar acoustic dáng dreadnought"));
        assertNotEquals(ComparisonGroup.of(1L, "Guitar Acoustic Yamaha F310", ""), ComparisonGroup.of(1L, "Guitar Điện Ibanez",
            ""));
    }
}
