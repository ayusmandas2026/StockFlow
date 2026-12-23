package com.stockflow.auth.service;

import com.stockflow.auth.dto.AuthTokenResponse;
import com.stockflow.auth.dto.LoginRequest;
import com.stockflow.auth.dto.RegisterRequest;
import com.stockflow.auth.dto.UserResponse;
import com.stockflow.auth.entity.RevokedToken;
import com.stockflow.auth.entity.Role;
import com.stockflow.auth.entity.RoleName;
import com.stockflow.auth.entity.User;
import com.stockflow.auth.mapper.UserMapper;
import com.stockflow.auth.repository.RevokedTokenRepository;
import com.stockflow.auth.repository.RoleRepository;
import com.stockflow.auth.repository.UserRepository;
import com.stockflow.common.audit.AuditLogService;
import com.stockflow.common.exception.ConflictException;
import com.stockflow.common.exception.ForbiddenException;
import com.stockflow.common.exception.ResourceNotFoundException;
import com.stockflow.common.exception.UnauthorizedException;
import com.stockflow.security.JwtTokenService;
import com.stockflow.security.UserPrincipal;
import java.util.Locale;
import java.util.Set;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private static final RoleName DEFAULT_ROLE = RoleName.SALES_MANAGER;

    private final UserRepository users;
    private final RoleRepository roles;
    private final RevokedTokenRepository revokedTokens;
    private final PasswordEncoder encoder;
    private final JwtTokenService tokenService;
    private final UserMapper mapper;
    private final AuditLogService audit;

    public AuthService(
            UserRepository users,
            RoleRepository roles,
            RevokedTokenRepository revokedTokens,
            PasswordEncoder encoder,
            JwtTokenService tokenService,
            UserMapper mapper,
            AuditLogService audit
    ) {
        this.users = users;
        this.roles = roles;
        this.revokedTokens = revokedTokens;
        this.encoder = encoder;
        this.tokenService = tokenService;
        this.mapper = mapper;
        this.audit = audit;
    }

    @Transactional
    public UserResponse register(RegisterRequest req) {
        String email = normalize(req.email());
        if (users.existsByEmailIgnoreCase(email)) {
            throw new ConflictException("Email is already registered");
        }
        Role baseRole = roles.findByName(DEFAULT_ROLE)
                .orElseThrow(() -> new ResourceNotFoundException("Role", DEFAULT_ROLE));

        User created = users.save(new User(
                email,
                encoder.encode(req.password()),
                req.fullName().trim(),
                true,
                Set.of(baseRole)
        ));
        audit.record(created.getId(), created.getEmail(), "AUTH_REGISTER",
                "USER", String.valueOf(created.getId()), "Default role: " + DEFAULT_ROLE);
        return mapper.toResponse(created);
    }

    public AuthTokenResponse login(LoginRequest req) {
        String email = normalize(req.email());
        User account = users.findByEmailIgnoreCase(email).orElse(null);
        if (account == null || !encoder.matches(req.password(), account.getPasswordHash())) {
            Long uid = account != null ? account.getId() : null;
            audit.record(uid, email, "AUTH_LOGIN_FAILURE",
                    "USER", uid != null ? String.valueOf(uid) : null, "Invalid credentials");
            throw new UnauthorizedException("Invalid email or password");
        }
        if (!account.isEnabled()) {
            audit.record(account.getId(), account.getEmail(), "AUTH_LOGIN_DISABLED",
                    "USER", String.valueOf(account.getId()), "Account deactivated");
            throw new ForbiddenException("Account is deactivated");
        }
        JwtTokenService.GeneratedToken jwt = tokenService.generateAccessToken(account);
        audit.record(account.getId(), account.getEmail(), "AUTH_LOGIN_SUCCESS",
                "USER", String.valueOf(account.getId()), "Issued jti=" + jwt.jti());
        return new AuthTokenResponse(jwt.tokenValue(), "Bearer", jwt.expiresAt(), mapper.toResponse(account));
    }

    @Transactional
    public void logout(UserPrincipal principal, JwtTokenService.ParsedToken parsed) {
        if (parsed != null && !revokedTokens.existsByJti(parsed.jti())) {
            revokedTokens.save(new RevokedToken(parsed.jti(), principal.getId(), parsed.expiresAt()));
        }
        audit.record(principal.getId(), principal.getEmail(), "AUTH_LOGOUT",
                "USER", String.valueOf(principal.getId()),
                parsed != null ? "Revoked jti=" + parsed.jti() : "Session ended");
    }

    @Transactional(readOnly = true)
    public UserResponse currentProfile(Long userId) {
        User account = users.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User", userId));
        return mapper.toResponse(account);
    }

    private String normalize(String raw) {
        return raw.trim().toLowerCase(Locale.ROOT);
    }
}
