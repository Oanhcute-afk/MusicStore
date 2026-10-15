package vn.edu.iuh.musicstore.controller;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Assumptions;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class OperationsDocumentPdfTest {
    @Test
    void refundDocumentUsesVietnameseAndNoInternalFields() throws Exception {
        boolean font;
        try {
            font = OrderInvoiceController.fontFile() != null;
        } catch (RuntimeException e) {
            font = false;
        }
        Assumptions.assumeTrue(font, "Cần font Unicode");
        var row = new HashMap<String, Object>();
        row.put("order_code", "MS-DEMO-001");
        row.put("closed_at", "2026-11-27 10:00:00");
        row.put("product_name", "Trống Cajon LP Aspire");
        row.put("sku", "DRM-01");
        row.put("requested_quantity", 1);
        row.put("refund_amount", 3059700);
        row.put("decision", "REFUND");
        row.put("reason", "Sản phẩm bị hư hỏng");
        byte[] pdf = OperationsDocumentPdf.render("refund", 6, row, List.of());
        PdfDownloadResponse.validate(pdf);
        try (var doc = PDDocument.load(pdf)) {
            String text = new PDFTextStripper().getText(doc);
            assertTrue(text.contains("PHIẾU XÁC NHẬN HOÀN TIỀN"));
            assertTrue(text.contains("Trống Cajon"));
            assertTrue(text.contains("MS-DEMO-001"));
            assertFalse(text.contains("refund_amount"));
            assertTrue(text.contains("mô phỏng"));
        }
    }
}
