package com.ims.audit;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Set;

public interface AuditEntryRepository extends JpaRepository<AuditEntry, Long> {
    List<AuditEntry> findAllByOrderByOccurredAtDesc();
    boolean existsByEntityTypeIgnoreCaseAndEntityId(String entityType, String entityId);
    boolean existsByActor(String actor);

    @Query("SELECT DISTINCT a.entityId FROM AuditEntry a WHERE UPPER(a.entityType) = UPPER(:entityType) AND a.entityId IS NOT NULL")
    Set<String> findDistinctEntityIdsByEntityType(@Param("entityType") String entityType);

    @Query("SELECT DISTINCT a.actor FROM AuditEntry a WHERE a.actor IS NOT NULL")
    Set<String> findDistinctActors();
}
