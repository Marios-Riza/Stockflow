package com.stockflow.service;

import com.stockflow.exception.InvalidSearchException;
import com.stockflow.exception.ProductNotFoundException;
import com.stockflow.repository.ProductRepository;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Locale;
import java.util.Optional;
import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;
import javax.imageio.stream.MemoryCacheImageOutputStream;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
public class ProductImageService {
    private final ProductRepository products;
    private final JdbcTemplate jdbc;
    public record ImageData(String contentType, byte[] bytes) {}

    public ProductImageService(ProductRepository products, JdbcTemplate jdbc) {
        this.products = products;
        this.jdbc = jdbc;
    }

    // Decode and re-encode only real JPEG/PNG images, not arbitrary uploaded files.
    private ImageData validate(MultipartFile file) {
        if (file.isEmpty() || file.getSize() > 2 * 1024 * 1024)
            throw new InvalidSearchException("Select a JPEG or PNG image up to 2 MB");
        try (var input = new MemoryCacheImageInputStream(new ByteArrayInputStream(file.getBytes()))) {
            var readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) throw new InvalidSearchException("Invalid image");
            var reader = readers.next();
            try {
                String format = reader.getFormatName().toLowerCase(Locale.ROOT);
                if (!format.equals("jpeg") && !format.equals("png"))
                    throw new InvalidSearchException("Only JPEG and PNG images are supported");
                reader.setInput(input, true, true);
                int width = reader.getWidth(0), height = reader.getHeight(0);
                if (width <= 0 || height <= 0 || width > 3000 || height > 3000 || (long) width * height > 4000000)
                    throw new InvalidSearchException("Image must be at most 3000 px per side and 4 megapixels");
                BufferedImage image = reader.read(0);
                var output = new ByteArrayOutputStream();
                try (var stream = new MemoryCacheImageOutputStream(output)) {
                    if (!ImageIO.write(image, format, stream)) throw new InvalidSearchException("Unable to encode image");
                }
                byte[] bytes = output.toByteArray();
                if (bytes.length == 0 || bytes.length > 5 * 1024 * 1024)
                    throw new InvalidSearchException("Encoded image is too large; use a smaller image");
                return new ImageData(format.equals("jpeg") ? "image/jpeg" : "image/png", bytes);
            } finally { reader.dispose(); }
        } catch (IOException | IllegalArgumentException ex) {
            throw new InvalidSearchException("Invalid or unreadable image");
        }
    }

    @Transactional
    public void upload(Long id, MultipartFile file) {
        ImageData image = validate(file);
        var product = products.findByIdForUpdate(id).orElseThrow(() -> new ProductNotFoundException(id));
        jdbc.update("""
                INSERT INTO product_images(product_id, content_type, image_data) VALUES (?, ?, ?)
                ON CONFLICT(product_id) DO UPDATE SET content_type = EXCLUDED.content_type, image_data = EXCLUDED.image_data
                """, id, image.contentType(), image.bytes());
        product.setHasImage(true);
        products.saveAndFlush(product);
    }

    @Transactional
    public void remove(Long id) {
        var product = products.findByIdForUpdate(id).orElseThrow(() -> new ProductNotFoundException(id));
        jdbc.update("DELETE FROM product_images WHERE product_id = ?", id);
        product.setHasImage(false);
        products.saveAndFlush(product);
    }

    @Transactional(readOnly = true)
    public Optional<ImageData> get(Long id, boolean staff) {
        return jdbc.query("""
                SELECT i.content_type, i.image_data FROM product_images i
                JOIN products p ON p.id = i.product_id
                WHERE p.id = ? AND (? OR NOT p.archived)
                """, (rs, row) -> new ImageData(rs.getString(1), rs.getBytes(2)), id, staff).stream().findFirst();
    }
}
