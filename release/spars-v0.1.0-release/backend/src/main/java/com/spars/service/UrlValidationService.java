package com.spars.service;

import com.spars.entity.ExternalPlatform;
import com.spars.exception.ValidationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.net.InetAddress;
import java.net.URI;
import java.net.UnknownHostException;
import java.util.*;
import java.util.regex.Pattern;

@Service
public class UrlValidationService {

    private static final Logger log = LoggerFactory.getLogger(UrlValidationService.class);

    private static final Map<ExternalPlatform, Set<String>> ALLOWED_HOSTS = Map.of(
            ExternalPlatform.LEETCODE, Set.of("leetcode.com", "www.leetcode.com"),
            ExternalPlatform.GITHUB, Set.of("github.com", "www.github.com"),
            ExternalPlatform.HACKERRANK, Set.of("hackerrank.com", "www.hackerrank.com"),
            ExternalPlatform.CODEFORCES, Set.of("codeforces.com", "www.codeforces.com")
    );

    private static final Pattern USERNAME_PATTERN = Pattern.compile("^[a-zA-Z0-9_.-]{1,60}$");

    public record ValidatedProfile(
            ExternalPlatform platform,
            String normalizedUrl,
            String platformUsername
    ) {}

    /**
     * Validates an external profile URL with strict HTTPS check, host allowlisting, SSRF IP filtering,
     * and platform-specific username extraction.
     */
    public ValidatedProfile validateAndNormalize(String rawUrl, ExternalPlatform expectedPlatform) {
        if (rawUrl == null || rawUrl.isBlank()) {
            throw new ValidationException("Profile URL cannot be empty");
        }

        String trimmed = rawUrl.trim();
        URI uri;
        try {
            uri = URI.create(trimmed);
        } catch (IllegalArgumentException e) {
            throw new ValidationException("Invalid URL syntax: " + e.getMessage());
        }

        // 1. Strict HTTPS Check
        if (!"https".equalsIgnoreCase(uri.getScheme())) {
            throw new ValidationException("Insecure URL scheme: Only HTTPS URLs are permitted for external profiles");
        }

        String host = uri.getHost();
        if (host == null || host.isBlank()) {
            throw new ValidationException("URL does not specify a valid host");
        }
        host = host.toLowerCase(Locale.ROOT);

        // 2. Reject internal / local hostnames
        if (host.equals("localhost") || host.endsWith(".local") || host.endsWith(".internal") || host.equals("127.0.0.1") || host.equals("0.0.0.0")) {
            throw new ValidationException("Access to internal hostnames and loopback is strictly prohibited");
        }

        // 3. Strict Platform Host Allowlist
        Set<String> allowed = ALLOWED_HOSTS.get(expectedPlatform);
        if (allowed == null || !allowed.contains(host)) {
            throw new ValidationException(String.format(
                    "Host '%s' is not an allowed domain for %s. Allowed hosts: %s",
                    host, expectedPlatform, allowed != null ? allowed : "none"
            ));
        }

        // 4. SSRF Defense: Check DNS resolution for loopback/private/site-local IPs
        validateResolvedIps(host);

        // 5. Extract and Validate Username
        String username = extractUsername(uri, expectedPlatform);
        if (username == null || username.isBlank() || !USERNAME_PATTERN.matcher(username).matches()) {
            throw new ValidationException("Could not extract a valid username from URL for " + expectedPlatform);
        }

        // Normalize URL
        String normalizedUrl = String.format("https://%s/%s", host, buildNormalizedPath(expectedPlatform, username));

        return new ValidatedProfile(expectedPlatform, normalizedUrl, username);
    }

    /**
     * General URL check for projects (GitHub, live deployment, etc.) preventing SSRF
     */
    public String validateProjectUrl(String rawUrl) {
        if (rawUrl == null || rawUrl.isBlank()) {
            return null;
        }
        String trimmed = rawUrl.trim();
        URI uri;
        try {
            uri = URI.create(trimmed);
        } catch (IllegalArgumentException e) {
            throw new ValidationException("Invalid project URL syntax");
        }

        if (!"https".equalsIgnoreCase(uri.getScheme())) {
            throw new ValidationException("Project URL must use secure HTTPS protocol");
        }

        String host = uri.getHost();
        if (host == null || host.isBlank()) {
            throw new ValidationException("Project URL must contain a valid hostname");
        }
        host = host.toLowerCase(Locale.ROOT);

        if (host.equals("localhost") || host.endsWith(".local") || host.endsWith(".internal") || host.equals("127.0.0.1") || host.equals("0.0.0.0")) {
            throw new ValidationException("Internal or localhost project URLs are not allowed");
        }

        validateResolvedIps(host);
        return trimmed;
    }

    private void validateResolvedIps(String host) {
        try {
            InetAddress[] addresses = InetAddress.getAllByName(host);
            for (InetAddress addr : addresses) {
                if (addr.isLoopbackAddress()
                        || addr.isAnyLocalAddress()
                        || addr.isSiteLocalAddress()
                        || addr.isLinkLocalAddress()
                        || addr.isMulticastAddress()) {
                    log.warn("Blocked SSRF attempt to non-public IP: {} for host: {}", addr.getHostAddress(), host);
                    throw new ValidationException("SSRF security violation: Host resolves to a restricted/private network address");
                }
            }
        } catch (UnknownHostException e) {
            log.warn("DNS resolution failed for host: {}", host);
            throw new ValidationException("Unable to resolve DNS for host: " + host);
        }
    }

    private String extractUsername(URI uri, ExternalPlatform platform) {
        String path = uri.getPath();
        if (path == null || path.isBlank() || path.equals("/")) {
            return null;
        }

        String[] parts = Arrays.stream(path.split("/"))
                .filter(p -> p != null && !p.isBlank())
                .toArray(String[]::new);

        if (parts.length == 0) return null;

        return switch (platform) {
            case LEETCODE -> {
                // https://leetcode.com/u/username/ or https://leetcode.com/username/
                if (parts[0].equalsIgnoreCase("u") && parts.length > 1) {
                    yield parts[1];
                }
                yield parts[0];
            }
            case GITHUB -> parts[0]; // https://github.com/username
            case HACKERRANK -> {
                // https://hackerrank.com/profile/username or https://hackerrank.com/username
                if (parts[0].equalsIgnoreCase("profile") && parts.length > 1) {
                    yield parts[1];
                }
                yield parts[0];
            }
            case CODEFORCES -> {
                // https://codeforces.com/profile/username
                if (parts[0].equalsIgnoreCase("profile") && parts.length > 1) {
                    yield parts[1];
                }
                yield parts[0];
            }
        };
    }

    private String buildNormalizedPath(ExternalPlatform platform, String username) {
        return switch (platform) {
            case LEETCODE -> "u/" + username;
            case GITHUB -> username;
            case HACKERRANK -> "profile/" + username;
            case CODEFORCES -> "profile/" + username;
        };
    }
}
