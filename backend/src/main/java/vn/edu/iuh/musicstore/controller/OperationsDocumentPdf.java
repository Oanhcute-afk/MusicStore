package vn.edu.iuh.musicstore.controller;

import org.apache.pdfbox.pdmodel.*;
import org.apache.pdfbox.pdmodel.font.PDType0Font;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import java.io.*;
import java.math.BigDecimal;
import java.util.*;

/** Vietnamese internal documents. No internal column names or personal IDs are rendered. */
final class OperationsDocumentPdf implements AutoCloseable {
    private final PDDocument doc;
    private final PDType0Font font;
    private PDPageContentStream stream;
    private float y;
    private static final float LEFT = 46, RIGHT = 549;
    private OperationsDocumentPdf(PDDocument doc, PDType0Font font) throws IOException {
        this.doc = doc;
        this.font = font;
        page();
    }

    private void page() throws IOException {
        if (stream != null)
            stream.close();
        var p = new PDPage(PDRectangle.A4);
        doc.addPage(p);
        stream = new PDPageContentStream(doc, p);
        y = 790;
    }

    private void ensure(float h) throws IOException {
        if (y - h < 48)
            page();
    }

    private String safe(String value) {
        var b = new StringBuilder();
        value.codePoints().forEach(cp -> {
            String c = new String(Character.toChars(cp));
            if (Character.isISOControl(cp)) {
                b.append(' ');
                return;
            }
            try {
                font.getStringWidth(c);
                b.append(c);
            } catch (Exception e) {
                b.append('?');
            }
        });
        return b.toString();
    }

    private float width(String s, int size) throws IOException {
        return font.getStringWidth(safe(s)) * size / 1000;
    }

    private void text(String value, float x, float baseline, int size, boolean accent) throws IOException {
        stream.setNonStrokingColor(accent ? 0.47f : 0.15f, accent ? 0.28f : 0.13f, accent ? 0.17f : 0.11f);
        stream.beginText();
        stream.setFont(font, size);
        stream.newLineAtOffset(x, baseline);
        stream.showText(safe(value));
        stream.endText();
    }

    private void right(String s, float edge, float baseline, int size, boolean accent) throws IOException {
        text(s, edge - width(s, size), baseline, size, accent);
    }

    private List<String> wrap(String value, int size, float max) throws IOException {
        var lines = new ArrayList<String>();
        StringBuilder line = new StringBuilder();
        for (String word : safe(value).split("\\s+")) {
            if (line.length() > 0 && width(line + " " + word, size) > max) {
                lines.add(line.toString());
                line.setLength(0);
            }
            if (line.length() > 0)
                line.append(' ');
            for (int off = 0; off < word.length();) {
                int cp = word.codePointAt(off);
                String c = new String(Character.toChars(cp));
                off += Character.charCount(cp);
                if (line.length() > 0 && width(line + c, size) > max) {
                    lines.add(line.toString());
                    line.setLength(0);
                }
                line.append(c);
            }
        }
        if (line.length() > 0)
            lines.add(line.toString());
        return lines.isEmpty() ? List.of("—") : lines;
    }

    private void line(String s, int size, boolean accent) throws IOException {
        for (String part : wrap(s, size, RIGHT - LEFT)) {
            ensure(size + 7);
            text(part, LEFT, y, size, accent);
            y -= size + 7;
        }
    }

    private void divider() throws IOException {
        ensure(18);
        stream.setStrokingColor(.85f, .81f, .76f);
        stream.moveTo(LEFT, y);
        stream.lineTo(RIGHT, y);
        stream.stroke();
        y -= 17;
    }

    private void header(String title, String code, String date) throws IOException {
        text("musicstore.", LEFT, y, 23, false);
        right(code, RIGHT, y, 11, false);
        y -= 29;
        text(title, LEFT, y, 14, true);
        right(date, RIGHT, y, 10, false);
        y -= 22;
        divider();
    }

    private void tableHead(String amount) throws IOException {
        ensure(45);
        stream.setNonStrokingColor(.96f, .94f, .91f);
        stream.addRect(LEFT, y - 11, RIGHT - LEFT, 27);
        stream.fill();
        text("Nhạc cụ / SKU", LEFT + 8, y, 10, false);
        right("SL", 390, y, 10, false);
        right(amount, RIGHT - 8, y, 10, false);
        y -= 31;
    }

    private void item(String name, String sku, String qty, String amount) throws IOException {
        var parts = wrap(name + (sku.equals("—") ? "" : " · " + sku), 11, 296);
        ensure(20 + parts.size() * 16);
        float top = y;
        for (var part : parts) {
            text(part, LEFT + 8, y, 11, false);
            y -= 16;
        }
        right(qty, 390, top, 11, false);
        right(amount, RIGHT - 8, top, 11, false);
        y -= 7;
        divider();
    }

    private void total(String label, BigDecimal value) throws IOException {
        ensure(38);
        text(label, LEFT, y, 13, false);
        right(OrderInvoiceController.money(value), RIGHT, y, 15, true);
        y -= 30;
    }

    private static String v(Map<String, Object> r, String k) {
        return Objects.toString(r.get(k), "—");
    }

    private static BigDecimal n(Object o) {
        return o == null ? BigDecimal.ZERO : new BigDecimal(o.toString());
    }

    private static String date(Object o) {
        if (o == null)
            return "Chưa xác định";
        String s = o.toString();
        return s.length() >= 10 ? s.substring(8, 10) + "/" + s.substring(5, 7) + "/" + s.substring(0, 4) : s;
    }

    static byte[] render(String type, long id, Map<String, Object> r, List<Map<String, Object>> items) throws IOException {
        try (var doc = new PDDocument(); var out = new ByteArrayOutputStream()) {
            var font = PDType0Font.load(doc, OrderInvoiceController.fontFile().toFile());
            try (var w = new OperationsDocumentPdf(doc, font)) {
                String heading = switch (type) {
                    case "refund" -> "PHIẾU XÁC NHẬN HOÀN TIỀN";
                    case "exchange" -> "PHIẾU XÁC NHẬN ĐỔI HÀNG";
                    case "warranty" -> "PHIẾU XỬ LÝ BẢO HÀNH";
                    default -> "PHIẾU NHẬP KHO";
                };
                String prefix = switch (type) {
                    case "refund" -> "HT";
                    case "exchange" -> "DH";
                    case "warranty" -> "BH";
                    default -> "NK";
                };
                w.header(heading, type.equals("stock") ? v(r, "receipt_code") : prefix + "-" + String.format(Locale.ROOT,
                    "%06d", id), date(r.get(type.equals("stock") ? "completed_at" : "closed_at")));
                if (type.equals("stock")) {
                    w.line("Người lập: " + v(r, "processed_by"), 11, false);
                    w.tableHead("Thành tiền");
                    BigDecimal sum = BigDecimal.ZERO;
                    for (var i : items) {
                        BigDecimal amount = n(i.get("unit_cost")).multiply(n(i.get("quantity")));
                        sum = sum.add(amount);
                        w.item(v(i, "product_name"), v(i, "sku"), v(i, "quantity"), OrderInvoiceController.money(amount));
                        w.line("Đơn giá nhập: " + OrderInvoiceController.money(i.get("unit_cost")), 10, false);
                    }
                    w.total("Tổng giá trị nhập", sum);
                    w.line("Ghi chú: " + v(r, "note"), 11, false);
                } else {
                    w.line("Đơn hàng: " + v(r, "order_code"), 11, false);
                    w.line("Hồ sơ #" + id + "  ·  Người xử lý: " + v(r, "processed_by"), 11, false);
                    w.tableHead(type.equals("refund") ? "Tiền hoàn" : "Kết quả");
                    String decision = switch (v(r, "decision")) {
                        case "REFUND" -> "Hoàn tiền";
                        case "EXCHANGE" -> "Đổi hàng";
                        case "REPAIR" -> "Sửa chữa";
                        case "REJECT" -> "Từ chối";
                        default -> "Đã xử lý";
                    };
                    w.item(v(r, "product_name"), v(r, "sku"), v(r, "requested_quantity"), type.equals("refund")
                        ? OrderInvoiceController.money(r.get("refund_amount")) : decision);
                    if (r.get("serial_code") != null)
                        w.line("Serial: " + v(r, "serial_code"), 11, false);
                    w.line("Lý do: " + v(r, "reason"), 11, false);
                    w.line("Kiểm tra: " + v(r, "inspection"), 11, false);
                    w.line("Quyết định: " + decision + " — " + v(r, "decision_note"), 11, false);
                    w.line("Kết quả xử lý: " + v(r, "completion_note"), 11, false);
                    w.divider();
                    if (type.equals("refund")) {
                        w.total("Tổng tiền hoàn", n(r.get("refund_amount")));
                        w.line("Đã ghi nhận hoàn tiền mô phỏng", 11, true);
                    } else
                        w.line("Hồ sơ đã hoàn tất", 12, true);
                }
                w.line("Chứng từ nội bộ · Không phải hóa đơn điện tử thuế.", 10, false);
            }
            doc.save(out);
            return out.toByteArray();
        }
    }

    public void close() throws IOException {
        if (stream != null)
            stream.close();
    }
}
