package com.signboard.storage;

import java.util.Set;

/** The file types Signboard accepts, with their canonical extension and content type. */
public enum FileKind {
    JPG("jpg", "image/jpeg"),
    PNG("png", "image/png"),
    WEBP("webp", "image/webp"),
    PDF("pdf", "application/pdf"),
    TXT("txt", "text/plain; charset=utf-8"),
    CSV("csv", "text/csv; charset=utf-8");

    public final String ext;
    public final String contentType;

    FileKind(String ext, String contentType) {
        this.ext = ext;
        this.contentType = contentType;
    }

    public boolean isImage() {
        return this == JPG || this == PNG || this == WEBP;
    }

    public boolean isText() {
        return this == TXT || this == CSV;
    }

    public static final Set<FileKind> IMAGES = Set.of(JPG, PNG, WEBP);

    public static FileKind fromExtension(String ext) {
        if (ext == null) return null;
        return switch (ext.toLowerCase()) {
            case "jpg", "jpeg" -> JPG;
            case "png" -> PNG;
            case "webp" -> WEBP;
            case "pdf" -> PDF;
            case "txt" -> TXT;
            case "csv" -> CSV;
            default -> null;
        };
    }
}
