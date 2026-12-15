package com.signboard.site;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

public interface SiteRepository extends JpaRepository<Site, Long> {
    boolean existsBySlug(String slug);
    Optional<Site> findBySlugAndStatus(String slug, SiteStatus status);

    /** Builds that were running when the server stopped can never finish; mark them failed on startup. */
    @Modifying
    @Transactional
    @Query(value = "UPDATE sites SET content = JSON_SET(content, '$.build.state', 'failed', '$.build.error', ?1) "
            + "WHERE JSON_UNQUOTE(JSON_EXTRACT(content, '$.build.state')) = 'running'", nativeQuery = true)
    int failRunningBuilds(String message);
}
