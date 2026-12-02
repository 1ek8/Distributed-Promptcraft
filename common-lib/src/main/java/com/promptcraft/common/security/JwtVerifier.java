package com.promptcraft.common.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;

/**
 * Framework-free token parsing, so the servlet services and the reactive gateway
 * verify tokens the same way. It deliberately knows nothing about Spring Security
 * or the servlet API.
 */
public class JwtVerifier {

    private final SecretKey key;

    public JwtVerifier(String secretKey) {
        this.key = Keys.hmacShaKeyFor(secretKey.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * @throws io.jsonwebtoken.JwtException if the signature is invalid or expired
     */
    public Claims verify(String token) {
        return Jwts.parser()
                .verifyWith(key)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }
}
