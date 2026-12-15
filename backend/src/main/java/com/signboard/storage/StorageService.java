package com.signboard.storage;

import com.signboard.config.AppProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.UUID;

/**
 * Stores uploads on disk under the upload dir (outside any web root):
 * {uploadDir}/{siteId}/{random}-{safe-name}.{ext}. Paths in the database are relative to uploadDir.
 */
@Service
public class StorageService {

    private static final Logger log = LoggerFactory.getLogger(StorageService.class);

    private final Path root;

    public StorageService(AppProperties props) {
        this.root = Path.of(props.uploadDir()).toAbsolutePath().normalize();
        try {
            Files.createDirectories(root);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot create upload dir " + root, e);
        }
        log.info("Uploads are stored in {}", root);
    }

    public Path root() {
        return root;
    }

    /** Saves the stream and returns the path relative to the upload dir, e.g. "12/ab12cd34-menu.jpg". */
    public String save(long siteId, String safeName, InputStream in) throws IOException {
        String stored = UUID.randomUUID().toString().substring(0, 8) + "-" + safeName;
        Path dir = root.resolve(Long.toString(siteId));
        Files.createDirectories(dir);
        Path target = dir.resolve(stored).normalize();
        if (!target.startsWith(root)) throw new IOException("Invalid target path");
        Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
        return siteId + "/" + stored;
    }

    /** Resolves a relative path safely; returns null for anything outside the upload dir. */
    public Path resolve(String relative) {
        if (relative == null || relative.isBlank()) return null;
        Path p = root.resolve(relative).normalize();
        return p.startsWith(root) && !p.equals(root) ? p : null;
    }

    public void deleteQuietly(String relative) {
        Path p = resolve(relative);
        if (p == null) return;
        try {
            Files.deleteIfExists(p);
        } catch (IOException e) {
            log.warn("Could not delete {}: {}", p, e.getMessage());
        }
    }

    public void deleteSiteFolderQuietly(long siteId) {
        Path dir = root.resolve(Long.toString(siteId)).normalize();
        if (!dir.startsWith(root) || !Files.isDirectory(dir)) return;
        try (var files = Files.list(dir)) {
            files.forEach(f -> {
                try { Files.deleteIfExists(f); } catch (IOException ignored) { }
            });
            Files.deleteIfExists(dir);
        } catch (IOException e) {
            log.warn("Could not delete {}: {}", dir, e.getMessage());
        }
    }
}
