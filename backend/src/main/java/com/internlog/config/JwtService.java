package com.internlog.config;

import com.internlog.domain.User;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Date;
import java.util.UUID;
import javax.crypto.SecretKey;
import org.springframework.stereotype.Service;

@Service
public class JwtService {
    private final AppProperties properties;
    private final SecretKey key;

    public JwtService(AppProperties properties) {
        this.properties = properties;
        this.key = Keys.hmacShaKeyFor(sha256(properties.getJwt().getSecret()));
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
        long now = System.currentTimeMillis();
        return Jwts.builder()
                .subject(user.getUserId())
                .claim("user_id", user.getUserId())
                .claim("email", user.getEmail())
                .claim("role", user.getRole())
                .claim("token_version", user.getTokenVersion())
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
        long now = System.currentTimeMillis();
        return Jwts.builder()
                .claim("purpose", "google_oauth")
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
