package vn.edu.iuh.musicstore.service;

import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.Base64;

/** Validate dimensions before decode; re-encode to strip metadata and reject non-images. */
public final class SupportImage {
    private SupportImage() {}
    public static byte[] decode(String encoded) {
        if (encoded == null || encoded.isBlank()) return null;
        if (encoded.length() > 700000) throw ErrorUtil.bad("Ảnh tối đa 512 KB");
        try {
            byte[] input = Base64.getDecoder().decode(encoded);
            if (input.length > 512 * 1024) throw ErrorUtil.bad("Ảnh tối đa 512 KB");
            try (var stream = new MemoryCacheImageInputStream(new ByteArrayInputStream(input))) {
                var readers = ImageIO.getImageReaders(stream);
                if (!readers.hasNext()) throw ErrorUtil.bad("Chỉ nhận JPG/PNG");
                var reader = readers.next();
                try {
                    if (!java.util.Set.of("JPEG", "PNG").contains(reader.getFormatName().toUpperCase(java.util.Locale.ROOT))) throw ErrorUtil.bad("Chỉ nhận JPG/PNG");
                    reader.setInput(stream, true, true);
                    if ((long) reader.getWidth(0) * reader.getHeight(0) > 4_000_000) throw ErrorUtil.bad("Ảnh quá lớn (tối đa 4 megapixel)");
                    var image = reader.read(0);
                    var out = new ByteArrayOutputStream();
                    if (!ImageIO.write(image, "png", out) || out.size() > 1024 * 1024) throw ErrorUtil.bad("Ảnh sau xử lý vượt 1 MB");
                    return out.toByteArray();
                } finally { reader.dispose(); }
            }
        } catch (org.springframework.web.server.ResponseStatusException ex) { throw ex; }
        catch (Exception ex) { throw ErrorUtil.bad("Ảnh không hợp lệ"); }
    }
}
