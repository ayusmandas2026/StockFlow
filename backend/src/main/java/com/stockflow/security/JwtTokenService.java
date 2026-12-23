package com.stockflow.security;

import com.stockflow.auth.entity.RoleName;
import com.stockflow.auth.entity.User;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.UUID;
import javax.crypto.SecretKey;
import org.springframework.stereotype.Service;

@Service
public class JwtTokenService {

    private static final int MIN_KEY_BYTES = 32;

    private final SecretKey signingKey;
    private final String issuer;
    private final long accessTokenExpirationMs;

    public JwtTokenService(JwtProperties properties) {
        if (properties.secret() == null || properties.secret().isBlank()) {
            throw new IllegalStateException("JWT_SECRET must be configured via environment variable");
        }
        byte[] keyBytes = Decoders.BASE64.decode(properties.secret());
        if (keyBytes.length < MIN_KEY_BYTES) {
            throw new IllegalStateException("JWT_SECRET must decode to at least 256 bits (32 bytes)");
        }
        if (properties.issuer() == null || properties.issuer().isBlank()) {
            throw new IllegalStateException("JWT issuer must be configured");
        }
        if (properties.accessTokenExpirationMs() <= 0) {
            throw new IllegalStateException("JWT access token expiration must be positive");
        }
        this.signingKey = Keys.hmacShaKeyFor(keyBytes);
        this.issuer = properties.issuer();
        this.accessTokenExpirationMs = properties.accessTokenExpirationMs();
    }

    public GeneratedToken generateAccessToken(User user) {
        Instant now = Instant.now();
        Instant expiresAt = now.plusMillis(accessTokenExpirationMs);
        String jti = UUID.randomUUID().toString();
        List<String> roles = user.getRoles().stream()
                .map(role -> role.getName().name())
                .sorted()
                .toList();

        String token = Jwts.builder()
                .id(jti)
                .issuer(issuer)
                .subject(user.getEmail())
                .claim("uid", user.getId())
                .claim("roles", roles)
                .issuedAt(Date.from(now))
                .expiration(Date.from(expiresAt))
                .signWith(signingKey, Jwts.SIG.HS256)
                .compact();

        return new GeneratedToken(token, jti, expiresAt);
    }

    public ParsedToken parseAndValidate(String token) {
        Claims claims = Jwts.parser()
                .verifyWith(signingKey)
                .requireIssuer(issuer)
                .build()
                .parseSignedClaims(token)
                .getPayload();

        String jti = claims.getId();
        String subject = claims.getSubject();
        Date expiration = claims.getExpiration();
        if (jti == null || jti.isBlank() || subject == null || subject.isBlank() || expiration == null) {
            throw new JwtException("JWT is missing required claims");
        }

        Number uidClaim = claims.get("uid", Number.class);
        Long userId = uidClaim != null ? uidClaim.longValue() : null;
        return new ParsedToken(jti, userId, subject, expiration.toInstant());
    }

    public long getAccessTokenExpirationMs() {
        return accessTokenExpirationMs;
    }

    public record GeneratedToken(String tokenValue, String jti, Instant expiresAt) {
    }

    public record ParsedToken(String jti, Long userId, String email, Instant expiresAt) {
    }

    public static List<String> toAuthorityNames(List<RoleName> roles) {
        return roles.stream().map(role -> "ROLE_" + role.name()).toList();
    }
}
