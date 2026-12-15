package com.signboard.site;

import java.util.List;
import java.util.Map;

/**
 * What a public page needs and nothing more: no sources' text, research, warnings or build details.
 * content holds copy, facts, menu, design and businessType.
 */
public record PublicSiteResponse(
        String businessName,
        String city,
        String slug,
        SiteStatus status,
        Map<String, Object> content,
        List<Photo> photos
) {
    public record Photo(Long id, String role, String url, String caption) {}
}
