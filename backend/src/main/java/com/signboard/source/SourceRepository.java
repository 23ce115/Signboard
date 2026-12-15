package com.signboard.source;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface SourceRepository extends JpaRepository<Source, Long> {
    List<Source> findBySiteIdOrderByIdAsc(Long siteId);
    Optional<Source> findByIdAndSiteId(Long id, Long siteId);
    List<Source> findBySiteIdAndTypeIn(Long siteId, Collection<SourceType> types);
    long countBySiteIdAndType(Long siteId, SourceType type);
}
