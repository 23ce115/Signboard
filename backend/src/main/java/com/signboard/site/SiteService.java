package com.signboard.site;

import com.signboard.common.ApiException;
import com.signboard.common.Slugs;
import com.signboard.conflict.ConflictRepository;
import com.signboard.conflict.ConflictResponse;
import com.signboard.source.*;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class SiteService {

    private final SiteRepository sites;
    private final SourceRepository sources;
    private final ConflictRepository conflicts;

    public SiteService(SiteRepository sites, SourceRepository sources, ConflictRepository conflicts) {
        this.sites = sites;
        this.sources = sources;
        this.conflicts = conflicts;
    }

    @Transactional
    public SiteResponse create(SiteRequest req) {
        List<String> links = LinkParser.parse(req.links());
        String notes = clean(req.notes());

        Site site = new Site();
        site.setBusinessName(req.businessName().trim());
        site.setCity(req.city().trim());
        site.setSlug(uniqueSlug(site.getBusinessName(), site.getCity(), null));
        site.setInputs(inputs(links, notes));
        sites.save(site);

        writeTypedSources(site, links, notes);
        return view(site);
    }

    @Transactional
    public SiteResponse update(long id, SiteRequest req) {
        Site site = find(id);
        List<String> links = LinkParser.parse(req.links());
        String notes = clean(req.notes());

        String name = req.businessName().trim();
        String city = req.city().trim();
        boolean renamed = !name.equals(site.getBusinessName()) || !city.equals(site.getCity());
        site.setBusinessName(name);
        site.setCity(city);
        // A draft's address follows its name; a published address never changes under the owner's feet.
        if (renamed && site.getStatus() == SiteStatus.draft) {
            site.setSlug(uniqueSlug(name, city, site.getId()));
        }
        site.setInputs(inputs(links, notes));
        sites.save(site);

        sources.deleteAll(sources.findBySiteIdAndTypeIn(id, List.of(SourceType.link, SourceType.note)));
        sources.flush();
        writeTypedSources(site, links, notes);
        return view(site);
    }

    @Transactional(readOnly = true)
    public SiteResponse get(long id) {
        return view(find(id));
    }

    @Transactional(readOnly = true)
    public List<SiteSummary> recent() {
        return sites.findAll(PageRequest.of(0, 50, Sort.by(Sort.Direction.DESC, "updatedAt")))
                .map(SiteSummary::from).getContent();
    }

    public Site find(long id) {
        return sites.findById(id).orElseThrow(() -> ApiException.notFound("Site " + id));
    }

    public SiteResponse view(Site site) {
        List<SourceResponse> src = sources.findBySiteIdOrderByIdAsc(site.getId()).stream()
                .map(SourceResponse::from).toList();
        List<ConflictResponse> con = conflicts.findBySiteIdOrderByIdAsc(site.getId()).stream()
                .map(ConflictResponse::from).toList();
        return new SiteResponse(site.getId(), site.getBusinessName(), site.getCity(), site.getSlug(),
                site.getStatus(), "/s/" + site.getSlug(), site.getInputs(), site.getContent(), src, con,
                site.getCreatedAt(), site.getUpdatedAt());
    }

    private void writeTypedSources(Site site, List<String> links, String notes) {
        for (String url : links) {
            Source s = new Source(site, SourceType.link);
            s.setLabel(url);
            s.setStatus(SourceStatus.pending); // read during the build (Phase 2)
            sources.save(s);
        }
        if (notes != null) {
            Source s = new Source(site, SourceType.note);
            s.setLabel("Owner notes");
            s.setText(notes);
            s.setStatus(SourceStatus.ok);
            sources.save(s);
        }
    }

    private String uniqueSlug(String name, String city, Long selfId) {
        String base = Slugs.slugify(name, city);
        String slug = base;
        for (int i = 2; ; i++) {
            if (!sites.existsBySlug(slug)) return slug;
            if (selfId != null) {
                Site existing = find(selfId);
                if (slug.equals(existing.getSlug())) return slug;
            }
            slug = base + "-" + i;
        }
    }

    private static Map<String, Object> inputs(List<String> links, String notes) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("links", links);
        m.put("notes", notes == null ? "" : notes);
        return m;
    }

    private static String clean(String s) {
        if (s == null) return null;
        String t = s.strip();
        return t.isEmpty() ? null : t;
    }
}
