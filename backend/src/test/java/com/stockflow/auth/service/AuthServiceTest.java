package com.stockflow.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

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
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository users;

    @Mock
    private RoleRepository roles;

    @Mock
    private RevokedTokenRepository revokedTokens;

    @Mock
    private PasswordEncoder encoder;

    @Mock
    private JwtTokenService tokenService;

    @Mock
    private AuditLogService audit;

    private AuthService authService;

    @BeforeEach
    void setUp() {
        authService = new AuthService(users, roles, revokedTokens, encoder, tokenService, new UserMapper(), audit);
    }

    private User buildUser(Long id, String email, boolean enabled) {
        Role salesRole = new Role(RoleName.SALES_MANAGER, "Sales");
        User user = new User(email, "encoded-hash", "Alice Smith", enabled, Set.of(salesRole));
        ReflectionTestUtils.setField(user, "id", id);
        return user;
    }

    @Test
    void registerNormalizesEmailAssignsDefaultRoleAndAudits() {
        Role salesRole = new Role(RoleName.SALES_MANAGER, "Sales");
        when(users.existsByEmailIgnoreCase("alice@stockflow.local")).thenReturn(false);
        when(roles.findByName(RoleName.SALES_MANAGER)).thenReturn(Optional.of(salesRole));
        when(encoder.encode("StrongPass123!")).thenReturn("encoded-hash");
        when(users.save(any(User.class))).thenAnswer(invocation -> {
            User saved = invocation.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 10L);
            return saved;
        });

        UserResponse response = authService.register(
                new RegisterRequest("  Alice Smith  ", "  ALICE@StockFlow.LOCAL ", "StrongPass123!")
        );

        assertThat(response.id()).isEqualTo(10L);
        assertThat(response.email()).isEqualTo("alice@stockflow.local");
        assertThat(response.fullName()).isEqualTo("Alice Smith");
        assertThat(response.enabled()).isTrue();
        assertThat(response.roles()).containsExactly("SALES_MANAGER");
        verify(audit).record(eq(10L), eq("alice@stockflow.local"), eq("AUTH_REGISTER"),
                eq("USER"), eq("10"), any(String.class));
    }

    @Test
    void registerRejectsDuplicateEmail() {
        when(users.existsByEmailIgnoreCase("alice@stockflow.local")).thenReturn(true);

        assertThatThrownBy(() -> authService.register(
                new RegisterRequest("Alice Smith", "alice@stockflow.local", "StrongPass123!")
        )).isInstanceOf(ConflictException.class);

        verify(users, never()).save(any(User.class));
    }

    @Test
    void loginReturnsBearerTokenForValidActiveUser() {
        User user = buildUser(11L, "alice@stockflow.local", true);
        Instant expiresAt = Instant.now().plusSeconds(900);
        when(users.findByEmailIgnoreCase("alice@stockflow.local")).thenReturn(Optional.of(user));
        when(encoder.matches("StrongPass123!", "encoded-hash")).thenReturn(true);
        when(tokenService.generateAccessToken(user))
                .thenReturn(new JwtTokenService.GeneratedToken("jwt-token", "jti-123", expiresAt));

        AuthTokenResponse response = authService.login(new LoginRequest("Alice@StockFlow.Local", "StrongPass123!"));

        assertThat(response.accessToken()).isEqualTo("jwt-token");
        assertThat(response.tokenType()).isEqualTo("Bearer");
        assertThat(response.expiresAt()).isEqualTo(expiresAt);
        assertThat(response.user().email()).isEqualTo("alice@stockflow.local");
        verify(audit).record(eq(11L), eq("alice@stockflow.local"), eq("AUTH_LOGIN_SUCCESS"),
                eq("USER"), eq("11"), eq("Issued jti=jti-123"));
    }

    @Test
    void loginRejectsInvalidCredentialsAndAuditsFailure() {
        User user = buildUser(12L, "alice@stockflow.local", true);
        when(users.findByEmailIgnoreCase("alice@stockflow.local")).thenReturn(Optional.of(user));
        when(encoder.matches("WrongPass!", "encoded-hash")).thenReturn(false);

        assertThatThrownBy(() -> authService.login(new LoginRequest("alice@stockflow.local", "WrongPass!")))
                .isInstanceOf(UnauthorizedException.class);

        verify(audit).record(eq(12L), eq("alice@stockflow.local"), eq("AUTH_LOGIN_FAILURE"),
                eq("USER"), eq("12"), eq("Invalid credentials"));
    }

    @Test
    void loginRejectsDisabledAccount() {
        User disabled = buildUser(13L, "disabled@stockflow.local", false);
        when(users.findByEmailIgnoreCase("disabled@stockflow.local")).thenReturn(Optional.of(disabled));
        when(encoder.matches("StrongPass123!", "encoded-hash")).thenReturn(true);

        assertThatThrownBy(() -> authService.login(new LoginRequest("disabled@stockflow.local", "StrongPass123!")))
                .isInstanceOf(ForbiddenException.class);

        verify(audit).record(eq(13L), eq("disabled@stockflow.local"), eq("AUTH_LOGIN_DISABLED"),
                eq("USER"), eq("13"), eq("Account deactivated"));
    }

    @Test
    void logoutRevokesUnseenTokenJti() {
        UserPrincipal principal = new UserPrincipal(
                14L, "alice@stockflow.local", "encoded-hash", "Alice Smith", true, List.of()
        );
        Instant expiresAt = Instant.now().plusSeconds(600);
        JwtTokenService.ParsedToken parsed = new JwtTokenService.ParsedToken(
                "jti-revoke-1", 14L, "alice@stockflow.local", expiresAt
        );
        when(revokedTokens.existsByJti("jti-revoke-1")).thenReturn(false);

        authService.logout(principal, parsed);

        ArgumentCaptor<RevokedToken> captor = ArgumentCaptor.forClass(RevokedToken.class);
        verify(revokedTokens).save(captor.capture());
        assertThat(captor.getValue().getJti()).isEqualTo("jti-revoke-1");
        assertThat(captor.getValue().getUserId()).isEqualTo(14L);
        assertThat(captor.getValue().getExpiresAt()).isEqualTo(expiresAt);
        verify(audit).record(eq(14L), eq("alice@stockflow.local"), eq("AUTH_LOGOUT"),
                eq("USER"), eq("14"), eq("Revoked jti=jti-revoke-1"));
    }

    @Test
    void currentProfileThrowsWhenMissing() {
        when(users.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.currentProfile(999L))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
