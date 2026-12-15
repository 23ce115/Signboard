package com.signboard.conflict;

import com.signboard.site.Site;
import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * A fact the sources disagree on (or two businesses with the same name).
 * options: [{ "value": "...", "sources": ["label", ...] }]. Filled from Phase 2.
 */
@Entity
@Table(name = "conflicts")
public class Conflict {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "site_id", nullable = false)
    private Site site;

    @Column(nullable = false, length = 100)
    private String field;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false, columnDefinition = "json")
    private List<Map<String, Object>> options;

    @Column(name = "resolved_value", columnDefinition = "text")
    private String resolvedValue;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private Instant createdAt;

    protected Conflict() {}

    public Conflict(Site site, String field, List<Map<String, Object>> options) {
        this.site = site;
        this.field = field;
        this.options = options;
    }

    public Long getId() { return id; }
    public Site getSite() { return site; }
    public String getField() { return field; }
    public List<Map<String, Object>> getOptions() { return options; }
    public String getResolvedValue() { return resolvedValue; }
    public void setResolvedValue(String resolvedValue) { this.resolvedValue = resolvedValue; }
    public Instant getCreatedAt() { return createdAt; }
}
