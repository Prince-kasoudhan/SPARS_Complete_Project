package com.spars.security;

import com.spars.entity.RevokedToken;
import com.spars.exception.TokenRevocationStorageException;
import com.spars.repository.RevokedTokenRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Date;

@Service
public class TokenBlacklistService {

    private static final Logger log = LoggerFactory.getLogger(TokenBlacklistService.class);

    private final JwtService jwtService;
    private final RevokedTokenRepository revokedTokenRepository;

    public TokenBlacklistService(JwtService jwtService, RevokedTokenRepository revokedTokenRepository) {
        this.jwtService = jwtService;
        this.revokedTokenRepository = revokedTokenRepository;
    }

    public void blacklistToken(String token) {
        blacklistToken(token, "USER_LOGOUT");
    }

    @Transactional
    public void blacklistToken(String token, String reason) {
        if (token == null || token.isBlank()) {
            return;
        }
        String cleanToken = sanitizeToken(token);
        String tokenHash = hashToken(cleanToken);

        try {
            if (revokedTokenRepository.existsByTokenHash(tokenHash)) {
                log.debug("Token hash {} already recorded as revoked", tokenHash);
                return;
            }

            LocalDateTime expiresAt = extractExpirationAsLocalDateTime(cleanToken);
            RevokedToken revokedToken = new RevokedToken(
                    tokenHash,
                    expiresAt,
                    LocalDateTime.now(),
                    reason != null ? reason : "USER_LOGOUT"
            );
            revokedTokenRepository.save(revokedToken);
            log.info("Token successfully invalidated and persisted in revocation table until {}", expiresAt);
        } catch (DataIntegrityViolationException e) {
            log.debug("Token hash {} was concurrently recorded as revoked", tokenHash);
        } catch (Exception e) {
            log.error("Failed to persist token revocation: {}", e.getMessage(), e);
            throw new TokenRevocationStorageException("Failed to persist token revocation", e);
        }
    }

    public boolean isBlacklisted(String token) {
        if (token == null || token.isBlank()) {
            return false;
        }
        String cleanToken = sanitizeToken(token);
        String tokenHash = hashToken(cleanToken);

        try {
            return revokedTokenRepository.existsByTokenHashAndExpiresAtAfter(tokenHash, LocalDateTime.now());
        } catch (Exception e) {
            log.error("Revocation storage failure while checking token status: {}", e.getMessage());
            throw new TokenRevocationStorageException("Unable to verify token revocation status due to storage failure", e);
        }
    }

    @Scheduled(cron = "${spars.revocation.cleanup.cron:0 0 * * * *}")
    @Transactional
    public int cleanExpired() {
        try {
            LocalDateTime now = LocalDateTime.now();
            int deleted = revokedTokenRepository.deleteExpiredTokens(now);
            if (deleted > 0) {
                log.info("Cleaned up {} expired revoked token records from database", deleted);
            }
            return deleted;
        } catch (Exception e) {
            log.error("Error cleaning up expired revoked tokens: {}", e.getMessage(), e);
            return 0;
        }
    }

    @Transactional
    public void clear() {
        try {
            revokedTokenRepository.deleteAll();
        } catch (Exception e) {
            log.warn("Failed to clear revoked tokens: {}", e.getMessage());
        }
    }

    public static String hashToken(String token) {
        if (token == null) {
            return "";
        }
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hashBytes = digest.digest(token.trim().getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(64);
            for (byte b : hashBytes) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 algorithm not available in runtime", e);
        }
    }

    private LocalDateTime extractExpirationAsLocalDateTime(String token) {
        try {
            Date exp = jwtService.extractExpiration(token);
            if (exp != null) {
                return exp.toInstant().atZone(ZoneId.systemDefault()).toLocalDateTime();
            }
        } catch (Exception e) {
            log.warn("Could not extract expiration date from token: {}. Falling back to default 24h retention.", e.getMessage());
        }
        return LocalDateTime.now().plusHours(24);
    }

    private String sanitizeToken(String token) {
        if (token.startsWith("Bearer ")) {
            return token.substring(7).trim();
        }
        return token.trim();
    }
}
