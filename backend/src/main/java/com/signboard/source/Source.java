package com.signboard.source;

import com.signboard.site.Site;
import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.DynamicUpdate;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;

/** One piece of input about a business: a link, the owner's notes, or an uploaded file. */
@Entity
@DynamicUpdate
@Table(name = "sources")
public class Source {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "site_id", nullable = false)
    private Site site;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false)
    private SourceType type;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private SourceRole role;

    @Column(length = 500)
    private String label;

    @Column(length = 500)
    private String path;

    @Column(length = 500)
    private String caption;

    @Lob
    @Column(columnDefinition = "longtext")
    private String text;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false)
    private SourceStatus status = SourceStatus.pending;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private Instant createdAt;

    protected Source() {}

    public Source(Site site, SourceType type) {
        this.site = site;
        this.type = type;
    }

    public Long getId() { return id; }
    public Site getSite() { return site; }
    public SourceType getType() { return type; }
    public SourceRole getRole() { return role; }
    public void setRole(SourceRole role) { this.role = role; }
    public String getLabel() { return label; }
    public void setLabel(String label) { this.label = label; }
    public String getPath() { return path; }
    public void setPath(String path) { this.path = path; }
    public String getCaption() { return caption; }
    public void setCaption(String caption) { this.caption = caption; }
    public String getText() { return text; }
    public void setText(String text) { this.text = text; }
    public SourceStatus getStatus() { return status; }
    public void setStatus(SourceStatus status) { this.status = status; }
    public Instant getCreatedAt() { return createdAt; }
}
