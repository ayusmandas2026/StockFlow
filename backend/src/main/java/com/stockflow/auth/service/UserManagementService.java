package com.stockflow.auth.service;

import com.stockflow.auth.dto.CreateUserRequest;
import com.stockflow.auth.dto.UpdateUserRolesRequest;
import com.stockflow.auth.dto.UpdateUserStatusRequest;
import com.stockflow.auth.dto.UserResponse;
import com.stockflow.auth.entity.Role;
import com.stockflow.auth.entity.RoleName;
import com.stockflow.auth.entity.User;
import com.stockflow.auth.mapper.UserMapper;
import com.stockflow.auth.repository.RoleRepository;
import com.stockflow.auth.repository.UserRepository;
import com.stockflow.common.audit.AuditLogService;
import com.stockflow.common.exception.BusinessRuleException;
import com.stockflow.common.exception.ConflictException;
import com.stockflow.common.exception.ResourceNotFoundException;
import com.stockflow.security.UserPrincipal;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserManagementService {

    private final UserRepository users;
    private final RoleRepository roles;
    private final PasswordEncoder encoder;
    private final UserMapper mapper;
    private final AuditLogService audit;

    public UserManagementService(
            UserRepository users,
            RoleRepository roles,
            PasswordEncoder encoder,
            UserMapper mapper,
            AuditLogService audit
    ) {
        this.users = users;
        this.roles = roles;
        this.encoder = encoder;
        this.mapper = mapper;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public Page<UserResponse> listUsers(Pageable pageable) {
        return users.findAll(pageable).map(mapper::toResponse);
    }

    @Transactional(readOnly = true)
    public UserResponse getById(Long id) {
        return mapper.toResponse(loadAccount(id));
    }

    @Transactional
    public UserResponse createUser(CreateUserRequest cmd, UserPrincipal actor) {
        String normalized = cmd.email().trim().toLowerCase(Locale.ROOT);
        if (users.existsByEmailIgnoreCase(normalized)) {
            throw new ConflictException("Email is already registered");
        }
        Set<Role> assigned = lookupRoles(cmd.roles());
        User entity = new User(normalized, encoder.encode(cmd.password()),
                cmd.fullName().trim(), cmd.enabled(), assigned);
        User stored = users.save(entity);
        audit.record(actor.getId(), actor.getEmail(), "USER_CREATED_BY_ADMIN",
                "USER", String.valueOf(stored.getId()), "assigned=" + cmd.roles());
        return mapper.toResponse(stored);
    }

    @Transactional
    public UserResponse updateStatus(Long id, UpdateUserStatusRequest cmd, UserPrincipal actor) {
        if (actor.getId().equals(id) && Boolean.FALSE.equals(cmd.enabled())) {
            throw new BusinessRuleException("Administrators cannot deactivate their own account");
        }
        User account = loadAccount(id);
        account.setEnabled(cmd.enabled());
        User updated = users.save(account);
        audit.record(actor.getId(), actor.getEmail(), "USER_STATUS_UPDATED",
                "USER", String.valueOf(updated.getId()), "enabled=" + cmd.enabled());
        return mapper.toResponse(updated);
    }

    @Transactional
    public UserResponse updateRoles(Long id, UpdateUserRolesRequest cmd, UserPrincipal actor) {
        User account = loadAccount(id);
        account.replaceRoles(lookupRoles(cmd.roles()));
        User updated = users.save(account);
        audit.record(actor.getId(), actor.getEmail(), "USER_ROLES_UPDATED",
                "USER", String.valueOf(updated.getId()), "roles=" + cmd.roles());
        return mapper.toResponse(updated);
    }

    private User loadAccount(Long id) {
        return users.findById(id).orElseThrow(() -> new ResourceNotFoundException("User", id));
    }

    private Set<Role> lookupRoles(Set<RoleName> requested) {
        EnumSet<RoleName> copy = EnumSet.copyOf(requested);
        return copy.stream()
                .map(name -> roles.findByName(name)
                        .orElseThrow(() -> new ResourceNotFoundException("Role", name)))
                .collect(Collectors.toSet());
    }
}
