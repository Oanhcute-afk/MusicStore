package vn.edu.iuh.musicstore.controller;

import org.springframework.web.bind.annotation.*;
import org.springframework.http.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.iuh.musicstore.service.*;
import java.util.*;
import java.io.*;
import java.nio.file.*;
import java.math.BigDecimal;
import java.text.NumberFormat;
import org.apache.pdfbox.pdmodel.*;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType0Font;

@RestController
@RequestMapping("/api/invoices")
public class OrderInvoiceController {
    private final JdbcTemplate db;
    private final CurrentUser current;
    public OrderInvoiceController(JdbcTemplate db, CurrentUser current) {
        this.db = db;
        this.current = current;
    }

    @GetMapping("/{id}")
    @Transactional(readOnly = true)
    public Map<String, Object> invoice(@PathVariable Long id) {
        var u = current.get();
        var list = db.queryForList("SELECT id,order_code,customer_id,recipient_name,recipient_phone,shipping_address,subtotal,discount_amount,shipping_fee,total_amount,COALESCE(refunded_amount,0) refunded_amount,finalized_at,completed_at,payment_method,status FROM orders WHERE id=?",
            id);
        if (list.isEmpty())
            throw ErrorUtil.notFound("Không thấy đơn");
        var o = list.get(0);
        if ("CUSTOMER".equals(u.getRole()) && !u.getId().equals(((Number) o.get("customer_id")).longValue()))
            throw ErrorUtil.notFound("Không thấy đơn");
        if (!Set.of("CUSTOMER", "STAFF", "STAFF_LEADER", "ADMIN").contains(u.getRole()))
            throw ErrorUtil.forbidden();
        if (!(("DELIVERED".equals(o.get("status")) && o.get("finalized_at") != null) || ("CANCELLED".equals(o.get("status"))
            && o.get("completed_at") != null && new BigDecimal(o.get("refunded_amount").toString()).signum() > 0)))
            throw ErrorUtil.bad("Chỉ xuất phiếu cho đơn đã hoàn tất");
        o.put("payment_recorded", db.queryForObject("SELECT COUNT(*) FROM payments WHERE order_id=? AND status IN ('PAID','REFUNDED')",
            Long.class, id) > 0);
        return Map.of("order", o, "items", db.queryForList("SELECT product_name,sku,quantity,unit_price,line_total,COALESCE(refunded_quantity,0) refunded_quantity,COALESCE(refunded_amount,0) refunded_amount FROM order_items WHERE order_id=? ORDER BY id",
            id));
    }

    @GetMapping("/{id}/pdf")
    @Transactional(readOnly = true)
    public ResponseEntity<byte[]> pdf(@PathVariable Long id) throws IOException {
        var data = invoice(id);
        var order = (Map<?, ?>) data.get("order");
        var items = (List<?>) data.get("items");
        try (var doc = new PDDocument(); var output = new ByteArrayOutputStream()) {
            var font = PDType0Font.load(doc, fontFile().toFile());
            try (var writer = new PdfWriter(doc, font)) {
                writer.line("MUSICSTORE", 22);
                writer.line("PHIẾU XÁC NHẬN ĐƠN HÀNG", 15);
                writer.line("Mã đơn: " + order.get("order_code"), 12);
                writer.line("Giao thành công: " + order.get("completed_at"), 10);
                writer.line("Trạng thái: " + ("CANCELLED".equals(order.get("status")) ? "Đã hoàn tiền" : "Hoàn tất"),
                    10);
                writer.line("Người nhận: " + order.get("recipient_name") + " | " + order.get("recipient_phone"),
                    11);
                writer.line("Địa chỉ: " + order.get("shipping_address"), 11);
                writer.line("Phương thức: " + order.get("payment_method") + " | " + (Boolean.TRUE.equals(order.get("payment_recorded"))
                    ? "Đã ghi nhận thanh toán" : "Cần đối soát thanh toán"), 11);
                writer.line("SẢN PHẨM", 13);
                for (Object item : items) {
                    var i = (Map<?, ?>) item;
                    writer.line(i.get("product_name") + " (" + i.get("sku") + ")", 11);
                    writer.line("SL: " + i.get("quantity") + " × " + money(i.get("unit_price")) + " = " + money(i.get("line_total")),
                        10);
                    if (((Number) i.get("refunded_quantity")).intValue() > 0)
                        writer.line("Đã hoàn: " + i.get("refunded_quantity") + " | " + money(i.get("refunded_amount")),
                            10);
                }
                writer.line("Tạm tính: " + money(order.get("subtotal")), 11);
                writer.line("Voucher: -" + money(order.get("discount_amount")), 11);
                writer.line("Vận chuyển: " + money(order.get("shipping_fee")), 11);
                writer.line("Tổng đơn: " + money(order.get("total_amount")), 12);
                writer.line("Đã hoàn tiền: " + money(order.get("refunded_amount")), 11);
                writer.line("Giá trị còn lại: " + money(new BigDecimal(order.get("total_amount").toString()).subtract(new BigDecimal(order.get("refunded_amount")
                    .toString()))), 14);
                writer.line("Phiếu xác nhận nội bộ; không phải hóa đơn điện tử thuế. Thanh toán online và hoàn tiền có thể là mô phỏng.",
                    10);
            }
            doc.save(output);
            return PdfDownloadResponse.binary(output.toByteArray(), "MusicStore-" + id + ".pdf");
        }
    }

    @GetMapping("/{id}/download-data")
    @Transactional(readOnly = true)
    public ResponseEntity<Map<String, Object>> downloadData(@PathVariable Long id) throws IOException {
        return PdfDownloadResponse.json(pdf(id).getBody(), "MusicStore-" + id + ".pdf");
    }

    static String money(Object n) {
        return NumberFormat.getNumberInstance(Locale.forLanguageTag("vi-VN")).format(n == null ? BigDecimal.ZERO : new BigDecimal(n.toString()))
            + " đ";
    }

    static Path fontFile() {
        String wind = System.getenv().getOrDefault("WINDIR", "C:/Windows");
        String override = System.getenv("MUSICSTORE_PDF_FONT");
        List<String> paths = new ArrayList<>();
        if (override != null && !override.isBlank())
            paths.add(override);
        paths.addAll(List.of(wind + "/Fonts/arial.ttf", "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf",
            "/usr/share/fonts/truetype/liberation2/LiberationSans-Regular.ttf", "/System/Library/Fonts/Supplemental/Arial.ttf"));
        return paths.stream().map(Path::of).filter(Files::isRegularFile).findFirst().orElseThrow(() -> ErrorUtil.bad("Chưa có font Unicode cho PDF. Cấu hình MUSICSTORE_PDF_FONT."));
    }

    static final class PdfWriter implements AutoCloseable {
        final PDDocument doc;
        final PDType0Font font;
        PDPageContentStream stream;
        float y;
        PdfWriter(PDDocument d, PDType0Font f) throws IOException {
            doc = d;
            font = f;
            page();
        }

        void page() throws IOException {
            if (stream != null)
                stream.close();
            PDPage p = new PDPage(PDRectangle.A4);
            doc.addPage(p);
            stream = new PDPageContentStream(doc, p);
            y = 790;
        }

        String safe(String text) {
            StringBuilder b = new StringBuilder();
            text.codePoints().forEach(cp -> {
                String s = new String(Character.toChars(cp));
                if (Character.isISOControl(cp)) {
                    b.append(' ');
                    return;
                }
                try {
                    font.getStringWidth(s);
                    b.append(s);
                } catch (Exception ex) {
                    b.append('?');
                }
            });
            return b.toString();
        }

        void line(String text, int size) throws IOException {
            String clean = safe(text);
            StringBuilder row = new StringBuilder();
            for (int offset = 0; offset < clean.length();) {
                int cp = clean.codePointAt(offset);
                String c = new String(Character.toChars(cp));
                offset += Character.charCount(cp);
                if (font.getStringWidth(row + c) * size / 1000 > 495 && row.length() > 0) {
                    draw(row.toString(), size);
                    row.setLength(0);
                }
                row.append(c);
            }
            draw(row.toString(), size);
        }

        void draw(String text, int size) throws IOException {
            if (y < 55)
                page();
            stream.beginText();
            stream.setFont(font, size);
            stream.newLineAtOffset(48, y);
            stream.showText(text);
            stream.endText();
            y -= size + 7;
        }

        public void close() throws IOException {
            if (stream != null)
                stream.close();
        }
    }
}
