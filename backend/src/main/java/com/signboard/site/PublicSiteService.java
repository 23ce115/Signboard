package com.signboard.site;

import com.signboard.common.ApiException;
import com.signboard.design.DesignValidator;
import com.signboard.source.Source;
import com.signboard.source.SourceRepository;
import com.signboard.source.SourceRole;
import com.signboard.source.SourceType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Builds the public view of a site, and publishes or unpublishes it. */
@Service
public class PublicSiteService {

    private static final List<String> PUBLIC_KEYS = List.of("copy", "facts", "menu", "design", "businessType");

    private final SiteRepository sites;
    private final SourceRepository sources;
    private final SiteService siteService;

    public PublicSiteService(SiteRepository sites, SourceRepository sources, SiteService siteService) {
        this.sites = sites;
        this.sources = sources;
        this.siteService = siteService;
    }

    /** A published site by its address. Drafts are not found, so unpublished work never leaks. */
    @Transactional(readOnly = true)
    public PublicSiteResponse published(String slug) {
        Site site = sites.findBySlugAndStatus(slug, SiteStatus.published)
                .orElseThrow(() -> ApiException.notFound("This site is not published"));
        return view(site);
    }

    /** The owner's preview: the same page, whatever the status. */
    @Transactional(readOnly = true)
    public PublicSiteResponse preview(long id) {
        Site site = siteService.find(id);
        if (!isBuilt(site)) throw ApiException.badRequest("Build the site first. The preview shows the finished page.");
        return view(site);
    }

    @Transactional
    public SiteResponse setPublished(long id, boolean publish) {
        Site site = siteService.find(id);
        if (publish && !isBuilt(site)) throw ApiException.badRequest("Build the site before publishing it.");
        site.setStatus(publish ? SiteStatus.published : SiteStatus.draft);
        sites.save(site);
        return siteService.view(site);
    }

    static boolean isBuilt(Site site) {
        Map<String, Object> c = site.getContent();
        return c != null && c.get("copy") instanceof Map<?, ?>;
    }

    private PublicSiteResponse view(Site site) {
        List<Source> files = sources.findBySiteIdOrderByIdAsc(site.getId()).stream()
                .filter(s -> s.getType() == SourceType.file && s.getPath() != null
                        && (s.getRole() == SourceRole.gallery || s.getRole() == SourceRole.team)
                        && s.getPath().matches("(?i).+\\.(jpe?g|png|webp)$"))
                .toList();
        List<PublicSiteResponse.Photo> photos = files.stream()
                .map(s -> new PublicSiteResponse.Photo(s.getId(), s.getRole().name(), "/files/" + s.getPath(), s.getCaption()))
                .toList();

        Map<String, Object> content = new LinkedHashMap<>();
        Map<String, Object> all = site.getContent() == null ? Map.of() : site.getContent();
        for (String k : PUBLIC_KEYS) if (all.containsKey(k)) content.put(k, all.get(k));
        // Sites built before designs existed (or whose design was lost) still render, with a design chosen by code.
        if (!(content.get("design") instanceof Map<?, ?>)) {
            content.put("design", DesignValidator.validate(null, new DesignValidator.Context(
                    String.valueOf(all.getOrDefault("businessType", "")),
                    files.stream().filter(s -> s.getRole() == SourceRole.gallery).map(Source::getId).toList(),
                    files.stream().filter(s -> s.getRole() == SourceRole.team).map(Source::getId).toList())));
        }
        return new PublicSiteResponse(site.getBusinessName(), site.getCity(), site.getSlug(), site.getStatus(), content, photos);
    }
}
