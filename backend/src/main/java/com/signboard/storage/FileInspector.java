package com.signboard.storage;

import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.Locale;

/**
 * Checks what a file really is by its first bytes (not just its name), and makes safe file names.
 * Pure functions, so they are easy to unit test.
 */
public final class FileInspector {
    private FileInspector() {}

    /** Returns the detected kind, or null when the bytes do not match the claimed extension. */
    public static FileKind detect(String originalName, byte[] head) {
        FileKind claimed = FileKind.fromExtension(extension(originalName));
        if (claimed == null || head == null) return null;
        return switch (claimed) {
            case JPG -> startsWith(head, 0xFF, 0xD8, 0xFF) ? FileKind.JPG : null;
            case PNG -> startsWith(head, 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A) ? FileKind.PNG : null;
            case WEBP -> head.length >= 12 && ascii(head, 0, 4).equals("RIFF") && ascii(head, 8, 4).equals("WEBP")
                    ? FileKind.WEBP : null;
            case PDF -> startsWith(head, '%', 'P', 'D', 'F', '-') ? FileKind.PDF : null;
            case TXT, CSV -> looksLikeText(head) ? claimed : null;
        };
    }

    /** UTF-8 text with no NUL bytes. A partial multi-byte char at the very end is tolerated. */
    static boolean looksLikeText(byte[] bytes) {
        for (byte b : bytes) if (b == 0) return false;
        var decoder = StandardCharsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT);
        int len = bytes.length;
        for (int trim = 0; trim < 4 && len - trim >= 0; trim++) {
            try {
                decoder.reset().decode(ByteBuffer.wrap(bytes, 0, len - trim));
                return true;
            } catch (CharacterCodingException e) {
                // try again without a possibly cut multi-byte character at the end
            }
        }
        return false;
    }

    public static String extension(String name) {
        if (name == null) return null;
        String base = baseName(name);
        int dot = base.lastIndexOf('.');
        return dot < 0 || dot == base.length() - 1 ? null : base.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    /**
     * "../../Menu Été (2).JPEG" -> "Menu_Ete_2.jpg". Strips any folder part, accents and
     * unusual characters, limits the length and forces the canonical extension.
     */
    public static String sanitize(String originalName, FileKind kind) {
        String base = baseName(originalName == null ? "" : originalName);
        int dot = base.lastIndexOf('.');
        String stem = dot > 0 ? base.substring(0, dot) : base;
        stem = Normalizer.normalize(stem, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        stem = stem.replaceAll("[^A-Za-z0-9._-]+", "_")
                .replaceAll("\\.{2,}", ".")
                .replaceAll("_{2,}", "_")
                .replaceAll("^[._-]+|[._-]+$", "");
        if (stem.length() > 80) stem = stem.substring(0, 80);
        if (stem.isEmpty()) stem = "file";
        return stem + "." + kind.ext;
    }

    /** A clean label for display: folder parts removed, control characters dropped, length limited. */
    public static String displayName(String originalName) {
        String base = baseName(originalName == null ? "" : originalName).replaceAll("\\p{Cntrl}", "").trim();
        if (base.isEmpty()) base = "file";
        return base.length() > 200 ? base.substring(0, 200) : base;
    }

    private static String baseName(String name) {
        String n = name.replace('\\', '/');
        int slash = n.lastIndexOf('/');
        return slash >= 0 ? n.substring(slash + 1) : n;
    }

    private static boolean startsWith(byte[] head, int... sig) {
        if (head.length < sig.length) return false;
        for (int i = 0; i < sig.length; i++) if ((head[i] & 0xFF) != sig[i]) return false;
        return true;
    }

    private static String ascii(byte[] b, int off, int len) {
        return new String(b, off, len, StandardCharsets.US_ASCII);
    }
}
