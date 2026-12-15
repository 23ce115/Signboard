package com.signboard.site;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/sites")
public class SiteController {

    private final SiteService service;

    public SiteController(SiteService service) {
        this.service = service;
    }

    @GetMapping
    public List<SiteSummary> list() {
        return service.recent();
    }

    @PostMapping
    public ResponseEntity<SiteResponse> create(@Valid @RequestBody SiteRequest req) {
        SiteResponse site = service.create(req);
        return ResponseEntity.created(URI.create("/api/sites/" + site.id())).body(site);
    }

    @GetMapping("/{id}")
    public SiteResponse get(@PathVariable long id) {
        return service.get(id);
    }

    @PutMapping("/{id}")
    @ResponseStatus(HttpStatus.OK)
    public SiteResponse update(@PathVariable long id, @Valid @RequestBody SiteRequest req) {
        return service.update(id, req);
    }
}
