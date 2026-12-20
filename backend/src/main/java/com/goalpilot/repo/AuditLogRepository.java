package com.goalpilot.repo;

import com.goalpilot.domain.AuditLog;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AuditLogRepository extends JpaRepository<AuditLog, java.util.UUID> {
    List<AuditLog> findTop200ByOrderByCreatedAtDesc();
}
