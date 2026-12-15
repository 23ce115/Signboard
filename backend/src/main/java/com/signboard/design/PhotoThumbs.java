package com.signboard.design;

import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;

/** Small JPEG copies of photos, so Gemini can look at a whole gallery in one request. */
public final class PhotoThumbs {
    private PhotoThumbs() {}

    public record Thumb(String mimeType, byte[] data) {}

    /** Longest side at most maxSide px. WEBP (which Java cannot read) is sent as is when small enough. */
    public static Thumb thumb(Path file, int maxSide) {
        try {
            BufferedImage img = ImageIO.read(file.toFile());
            if (img == null) {
                long size = Files.size(file);
                String name = file.getFileName().toString().toLowerCase(java.util.Locale.ROOT);
                return name.endsWith(".webp") && size <= 3_000_000 ? new Thumb("image/webp", Files.readAllBytes(file)) : null;
            }
            double scale = Math.min(1.0, (double) maxSide / Math.max(img.getWidth(), img.getHeight()));
            int w = Math.max(1, (int) Math.round(img.getWidth() * scale));
            int h = Math.max(1, (int) Math.round(img.getHeight() * scale));
            BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
            Graphics2D g = out.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g.setColor(java.awt.Color.WHITE);
            g.fillRect(0, 0, w, h);
            g.drawImage(img, 0, 0, w, h, null);
            g.dispose();
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            ImageIO.write(out, "jpg", bytes);
            return new Thumb("image/jpeg", bytes.toByteArray());
        } catch (Exception | OutOfMemoryError e) {
            return null;
        }
    }

    /** Width and height, or null when the file cannot be read. */
    public static int[] size(Path file) {
        try (var in = ImageIO.createImageInputStream(file.toFile())) {
            var readers = ImageIO.getImageReaders(in);
            if (!readers.hasNext()) return null;
            var r = readers.next();
            try {
                r.setInput(in);
                return new int[]{r.getWidth(0), r.getHeight(0)};
            } finally {
                r.dispose();
            }
        } catch (Exception e) {
            return null;
        }
    }
}
