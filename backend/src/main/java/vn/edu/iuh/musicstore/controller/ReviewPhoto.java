package vn.edu.iuh.musicstore.controller;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;
import javax.imageio.ImageIO;
import javax.imageio.stream.ImageInputStream;
import org.springframework.web.multipart.MultipartFile;
import vn.edu.iuh.musicstore.service.ErrorUtil;

final class ReviewPhoto {
    static byte[] decode(MultipartFile file) {
        if (file.getSize() > 1024 * 1024)
            throw ErrorUtil.bad("Ảnh tối đa 1 MB");
        try (ImageInputStream in = ImageIO.createImageInputStream(new ByteArrayInputStream(file.getBytes()))) {
            var readers = ImageIO.getImageReaders(in);
            if (!readers.hasNext())
                throw ErrorUtil.bad("Chỉ nhận ảnh JPEG hoặc PNG hợp lệ");
            var reader = readers.next();
            try {
                String format = reader.getFormatName();
                if (!format.equalsIgnoreCase("JPEG") && !format.equalsIgnoreCase("PNG"))
                    throw ErrorUtil.bad("Chỉ nhận ảnh JPEG hoặc PNG");
                reader.setInput(in, true, true);
                int w = reader.getWidth(0), h = reader.getHeight(0);
                if (w < 1 || h < 1 || w > 6000 || h > 6000 || (long) w * h > 16000000)
                    throw ErrorUtil.bad("Kích thước ảnh quá lớn");
                var original = reader.read(0);
                double scale = Math.min(1.0, 1600.0 / Math.max(w, h));
                BufferedImage rgb = new BufferedImage(Math.max(1, (int)(w * scale)), Math.max(1, (int)(h * scale)),
                    BufferedImage.TYPE_INT_RGB);
                Graphics2D g = rgb.createGraphics();
                g.setColor(Color.WHITE);
                g.fillRect(0, 0, rgb.getWidth(), rgb.getHeight());
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                g.drawImage(original, 0, 0, rgb.getWidth(), rgb.getHeight(), null);
                g.dispose();
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                if (!ImageIO.write(rgb, "jpeg", out))
                    throw new IOException("JPEG encoder missing");
                return out.toByteArray();
            } finally {
                reader.dispose();
            }
        } catch (IOException e) {
            throw ErrorUtil.bad("Không đọc được ảnh");
        }
    }
}
