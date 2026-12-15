package com.signboard.conflict;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ConflictRepository extends JpaRepository<Conflict, Long> {
    List<Conflict> findBySiteIdOrderByIdAsc(Long siteId);
    void deleteBySiteId(Long siteId);
}
