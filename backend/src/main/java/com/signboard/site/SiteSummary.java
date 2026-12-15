package com.signboard.site;

import java.time.Instant;

public record SiteSummary(Long id, String businessName, String city, String slug, SiteStatus status,
                          Instant updatedAt) {
    public static SiteSummary from(Site s) {
        return new SiteSummary(s.getId(), s.getBusinessName(), s.getCity(), s.getSlug(), s.getStatus(),
                s.getUpdatedAt());
    }
}
