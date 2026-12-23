package com.stockflow.auth.service;

import com.stockflow.auth.entity.Role;
import com.stockflow.auth.entity.RoleName;
import com.stockflow.auth.entity.User;
import com.stockflow.auth.repository.RoleRepository;
import com.stockflow.auth.repository.UserRepository;
import com.stockflow.common.audit.AuditLogService;
import java.util.Locale;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class BootstrapAdminInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(BootstrapAdminInitializer.class);

    private final UserRepository users;
    private final RoleRepository roles;
    private final PasswordEncoder encoder;
    private final AuditLogService audit;
    private final String email;
    private final String password;
    private final String fullName;

    public BootstrapAdminInitializer(
            UserRepository users,
            RoleRepository roles,
            PasswordEncoder encoder,
            AuditLogService audit,
            @Value("${app.bootstrap-admin.email:}") String email,
            @Value("${app.bootstrap-admin.password:}") String password,
            @Value("${app.bootstrap-admin.full-name:System Administrator}") String fullName
    ) {
        this.users = users;
        this.roles = roles;
        this.encoder = encoder;
        this.audit = audit;
        this.email = email;
        this.password = password;
        this.fullName = fullName;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (isBlank(email) || isBlank(password)) {
            return;
        }
        String normalized = email.trim().toLowerCase(Locale.ROOT);
        if (users.existsByEmailIgnoreCase(normalized)) {
            return;
        }
        Role adminRole = roles.findByName(RoleName.ADMIN)
                .orElseThrow(() -> new IllegalStateException("ADMIN role not seeded"));
        User created = users.save(new User(
                normalized,
                encoder.encode(password),
                fullName.trim(),
                true,
                Set.of(adminRole)
        ));
        audit.record(created.getId(), created.getEmail(), "BOOTSTRAP_ADMIN_CREATED",
                "USER", String.valueOf(created.getId()), "Seeded via environment config");
        log.info("Provisioned bootstrap ADMIN user {}", normalized);
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
