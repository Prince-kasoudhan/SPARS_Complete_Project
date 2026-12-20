package com.spars.service;

import com.spars.entity.AuditLog;
import com.spars.repository.AuditLogRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuditLogService {

    private final AuditLogRepository auditLogRepo;

    public AuditLogService(AuditLogRepository auditLogRepo) {
        this.auditLogRepo = auditLogRepo;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordAction(String action, String performedBy, String targetEntity, String details) {
        try {
            AuditLog log = new AuditLog(action, performedBy, targetEntity, details);
            auditLogRepo.save(log);
        } catch (Exception ignored) {
            // Audit logging should not crash the primary operational flow
        }
    }

    public void log(String action, String performedBy, String targetEntity, String details) {
        recordAction(action, performedBy, targetEntity, details);
    }

    @Transactional(readOnly = true)
    public Page<AuditLog> getAuditLogs(Pageable pageable) {
        return auditLogRepo.findAllByOrderByTimestampDesc(pageable);
    }
}
