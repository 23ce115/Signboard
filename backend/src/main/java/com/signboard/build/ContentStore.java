package com.signboard.build;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.signboard.common.ApiException;
import com.signboard.site.Site;
import com.signboard.site.SiteRepository;
import com.signboard.source.Source;
import com.signboard.source.SourceRepository;
import com.signboard.source.SourceStatus;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/** Small transactional helpers the background build uses to read and update a site step by step. */
@Component
public class ContentStore {

    private final SiteRepository sites;
    private final SourceRepository sources;
    private final TransactionTemplate tx;
    private final ObjectMapper mapper;

    public ContentStore(SiteRepository sites, SourceRepository sources, TransactionTemplate tx, ObjectMapper mapper) {
        this.sites = sites;
        this.sources = sources;
        this.tx = tx;
        this.mapper = mapper;
    }

    public Site site(long id) {
        return sites.findById(id).orElseThrow(() -> ApiException.notFound("Site " + id));
    }

    public List<Source> sources(long siteId) {
        return sources.findBySiteIdOrderByIdAsc(siteId);
    }

    /** A deep copy of the site's content (never null). */
    public Map<String, Object> content(long siteId) {
        return copy(site(siteId).getContent());
    }

    /** Load, change and save the content JSON in one transaction. */
    public void update(long siteId, Consumer<Map<String, Object>> change) {
        tx.executeWithoutResult(status -> {
            Site site = site(siteId);
            Map<String, Object> content = copy(site.getContent());
            change.accept(content);
            site.setContent(content);
            sites.save(site);
        });
    }

    /** Saves what was read from a source. Ignores sources the owner deleted meanwhile. */
    public void saveSource(long sourceId, SourceStatus status, String text) {
        tx.executeWithoutResult(s -> sources.findById(sourceId).ifPresent(src -> {
            src.setStatus(status);
            if (text != null) src.setText(text);
            sources.save(src);
        }));
    }

    public Map<String, Object> copy(Map<String, Object> content) {
        if (content == null) return new LinkedHashMap<>();
        try {
            return mapper.readValue(mapper.writeValueAsBytes(content), new TypeReference<LinkedHashMap<String, Object>>() {});
        } catch (Exception e) {
            throw new IllegalStateException("Could not copy site content", e);
        }
    }

    public <T> T convert(Object value, TypeReference<T> type) {
        return mapper.convertValue(value, type);
    }

    public Object toPlain(Object value) {
        return mapper.convertValue(value, Object.class);
    }
}
