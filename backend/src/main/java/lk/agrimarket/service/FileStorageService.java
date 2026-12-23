package lk.agrimarket.service;

import lk.agrimarket.config.AppProps;
import lk.agrimarket.web.ApiException;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Iterator;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Safe image storage: content-sniffs the bytes (never trusts the filename/content-type),
 * decodes and RE-ENCODES to JPEG (this strips EXIF/GPS metadata), caps dimensions,
 * stores under a random name outside the web root.
 */
@Service
public class FileStorageService {
    private static final Pattern SAFE_NAME = Pattern.compile("^[a-f0-9\\-]{36}\\.jpg$");
    private static final int MAX_SIDE = 1600;
    private static final long MAX_PIXELS = 25_000_000L;

    private final Path root;
    private final Path slipRoot;
    private final long maxBytes;

    public FileStorageService(AppProps props) throws IOException {
        this.root = Paths.get(props.storage().uploadDir()).toAbsolutePath().normalize();
        this.slipRoot = this.root.resolve("private-slips").normalize();
        this.maxBytes = props.storage().maxImageBytes();
        Files.createDirectories(root);
        Files.createDirectories(slipRoot);
    }

    public String storeImage(MultipartFile file) {
        return storeInto(file, root);
    }

    /** Stores a private payment receipt outside the public /api/files directory (EXIF/GPS stripped). */
    public String storePrivateSlip(MultipartFile file) {
        return storeInto(file, slipRoot);
    }

    public Resource loadPrivateSlip(String name) {
        if (name == null || !SAFE_NAME.matcher(name).matches()) throw ApiException.notFound("Slip");
        Path p = slipRoot.resolve(name).normalize();
        if (!p.startsWith(slipRoot) || !Files.isRegularFile(p)) throw ApiException.notFound("Slip");
        return new FileSystemResource(p);
    }

    private String storeInto(MultipartFile file, Path dir) {
        if (file == null || file.isEmpty()) throw ApiException.badRequest("FILE_EMPTY", "No file uploaded");
        if (file.getSize() > maxBytes) throw ApiException.badRequest("FILE_TOO_LARGE", "Image is too large");
        try {
            byte[] bytes = file.getBytes();
            if (!looksLikeJpegOrPng(bytes)) throw ApiException.badRequest("FILE_TYPE", "Only JPEG or PNG images are allowed");

            try (ImageInputStream in = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
                Iterator<ImageReader> readers = ImageIO.getImageReaders(in);
                if (!readers.hasNext()) throw ApiException.badRequest("FILE_TYPE", "Unreadable image");
                ImageReader reader = readers.next();
                try {
                    reader.setInput(in);
                    long pixels = (long) reader.getWidth(0) * reader.getHeight(0);
                    if (pixels > MAX_PIXELS) throw ApiException.badRequest("FILE_TOO_LARGE", "Image dimensions too large");
                    BufferedImage src = reader.read(0);
                    BufferedImage out = normalize(src);
                    String name = UUID.randomUUID() + ".jpg";
                    Path target = dir.resolve(name).normalize();
                    if (!target.startsWith(dir)) throw ApiException.badRequest("FILE_TYPE", "Invalid file name");
                    try (var os = Files.newOutputStream(target)) {
                        if (!ImageIO.write(out, "jpg", os)) throw ApiException.badRequest("FILE_TYPE", "Could not process image");
                    }
                    return name;
                } finally {
                    reader.dispose();
                }
            }
        } catch (IOException e) {
            throw ApiException.badRequest("FILE_TYPE", "Could not process image");
        }
    }

    public Resource load(String name) {
        if (name == null || !SAFE_NAME.matcher(name).matches()) throw ApiException.notFound("File");
        Path p = root.resolve(name).normalize();
        if (!p.startsWith(root) || !Files.isRegularFile(p)) throw ApiException.notFound("File");
        return new FileSystemResource(p);
    }

    public void delete(String name) {
        if (name == null || !SAFE_NAME.matcher(name).matches()) return;
        try { Files.deleteIfExists(root.resolve(name).normalize()); } catch (IOException ignored) { }
    }

    private static boolean looksLikeJpegOrPng(byte[] b) {
        if (b.length < 12) return false;
        boolean jpeg = (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8 && (b[2] & 0xFF) == 0xFF;
        boolean png = (b[0] & 0xFF) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G';
        return jpeg || png;
    }

    /** Flatten to RGB on white, downscale if needed. New image carries no metadata. */
    private static BufferedImage normalize(BufferedImage src) {
        int w = src.getWidth(), h = src.getHeight();
        double scale = Math.min(1.0, (double) MAX_SIDE / Math.max(w, h));
        int nw = Math.max(1, (int) Math.round(w * scale)), nh = Math.max(1, (int) Math.round(h * scale));
        BufferedImage out = new BufferedImage(nw, nh, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = out.createGraphics();
        try {
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, nw, nh);
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.drawImage(src, 0, 0, nw, nh, null);
        } finally {
            g.dispose();
        }
        return out;
    }
}
