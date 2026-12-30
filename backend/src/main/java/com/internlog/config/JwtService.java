package com.internlog.config;

import com.internlog.domain.User;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Date;
import java.util.HexFormat;
import java.util.UUID;
import javax.crypto.SecretKey;
import org.springframework.stereotype.Service;

@Service
public class JwtService {
    // Deny the former insecure default without retaining its plaintext.
    private static final byte[] LEGACY_INSECURE_SECRET_HASH = HexFormat.of().parseHex(
            "fbde8f3b3991d7a187595cab4de8a3e81d0dcb0452b562d36d1c69cb79d0b345");
    private final AppProperties properties;
    private final SecretKey key;

    public JwtService(AppProperties properties) {
        this.properties = properties;
        String secret = properties.getJwt().getSecret();
        if (secret == null || secret.length() < 32
                || MessageDigest.isEqual(sha256(secret), LEGACY_INSECURE_SECRET_HASH)
                || secret.chars().distinct().count() < 12) {
            throw new IllegalStateException("JWT_SECRET must be a strong, unique secret of at least 32 characters.");
        }
        this.key = Keys.hmacShaKeyFor(sha256(secret));
    }

    private static byte[] sha256(String value) {
        try {
            return MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8));
        } catch (Exception error) {
            throw new IllegalStateException("Unable to derive JWT key", error);
        }
    }

    public String generate(User user) {
        return generate(user, "password", System.currentTimeMillis());
    }

    public String generate(User user, String method, long authenticatedAt) {
        long now = System.currentTimeMillis();
        return Jwts.builder()
                .subject(user.getUserId())
                .claim("user_id", user.getUserId())
                .claim("email", user.getEmail())
                .claim("role", user.getRole())
                .claim("token_version", user.getTokenVersion())
                .claim("verified", Boolean.TRUE.equals(user.getEmailVerified()))
                .claim("auth_method", method)
                .claim("auth_time", authenticatedAt)
                .id(UUID.randomUUID().toString())
                .issuedAt(new Date(now))
                .expiration(new Date(now + properties.getJwt().getExpiresHours() * 3_600_000L))
                .signWith(key)
                .compact();
    }

    public Claims parse(String token) {
        return Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload();
    }

    public long expiresAtEpoch(String token) {
        return parse(token).getExpiration().getTime();
    }

    public String createState() {
        return createState(null);
    }

    public String createState(String userId) {
        long now = System.currentTimeMillis();
        return Jwts.builder()
                .claim("purpose", userId == null ? "google_oauth" : "google_link")
                .claim("link_user", userId)
                .id(UUID.randomUUID().toString())
                .issuedAt(new Date(now))
                .expiration(new Date(now + 600_000L))
                .signWith(key)
                .compact();
    }

    public void verifyState(String state) {
        Claims claims = parse(state);
        if (!"google_oauth".equals(claims.get("purpose", String.class))) {
            throw new IllegalArgumentException("Unexpected state purpose");
        }
    }
}
