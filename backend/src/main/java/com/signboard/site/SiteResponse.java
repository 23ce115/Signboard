package com.signboard.site;

import com.signboard.conflict.ConflictResponse;
import com.signboard.source.SourceResponse;

import java.time.Instant;
import java.util.List;
import java.util.Map;

public record SiteResponse(
        Long id,
        String businessName,
        String city,
        String slug,
        SiteStatus status,
        String publicPath,
        Map<String, Object> inputs,
        Map<String, Object> content,
        List<SourceResponse> sources,
        List<ConflictResponse> conflicts,
        Instant createdAt,
        Instant updatedAt
) {}
