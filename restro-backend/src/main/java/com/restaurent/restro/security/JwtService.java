package com.restaurent.restro.security;

import com.restaurent.restro.config.JwtProperties;
import com.restaurent.restro.entity.Role;
import com.restaurent.restro.entity.User;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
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

    private final JwtProperties jwtProperties;
    private final SecretKey secretKey;

    public JwtService(JwtProperties jwtProperties) {
        this.jwtProperties = jwtProperties;
        this.secretKey = Keys.hmacShaKeyFor(Decoders.BASE64.decode(jwtProperties.getSecret()));
    }

    public String generateAccessToken(User user) {
        return buildToken(user, "access", jwtProperties.getAccessTokenExpirationMinutes(), ChronoUnit.MINUTES);
    }

    public String generateRefreshToken(User user) {
        return buildToken(user, "refresh", jwtProperties.getRefreshTokenExpirationDays(), ChronoUnit.DAYS);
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
        return ChronoUnit.MINUTES.getDuration().multipliedBy(jwtProperties.getAccessTokenExpirationMinutes()).getSeconds();
    }

    public long getRefreshTokenExpirationSeconds() {
        return ChronoUnit.DAYS.getDuration().multipliedBy(jwtProperties.getRefreshTokenExpirationDays()).getSeconds();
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
