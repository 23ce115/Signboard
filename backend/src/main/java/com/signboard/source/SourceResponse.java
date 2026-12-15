package com.signboard.source;

import java.time.Instant;

/** What the API returns for a source. fileUrl is set for uploaded files. */
public record SourceResponse(
        Long id,
        SourceType type,
        SourceRole role,
        String label,
        String caption,
        SourceStatus status,
        String fileUrl,
        String textPreview,
        Instant createdAt
) {
    private static final int PREVIEW = 300;

    public static SourceResponse from(Source s) {
        String fileUrl = s.getPath() == null ? null : "/files/" + s.getPath();
        String text = s.getText();
        String preview = text == null ? null
                : text.length() <= PREVIEW ? text : text.substring(0, PREVIEW) + "…";
        return new SourceResponse(s.getId(), s.getType(), s.getRole(), s.getLabel(), s.getCaption(),
                s.getStatus(), fileUrl, preview, s.getCreatedAt());
    }
}
