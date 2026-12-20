package com.spars.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.spars.entity.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestTemplate;

import java.time.Duration;
import java.util.Map;

@Service
public class ExternalProfileVerificationService {

    private static final Logger log = LoggerFactory.getLogger(ExternalProfileVerificationService.class);

    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;

    public ExternalProfileVerificationService(RestTemplateBuilder restTemplateBuilder, ObjectMapper objectMapper) {
        this.restTemplate = restTemplateBuilder
                .connectTimeout(Duration.ofMillis(3000))
                .readTimeout(Duration.ofMillis(3000))
                .build();
        this.objectMapper = objectMapper;
    }

    public record VerificationOutcome(
            boolean successful,
            String reasonCode,
            String message,
            Integer verifiedCount,
            OwnershipStatus ownershipStatus,
            VerificationMethod verificationMethod
    ) {}

    public VerificationOutcome verifyPlatform(ExternalPlatform platform, String username, String expectedChallengeToken) {
        if (username == null || username.isBlank()) {
            return new VerificationOutcome(false, "INVALID_USERNAME", "Username is missing or empty", null, OwnershipStatus.FAILED, null);
        }

        return switch (platform) {
            case GITHUB -> verifyGitHub(username, expectedChallengeToken);
            case LEETCODE -> verifyLeetCode(username, expectedChallengeToken);
            case CODEFORCES -> verifyCodeforces(username, expectedChallengeToken);
            case HACKERRANK -> verifyHackerRank(username, expectedChallengeToken);
        };
    }

    private VerificationOutcome verifyGitHub(String username, String expectedChallengeToken) {
        String apiUrl = "https://api.github.com/users/" + username;
        try {
            HttpHeaders headers = new HttpHeaders();
            headers.set("User-Agent", "SPARS-Verification-Engine/2.0");
            headers.set("Accept", "application/vnd.github.v3+json");
            HttpEntity<Void> entity = new HttpEntity<>(headers);

            ResponseEntity<String> response = restTemplate.exchange(apiUrl, HttpMethod.GET, entity, String.class);
            if (response.getStatusCode().is2xxSuccessful() && response.getBody() != null) {
                JsonNode root = objectMapper.readTree(response.getBody());
                int publicRepos = root.path("public_repos").asInt(0);
                int publicGists = root.path("public_gists").asInt(0);
                int verifiedActivities = publicRepos + publicGists;
                String bio = root.path("bio").asText("");

                boolean tokenMatched = expectedChallengeToken != null && !expectedChallengeToken.isBlank() && bio.contains(expectedChallengeToken);
                OwnershipStatus ownership = tokenMatched ? OwnershipStatus.VERIFIED : OwnershipStatus.UNVERIFIED;
                VerificationMethod method = tokenMatched ? VerificationMethod.CHALLENGE : VerificationMethod.API;

                String note = tokenMatched
                        ? "GitHub account and profile ownership verified successfully via bio challenge token."
                        : "GitHub public account data verified. Profile ownership remains UNVERIFIED (add token '" + expectedChallengeToken + "' to your GitHub bio to establish full ownership).";

                return new VerificationOutcome(true, "SUCCESS", note, verifiedActivities, ownership, method);
            }
            return new VerificationOutcome(false, "UNAVAILABLE", "GitHub API returned unexpected response", null, OwnershipStatus.UNVERIFIED, null);
        } catch (HttpClientErrorException.NotFound e) {
            return new VerificationOutcome(false, "PROFILE_NOT_FOUND", "GitHub profile does not exist for username: " + username, null, OwnershipStatus.FAILED, null);
        } catch (HttpClientErrorException.TooManyRequests e) {
            return new VerificationOutcome(false, "RATE_LIMITED", "GitHub API rate limit encountered. Retaining previous state.", null, OwnershipStatus.UNVERIFIED, null);
        } catch (ResourceAccessException e) {
            log.warn("Timeout connecting to GitHub for {}: {}", username, e.getMessage());
            return new VerificationOutcome(false, "SERVICE_TIMEOUT", "Connection to GitHub API timed out", null, OwnershipStatus.UNVERIFIED, null);
        } catch (Exception e) {
            log.warn("Error verifying GitHub profile for {}: {}", username, e.getMessage());
            return new VerificationOutcome(false, "API_ERROR", "Error contacting GitHub: " + e.getMessage(), null, OwnershipStatus.UNVERIFIED, null);
        }
    }

    private VerificationOutcome verifyLeetCode(String username, String expectedChallengeToken) {
        String graphqlUrl = "https://leetcode.com/graphql";
        try {
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.set("User-Agent", "SPARS-Student-Verifier/2.0");

            String query = """
                    {"query":"query getUserProfile($username: String!) { matchedUser(username: $username) { username submitStatsGlobal { acSubmissionNum { difficulty count } } profile { aboutMe } } }","variables":{"username":"%s"}}
                    """.formatted(username.replace("\"", ""));

            HttpEntity<String> entity = new HttpEntity<>(query, headers);
            ResponseEntity<String> response = restTemplate.postForEntity(graphqlUrl, entity, String.class);

            if (response.getStatusCode().is2xxSuccessful() && response.getBody() != null) {
                JsonNode root = objectMapper.readTree(response.getBody());
                JsonNode matchedUser = root.path("data").path("matchedUser");
                if (matchedUser.isMissingNode() || matchedUser.isNull()) {
                    return new VerificationOutcome(false, "PROFILE_NOT_FOUND", "LeetCode account not found for username: " + username, null, OwnershipStatus.FAILED, null);
                }

                JsonNode acSubmissions = matchedUser.path("submitStatsGlobal").path("acSubmissionNum");
                int solvedCount = 0;
                if (acSubmissions.isArray()) {
                    for (JsonNode sub : acSubmissions) {
                        if ("All".equalsIgnoreCase(sub.path("difficulty").asText())) {
                            solvedCount = sub.path("count").asInt(0);
                            break;
                        }
                    }
                }

                String aboutMe = matchedUser.path("profile").path("aboutMe").asText("");
                boolean tokenMatched = expectedChallengeToken != null && !expectedChallengeToken.isBlank() && aboutMe.contains(expectedChallengeToken);
                OwnershipStatus ownership = tokenMatched ? OwnershipStatus.VERIFIED : OwnershipStatus.UNVERIFIED;
                VerificationMethod method = tokenMatched ? VerificationMethod.CHALLENGE : VerificationMethod.API;

                String note = tokenMatched
                        ? "LeetCode solved count and ownership verified successfully via bio challenge token."
                        : "LeetCode public data verified. Ownership remains UNVERIFIED (add '" + expectedChallengeToken + "' to your LeetCode About Me to verify ownership).";

                return new VerificationOutcome(true, "SUCCESS", note, solvedCount, ownership, method);
            }
            return new VerificationOutcome(false, "UNAVAILABLE", "LeetCode API unavailable", null, OwnershipStatus.UNVERIFIED, null);
        } catch (HttpClientErrorException.NotFound e) {
            return new VerificationOutcome(false, "PROFILE_NOT_FOUND", "LeetCode profile not found", null, OwnershipStatus.FAILED, null);
        } catch (ResourceAccessException e) {
            return new VerificationOutcome(false, "SERVICE_TIMEOUT", "LeetCode service timed out", null, OwnershipStatus.UNVERIFIED, null);
        } catch (Exception e) {
            log.warn("LeetCode verification error for {}: {}", username, e.getMessage());
            return new VerificationOutcome(false, "API_ERROR", "LeetCode verification check error: " + e.getMessage(), null, OwnershipStatus.UNVERIFIED, null);
        }
    }

    private VerificationOutcome verifyCodeforces(String username, String expectedChallengeToken) {
        String apiUrl = "https://codeforces.com/api/user.info?handles=" + username;
        try {
            HttpHeaders headers = new HttpHeaders();
            headers.set("User-Agent", "SPARS-Verifier/2.0");
            HttpEntity<Void> entity = new HttpEntity<>(headers);

            ResponseEntity<String> response = restTemplate.exchange(apiUrl, HttpMethod.GET, entity, String.class);
            if (response.getStatusCode().is2xxSuccessful() && response.getBody() != null) {
                JsonNode root = objectMapper.readTree(response.getBody());
                if ("OK".equalsIgnoreCase(root.path("status").asText())) {
                    JsonNode userNode = root.path("result").get(0);
                    int contribution = userNode != null ? userNode.path("contribution").asInt(0) : 0;
                    int rating = userNode != null ? userNode.path("rating").asInt(0) : 0;
                    int activityMetric = Math.max(0, rating / 10 + contribution);

                    return new VerificationOutcome(true, "SUCCESS", "Codeforces public stats verified.", activityMetric, OwnershipStatus.UNVERIFIED, VerificationMethod.API);
                }
            }
            return new VerificationOutcome(false, "PROFILE_NOT_FOUND", "Codeforces user not found", null, OwnershipStatus.FAILED, null);
        } catch (Exception e) {
            return new VerificationOutcome(false, "SERVICE_TIMEOUT", "Codeforces service unavailable or timed out", null, OwnershipStatus.UNVERIFIED, null);
        }
    }

    private VerificationOutcome verifyHackerRank(String username, String expectedChallengeToken) {
        // HackerRank does not offer an unauthenticated public REST API without private session cookies.
        // As per Section 5: "If an official integration is unavailable, do not fabricate verification or claim that unofficial endpoints are reliable or permitted."
        return new VerificationOutcome(
                false,
                "API_NOT_SUPPORTED",
                "HackerRank does not provide an official public verification API. Profile URL is safely cataloged, but automated verification is not supported without official partner OAuth.",
                null,
                OwnershipStatus.UNVERIFIED,
                null
        );
    }
}
