package com.gien.monitor.system.auth;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.List;

@Service
public class JwtService {

    private final SecretKey key;
    private final long accessTtlSeconds;
    private final long refreshTtlSeconds;
    private final String issuer;

    public JwtService(@Value("${monitor.auth.jwt-secret}") String secret,
                      @Value("${monitor.auth.access-ttl-seconds:7200}") long accessTtlSeconds,
                      @Value("${monitor.auth.refresh-ttl-seconds:604800}") long refreshTtlSeconds,
                      @Value("${monitor.auth.issuer:monitor-platform}") String issuer) {
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.accessTtlSeconds = accessTtlSeconds;
        this.refreshTtlSeconds = refreshTtlSeconds;
        this.issuer = issuer;
    }

    public String createAccessToken(LoginUser user) {
        return build(user, accessTtlSeconds, "access");
    }

    public String createRefreshToken(LoginUser user) {
        return build(user, refreshTtlSeconds, "refresh");
    }

    public long accessTtlSeconds() {
        return accessTtlSeconds;
    }

    public long refreshTtlSeconds() {
        return refreshTtlSeconds;
    }

    private String build(LoginUser user, long ttlSeconds, String type) {
        long now = System.currentTimeMillis();
        return Jwts.builder()
                .issuer(issuer)
                .subject(String.valueOf(user.userId()))
                .claim("username", user.username())
                .claim("realName", user.realName())
                .claim("roles", user.roles())
                .claim("permissions", user.permissions())
                .claim("type", type)
                .issuedAt(new Date(now))
                .expiration(new Date(now + ttlSeconds * 1000))
                .signWith(key)
                .compact();
    }

    public Claims parse(String token) {
        return Jwts.parser().verifyWith(key).requireIssuer(issuer).build()
                .parseSignedClaims(token).getPayload();
    }

    @SuppressWarnings("unchecked")
    public LoginUser toLoginUser(Claims claims) {
        List<String> roles = claims.get("roles", List.class);
        List<String> permissions = claims.get("permissions", List.class);
        return new LoginUser(Long.valueOf(claims.getSubject()), claims.get("username", String.class),
                claims.get("realName", String.class), roles == null ? List.of() : roles,
                permissions == null ? List.of() : permissions);
    }
}