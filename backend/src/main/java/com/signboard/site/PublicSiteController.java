package com.signboard.site;

import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.concurrent.TimeUnit;

@RestController
public class PublicSiteController {

    private final PublicSiteService service;

    public PublicSiteController(PublicSiteService service) {
        this.service = service;
    }

    /** Public, no login: the published site at /s/{slug}. */
    @GetMapping("/api/public/{slug}")
    public ResponseEntity<PublicSiteResponse> published(@PathVariable String slug) {
        return ResponseEntity.ok().cacheControl(CacheControl.maxAge(60, TimeUnit.SECONDS).cachePublic())
                .body(service.published(slug));
    }

    /** The owner's preview of the same page, for drafts too. */
    @GetMapping("/api/sites/{id}/preview")
    public PublicSiteResponse preview(@PathVariable long id) {
        return service.preview(id);
    }

    @PostMapping("/api/sites/{id}/publish")
    public SiteResponse publish(@PathVariable long id) {
        return service.setPublished(id, true);
    }

    @PostMapping("/api/sites/{id}/unpublish")
    public SiteResponse unpublish(@PathVariable long id) {
        return service.setPublished(id, false);
    }
}
