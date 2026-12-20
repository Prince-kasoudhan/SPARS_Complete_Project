package com.spars.service;

import com.spars.dto.MlAnalysisRequest;
import com.spars.dto.MlAnalysisResponse;
import com.spars.dto.PlacementModelStatusResponse;
import com.spars.dto.PlacementPredictionRequest;
import com.spars.dto.PlacementPredictionResponse;
import com.spars.dto.RiskModelStatusResponse;
import com.spars.dto.RiskPredictionRequest;
import com.spars.dto.RiskPredictionResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import org.springframework.http.client.SimpleClientHttpRequestFactory;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

@Service
public class MlServiceClient {

    private static final Logger log = LoggerFactory.getLogger(MlServiceClient.class);

    private final RestTemplate restTemplate;
    private final com.fasterxml.jackson.databind.ObjectMapper objectMapper;
    private final String mlServiceBaseUrl;

    public MlServiceClient(
            com.fasterxml.jackson.databind.ObjectMapper objectMapper,
            @Value("${spars.ml.base-url:http://localhost:8000}") String mlServiceBaseUrl
    ) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofMillis(2500));
        factory.setReadTimeout(Duration.ofMillis(3500));
        this.restTemplate = new RestTemplate(factory);
        this.objectMapper = objectMapper;
        this.mlServiceBaseUrl = mlServiceBaseUrl;
    }

    public boolean isServiceAvailable() {
        try {
            ResponseEntity<String> response = restTemplate.getForEntity(mlServiceBaseUrl + "/health", String.class);
            return response.getStatusCode().is2xxSuccessful();
        } catch (Exception e) {
            return false;
        }
    }

    public RiskModelStatusResponse getRiskModelStatus() {
        RiskModelStatusResponse response = restTemplate.getForObject(
                mlServiceBaseUrl + "/risk-model/status",
                RiskModelStatusResponse.class
        );
        if (response == null) {
            throw new IllegalStateException("ML service returned an empty risk model status");
        }
        return response;
    }

    public RiskModelStatusResponse trainDemoRiskModel() {
        RiskModelStatusResponse response = restTemplate.postForObject(
                mlServiceBaseUrl + "/risk-model/train-demo",
                null,
                RiskModelStatusResponse.class
        );
        if (response == null) {
            throw new IllegalStateException("ML service returned an empty model training result");
        }
        return response;
    }

    public RiskPredictionResponse predictAcademicRisk(RiskPredictionRequest request) {
        RiskPredictionResponse response = restTemplate.postForObject(
                mlServiceBaseUrl + "/risk-model/predict",
                request,
                RiskPredictionResponse.class
        );
        if (response == null) {
            throw new IllegalStateException("ML service returned an empty academic risk prediction");
        }
        return response;
    }

    public PlacementModelStatusResponse getPlacementModelStatus() {
        PlacementModelStatusResponse response = restTemplate.getForObject(
                mlServiceBaseUrl + "/placement-model/status",
                PlacementModelStatusResponse.class
        );
        if (response == null) {
            throw new IllegalStateException("ML service returned an empty placement model status");
        }
        return response;
    }

    public PlacementModelStatusResponse trainPlacementModel() {
        PlacementModelStatusResponse response = restTemplate.postForObject(
                mlServiceBaseUrl + "/placement-model/train",
                null,
                PlacementModelStatusResponse.class
        );
        if (response == null) {
            throw new IllegalStateException("ML service returned an empty placement model training result");
        }
        return response;
    }

    public PlacementPredictionResponse predictPlacement(PlacementPredictionRequest request) {
        PlacementPredictionResponse response = restTemplate.postForObject(
                mlServiceBaseUrl + "/placement-model/predict",
                request,
                PlacementPredictionResponse.class
        );
        if (response == null) {
            throw new IllegalStateException("ML service returned an empty placement prediction");
        }
        return response;
    }

    public MlAnalysisResponse analyzeStudent(MlAnalysisRequest request) {
        String endpoint = mlServiceBaseUrl + "/analyze";
        try {
            String jsonPayload = objectMapper.writeValueAsString(request);
            log.info("Dispatching ML request to {}: {}", endpoint, jsonPayload);

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            HttpEntity<String> entity = new HttpEntity<>(jsonPayload, headers);

            ResponseEntity<String> response = restTemplate.postForEntity(
                    endpoint,
                    entity,
                    String.class
            );

            if (response.getStatusCode().is2xxSuccessful() && response.getBody() != null) {
                MlAnalysisResponse body = objectMapper.readValue(response.getBody(), MlAnalysisResponse.class);
                return new MlAnalysisResponse(
                        body.status(),
                        body.performanceIndex(),
                        body.riskLevel(),
                        body.predictedOutcome(),
                        body.recommendations(),
                        body.skillGapAnalysis(),
                        "ML_SERVICE"
                );
            }
        } catch (Exception e) {
            log.warn("ML Service unavailable at {}. Engaging explainable rule-based analysis fallback: {}", endpoint, e.getMessage());
        }

        return generateFallbackAnalysis(request);
    }

    private MlAnalysisResponse generateFallbackAnalysis(MlAnalysisRequest request) {
        double cgpa = request.lastAcademicYearCgpa() != null ? request.lastAcademicYearCgpa() : 0.0;
        double sgpa = request.lastSemesterSgpa() != null ? request.lastSemesterSgpa() : 0.0;
        int backlogs = request.activeBacklogs() != null ? request.activeBacklogs() : 0;
        int leetcode = request.leetcodeQuestionsSolved() != null ? request.leetcodeQuestionsSolved() : 0;
        int projects = request.projectCount() != null ? request.projectCount() : 0;
        int internships = request.internshipCount() != null ? request.internshipCount() : 0;
        List<String> skills = request.technicalSkills() != null ? request.technicalSkills() : List.of();

        // Calculate explainable performance index (0 - 100)
        double academicScore = ((cgpa * 0.6) + (sgpa * 0.4)) * 5.0; // 0 - 50
        double codingScore = Math.min(25.0, (leetcode / 200.0) * 25.0); // 0 - 25
        double projectScore = Math.min(15.0, projects * 5.0); // 0 - 15
        double internshipScore = Math.min(10.0, internships * 5.0); // 0 - 10
        double backlogPenalty = backlogs * 10.0;

        double performanceIndex = Math.max(0.0, Math.min(100.0, academicScore + codingScore + projectScore + internshipScore - backlogPenalty));
        performanceIndex = Math.round(performanceIndex * 10.0) / 10.0;

        String riskLevel;
        String outcome;
        if (backlogs > 0 || performanceIndex < 50.0) {
            riskLevel = "HIGH";
            outcome = "Needs Immediate Academic & Skilling Remediation";
        } else if (performanceIndex < 72.0) {
            riskLevel = "MODERATE";
            outcome = "Progressing; Reinforce Coding Practice & Portfolio Projects";
        } else {
            riskLevel = "LOW";
            outcome = "Strong Academic Standing & Placement Preparedness";
        }

        List<String> recommendations = new ArrayList<>();
        if (backlogs > 0) {
            recommendations.add("Prioritize clearing " + backlogs + " active backlog(s) before the next examination cycle.");
        }
        double attendance = request.attendancePercentage() != null ? request.attendancePercentage() : 85.0;
        if (attendance < 75.0) {
            recommendations.add("Current attendance is " + attendance + "% (below the 75% mandatory threshold). Prioritize classroom attendance to prevent examination debarment.");
        }
        if (cgpa > 0 && cgpa < 7.0) {
            recommendations.add("Allocate dedicated daily study hours to core coursework to lift CGPA above 7.0.");
        }
        if (leetcode < 50) {
            recommendations.add("Solve at least 2 Data Structures & Algorithms problems weekly to build technical interview confidence.");
        } else if (leetcode < 150) {
            recommendations.add("Maintain consistency: aim for medium-difficulty questions in dynamic programming and graph algorithms.");
        } else {
            recommendations.add("Maintain problem-solving momentum: Participate in weekly coding contests and explore advanced system design patterns.");
        }
        if (projects == 0) {
            recommendations.add("Build and publish a full-stack project demonstrating end-to-end architectural understanding.");
        }
        if (internships == 0) {
            recommendations.add("Apply for virtual or physical internship opportunities to gain industry work experience.");
        }
        if (skills.isEmpty()) {
            recommendations.add("Catalog technical proficiencies (e.g., Java, Python, React, SQL) in your skill profile.");
        }
        if (recommendations.isEmpty()) {
            recommendations.add("Maintain technical excellence: Explore distributed systems, open-source repository contributions, and mock technical interviews to sustain placement preparedness.");
        }

        List<String> skillGaps = new ArrayList<>();
        boolean hasBackend = skills.stream().anyMatch(s -> s.toLowerCase().matches(".*(java|spring|node|python|django|sql|database).*"));
        boolean hasFrontend = skills.stream().anyMatch(s -> s.toLowerCase().matches(".*(react|javascript|typescript|html|css|vue).*"));
        boolean hasCloudOrDevOps = skills.stream().anyMatch(s -> s.toLowerCase().matches(".*(docker|kubernetes|aws|ci/cd|git|linux).*"));

        if (!hasBackend) skillGaps.add("Backend Engineering & Database Management");
        if (!hasFrontend) skillGaps.add("Modern Web UI Development");
        if (!hasCloudOrDevOps) skillGaps.add("DevOps, Git Version Control & Deployment Pipelines");

        return new MlAnalysisResponse(
                "success",
                performanceIndex,
                riskLevel,
                outcome,
                recommendations,
                skillGaps,
                "RULE_BASED_FALLBACK"
        );
    }
}
