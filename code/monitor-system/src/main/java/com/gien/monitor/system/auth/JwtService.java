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
import java.util.UUID;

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

    public String createAccessToken(LoginUser user, String jti, int tokenVersion) {
        return build(user, accessTtlSeconds, "access", jti, tokenVersion);
    }

    public String createRefreshToken(LoginUser user, int tokenVersion) {
        return build(user, refreshTtlSeconds, "refresh", UUID.randomUUID().toString(), tokenVersion);
    }

    public long accessTtlSeconds() {
        return accessTtlSeconds;
    }

    public long refreshTtlSeconds() {
        return refreshTtlSeconds;
    }

    public String newJti() {
        return UUID.randomUUID().toString().replace("-", "");
    }

    public String jti(Claims claims) {
        return claims.getId();
    }

    public int tokenVersion(Claims claims) {
        Integer version = claims.get("tv", Integer.class);
        return version == null ? 0 : version;
    }

    public String type(Claims claims) {
        return claims.get("type", String.class);
    }

    public Date expiresAt(Claims claims) {
        return claims.getExpiration();
    }

    private String build(LoginUser user, long ttlSeconds, String type, String jti, int tokenVersion) {
        long now = System.currentTimeMillis();
        return Jwts.builder()
                .issuer(issuer)
                .subject(String.valueOf(user.userId()))
                .id(jti)
                .claim("username", user.username())
                .claim("realName", user.realName())
                .claim("roles", user.roles())
                .claim("permissions", user.permissions())
                .claim("type", type)
                .claim("tv", tokenVersion)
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