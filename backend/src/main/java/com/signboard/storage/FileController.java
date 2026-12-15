package com.signboard.storage;

import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

/**
 * Serves uploaded files at /files/{siteId}/{name}. Public, because published pages show these photos;
 * stored names carry a random prefix so they cannot be guessed.
 */
@RestController
public class FileController {

    private static final Pattern SAFE_NAME = Pattern.compile("[A-Za-z0-9._-]{1,120}");

    private final StorageService storage;

    public FileController(StorageService storage) {
        this.storage = storage;
    }

    @GetMapping("/files/{siteId:\\d+}/{name:.+}")
    public ResponseEntity<Resource> file(@PathVariable long siteId, @PathVariable String name) {
        if (!SAFE_NAME.matcher(name).matches() || name.startsWith(".")) return ResponseEntity.notFound().build();
        Path p = storage.resolve(siteId + "/" + name);
        if (p == null || !Files.isRegularFile(p)) return ResponseEntity.notFound().build();
        FileKind kind = FileKind.fromExtension(FileInspector.extension(name));
        if (kind == null) return ResponseEntity.notFound().build();
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(kind.contentType))
                .cacheControl(CacheControl.maxAge(7, TimeUnit.DAYS))
                .header("X-Content-Type-Options", "nosniff")
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline")
                .body(new FileSystemResource(p));
    }
}
