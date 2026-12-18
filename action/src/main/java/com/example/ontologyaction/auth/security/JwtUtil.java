package com.example.ontologyaction.auth.security;

import com.example.ontologyaction.auth.entity.*;

import io.jsonwebtoken.*;
import io.jsonwebtoken.security.Keys;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Date;
import java.util.stream.Collectors;

import javax.crypto.SecretKey;

@Component
public class JwtUtil {
    @Value("${action.security.jwt-secret}")
    private String secret;

    @Value("${action.security.jwt-expire-hours:24}")
    private long expireHours;

    private SecretKey key() {
        return Keys.hmacShaKeyFor(secret.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    public String createToken(User user) {
        var roles = user.getRoles().stream().map(Role::getCode).collect(Collectors.toSet());
        var perms =
                user.getRoles().stream()
                        .flatMap(r -> r.getPermissions().stream())
                        .collect(Collectors.toSet());
        Instant now = Instant.now();
        return Jwts.builder()
                .subject(user.getUsername())
                .claim("uid", user.getId())
                .claim("roles", roles)
                .claim("perms", perms)
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusSeconds(expireHours * 3600)))
                .signWith(key())
                .compact();
    }

    public Claims parse(String token) {
        return Jwts.parser().verifyWith(key()).build().parseSignedClaims(token).getPayload();
    }
}
