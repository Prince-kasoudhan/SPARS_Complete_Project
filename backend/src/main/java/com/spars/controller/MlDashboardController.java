package com.spars.controller;

import com.spars.dto.RiskModelStatusResponse;
import com.spars.dto.RiskPredictionRequest;
import com.spars.dto.RiskPredictionResponse;
import com.spars.service.MlServiceClient;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/ml/risk")
public class MlDashboardController {

    private final MlServiceClient mlServiceClient;

    public MlDashboardController(MlServiceClient mlServiceClient) {
        this.mlServiceClient = mlServiceClient;
    }

    @GetMapping("/status")
    public RiskModelStatusResponse getModelStatus() {
        return mlServiceClient.getRiskModelStatus();
    }

    @PostMapping("/predict")
    public RiskPredictionResponse predict(@Valid @RequestBody RiskPredictionRequest request) {
        return mlServiceClient.predictAcademicRisk(request);
    }

}
