package com.stockflow;

import static org.assertj.core.api.Assertions.assertThat;

import com.stockflow.common.audit.AuditLog;
import com.stockflow.common.audit.AuditLogRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@ActiveProfiles("test")
class StockFlowApplicationTests {

    @Autowired
    private AuditLogRepository auditLogRepository;

    @Test
    void contextLoadsAndValidatesFoundationSchema() {
        assertThat(auditLogRepository).isNotNull();
    }

    @Test
    @Transactional
    void persistsAndReadsAuditLogRecord() {
        AuditLog logEntry = new AuditLog(
                1L,
                "system@stockflow.local",
                "SYSTEM_BOOT",
                "APPLICATION",
                "stockflow-backend",
                "Phase 1 foundation schema verification"
        );

        AuditLog saved = auditLogRepository.saveAndFlush(logEntry);

        assertThat(saved.getId()).isNotNull();
        assertThat(saved.getCreatedAt()).isNotNull();
        assertThat(saved.getAction()).isEqualTo("SYSTEM_BOOT");
    }
}
