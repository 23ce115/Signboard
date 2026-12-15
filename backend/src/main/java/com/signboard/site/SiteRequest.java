package com.signboard.site;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Body for POST and PUT /api/sites.
 * links: one URL per line, exactly as the owner typed them.
 */
public record SiteRequest(
        @NotBlank(message = "Business name is required.")
        @Size(max = 200, message = "Business name must be at most 200 characters.")
        String businessName,

        @NotBlank(message = "City is required.")
        @Size(max = 120, message = "City must be at most 120 characters.")
        String city,

        @Size(max = 5000, message = "Links must be at most 5000 characters.")
        String links,

        @Size(max = 20000, message = "Notes must be at most 20000 characters.")
        String notes
) {}
