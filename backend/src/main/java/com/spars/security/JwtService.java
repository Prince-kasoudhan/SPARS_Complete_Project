package com.spars.security;

import com.spars.entity.UserRole;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

@Service
public class JwtService {

    @Value("${spars.jwt.secret:sparsSecretKeyForJwtTokenGeneration2026SecureKeyWithAtLeast256BitsLength}")
    private String secretKey;

    @Value("${spars.jwt.expiration-ms:86400000}")
    private long jwtExpirationMs; // 24 hours default

    private SecretKey getSigningKey() {
        byte[] keyBytes = secretKey.getBytes(StandardCharsets.UTF_8);
        return Keys.hmacShaKeyFor(keyBytes);
    }

    public String generateToken(Long studentId, String email, UserRole role) {
        Map<String, Object> extraClaims = new HashMap<>();
        extraClaims.put("studentId", studentId);
        extraClaims.put("role", (role != null ? role : UserRole.STUDENT).name());
        return Jwts.builder()
                .claims(extraClaims)
                .subject(email)
                .issuedAt(new Date(System.currentTimeMillis()))
                .expiration(new Date(System.currentTimeMillis() + jwtExpirationMs))
                .signWith(getSigningKey())
                .compact();
    }

    public String generateToken(Long studentId, String email) {
        return generateToken(studentId, email, UserRole.STUDENT);
    }

    public String extractEmail(String token) {
        return extractClaim(token, Claims::getSubject);
    }

    public Long extractStudentId(String token) {
        Claims claims = extractAllClaims(token);
        Object idObj = claims.get("studentId");
        if (idObj instanceof Number number) {
            return number.longValue();
        }
        return null;
    }

    public UserRole extractRole(String token) {
        Claims claims = extractAllClaims(token);
        Object roleObj = claims.get("role");
        if (roleObj != null) {
            try {
                return UserRole.valueOf(roleObj.toString());
            } catch (IllegalArgumentException e) {
                return UserRole.STUDENT;
            }
        }
        return UserRole.STUDENT;
    }

    public <T> T extractClaim(String token, Function<Claims, T> claimsResolver) {
        final Claims claims = extractAllClaims(token);
        return claimsResolver.apply(claims);
    }

    private Claims extractAllClaims(String token) {
        return Jwts.parser()
                .verifyWith(getSigningKey())
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    public boolean isTokenValid(String token, String expectedEmail) {
        final String email = extractEmail(token);
        return email != null && email.equalsIgnoreCase(expectedEmail) && !isTokenExpired(token);
    }

    private boolean isTokenExpired(String token) {
        return extractExpiration(token).before(new Date());
    }

    public Date extractExpiration(String token) {
        return extractClaim(token, Claims::getExpiration);
    }
}
