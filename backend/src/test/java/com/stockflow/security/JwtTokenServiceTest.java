package com.stockflow.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.stockflow.auth.entity.Role;
import com.stockflow.auth.entity.RoleName;
import com.stockflow.auth.entity.User;
import io.jsonwebtoken.JwtException;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class JwtTokenServiceTest {

    private static final String TEST_SECRET = Base64.getEncoder().encodeToString(
            "stockflow-unit-test-hmac-sha256-secret-key-0123456789abcdef".getBytes(StandardCharsets.UTF_8)
    );
    private static final String OTHER_SECRET = Base64.getEncoder().encodeToString(
            "different-unit-test-hmac-sha256-secret-key-fedcba9876543210".getBytes(StandardCharsets.UTF_8)
    );
    private static final String ISSUER = "stockflow-api-unit-test";

    private JwtTokenService createService(String secret, String issuer, long expirationMs) {
        return new JwtTokenService(new JwtProperties(secret, issuer, expirationMs));
    }

    private User buildUser(Long id, String email, Set<Role> roles) {
        User user = new User(email, "hashed-password", "Test User", true, roles);
        ReflectionTestUtils.setField(user, "id", id);
        return user;
    }

    @Test
    void generateAndParseValidAccessToken() {
        JwtTokenService service = createService(TEST_SECRET, ISSUER, 60_000L);
        User user = buildUser(42L, "alice@stockflow.local",
                Set.of(new Role(RoleName.SALES_MANAGER, "Sales"), new Role(RoleName.ADMIN, "Admin")));

        JwtTokenService.GeneratedToken generated = service.generateAccessToken(user);
        JwtTokenService.ParsedToken parsed = service.parseAndValidate(generated.tokenValue());

        assertThat(generated.tokenValue()).isNotBlank();
        assertThat(generated.jti()).isNotBlank();
        assertThat(parsed.jti()).isEqualTo(generated.jti());
        assertThat(parsed.userId()).isEqualTo(42L);
        assertThat(parsed.email()).isEqualTo("alice@stockflow.local");
        assertThat(parsed.expiresAt()).isNotNull();
    }

    @Test
    void rejectTokenSignedWithDifferentKey() {
        JwtTokenService signer = createService(TEST_SECRET, ISSUER, 60_000L);
        JwtTokenService verifier = createService(OTHER_SECRET, ISSUER, 60_000L);
        User user = buildUser(7L, "bob@stockflow.local", Set.of(new Role(RoleName.INVENTORY_MANAGER, "Inventory")));

        String token = signer.generateAccessToken(user).tokenValue();

        assertThatThrownBy(() -> verifier.parseAndValidate(token))
                .isInstanceOf(JwtException.class);
    }

    @Test
    void rejectTokenWithUnexpectedIssuer() {
        JwtTokenService signer = createService(TEST_SECRET, "issuer-a", 60_000L);
        JwtTokenService verifier = createService(TEST_SECRET, "issuer-b", 60_000L);
        User user = buildUser(8L, "carol@stockflow.local", Set.of(new Role(RoleName.PROCUREMENT_MANAGER, "Proc")));

        String token = signer.generateAccessToken(user).tokenValue();

        assertThatThrownBy(() -> verifier.parseAndValidate(token))
                .isInstanceOf(JwtException.class);
    }

    @Test
    void rejectMalformedToken() {
        JwtTokenService service = createService(TEST_SECRET, ISSUER, 60_000L);

        assertThatThrownBy(() -> service.parseAndValidate("not.a.valid.jwt"))
                .isInstanceOf(JwtException.class);
    }

    @Test
    void rejectMissingOrShortSecretAndInvalidConfig() {
        String shortSecret = Base64.getEncoder().encodeToString("too-short-secret".getBytes(StandardCharsets.UTF_8));

        assertThatThrownBy(() -> createService("", ISSUER, 60_000L))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("JWT_SECRET");

        assertThatThrownBy(() -> createService(shortSecret, ISSUER, 60_000L))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("256 bits");

        assertThatThrownBy(() -> createService(TEST_SECRET, " ", 60_000L))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("issuer");

        assertThatThrownBy(() -> createService(TEST_SECRET, ISSUER, 0L))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("expiration");
    }

    @Test
    void toAuthorityNamesPrefixesRole() {
        List<String> authorities = JwtTokenService.toAuthorityNames(
                List.of(RoleName.ADMIN, RoleName.SALES_MANAGER)
        );
        assertThat(authorities).containsExactly("ROLE_ADMIN", "ROLE_SALES_MANAGER");
    }
}
