package com.restaurent.restro.security;

import com.restaurent.restro.entity.Role;
import com.restaurent.restro.entity.User;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class JwtService {

    private static final String TOKEN_TYPE_CLAIM = "tokenType";
    private static final String ROLE_CLAIM = "roles";

    private final SecretKey secretKey;
    private final long accessTokenExpirationMinutes;
    private final long refreshTokenExpirationDays;

    public JwtService(
            @Value("${jwt.secret}") String secret,
            @Value("${jwt.access-token-expiration-minutes}") long accessTokenExpirationMinutes,
            @Value("${jwt.refresh-token-expiration-days}") long refreshTokenExpirationDays
    ) {
        if (secret == null || secret.isBlank()) {
            throw new IllegalStateException("jwt.secret must be configured as a base64-encoded HMAC key");
        }
        this.secretKey = Keys.hmacShaKeyFor(Decoders.BASE64.decode(secret));
        this.accessTokenExpirationMinutes = accessTokenExpirationMinutes;
        this.refreshTokenExpirationDays = refreshTokenExpirationDays;
    }

    public String generateAccessToken(User user) {
        return buildToken(user, "access", accessTokenExpirationMinutes, ChronoUnit.MINUTES);
    }

    public String generateRefreshToken(User user) {
        return buildToken(user, "refresh", refreshTokenExpirationDays, ChronoUnit.DAYS);
    }

    public String extractUsername(String token) {
        return parseClaims(token).getSubject();
    }

    public String extractTokenType(String token) {
        Object tokenType = parseClaims(token).get(TOKEN_TYPE_CLAIM);
        return tokenType == null ? null : tokenType.toString();
    }

    public Set<String> extractRoles(String token) {
        Object claim = parseClaims(token).get(ROLE_CLAIM);
        if (claim instanceof List<?> list) {
            return list.stream().map(Object::toString).collect(Collectors.toSet());
        }
        return Set.of();
    }

    public boolean isValidAccessToken(String token) {
        try {
            return "access".equals(extractTokenType(token)) && isExpired(token);
        } catch (JwtException | IllegalArgumentException ex) {
            return false;
        }
    }

    public boolean isValidRefreshToken(String token) {
        try {
            return "refresh".equals(extractTokenType(token)) && isExpired(token);
        } catch (JwtException | IllegalArgumentException ex) {
            return false;
        }
    }

    public long getAccessTokenExpirationSeconds() {
        return ChronoUnit.MINUTES.getDuration().multipliedBy(accessTokenExpirationMinutes).getSeconds();
    }

    public long getRefreshTokenExpirationSeconds() {
        return ChronoUnit.DAYS.getDuration().multipliedBy(refreshTokenExpirationDays).getSeconds();
    }

    private String buildToken(User user, String tokenType, long amount, ChronoUnit unit) {
        Instant now = Instant.now();
        Set<String> roles = user.getRoles().stream().map(Role::getName).collect(Collectors.toSet());

        return Jwts.builder()
                .subject(user.getUsername())
                .claim(TOKEN_TYPE_CLAIM, tokenType)
                .claim(ROLE_CLAIM, roles)
                .claim("uid", user.getId())
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(amount, unit)))
                .signWith(secretKey, SignatureAlgorithm.HS256)
                .compact();
    }

    private Claims parseClaims(String token) {
        return Jwts.parser()
                .verifyWith(secretKey)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    private boolean isExpired(String token) {
        return !parseClaims(token).getExpiration().before(new Date());
    }
}
