package com.signboard.conflict;

import java.util.List;
import java.util.Map;

public record ConflictResponse(Long id, String field, List<Map<String, Object>> options, String resolvedValue) {
    public static ConflictResponse from(Conflict c) {
        return new ConflictResponse(c.getId(), c.getField(), c.getOptions(), c.getResolvedValue());
    }
}
