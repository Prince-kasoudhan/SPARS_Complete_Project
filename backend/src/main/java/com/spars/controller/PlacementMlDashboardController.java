package com.spars.controller;

import com.spars.dto.PlacementModelStatusResponse;
import com.spars.dto.PlacementPredictionRequest;
import com.spars.dto.PlacementPredictionResponse;
import com.spars.service.MlServiceClient;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/ml/placement")
public class PlacementMlDashboardController {

    private final MlServiceClient mlServiceClient;

    public PlacementMlDashboardController(MlServiceClient mlServiceClient) {
        this.mlServiceClient = mlServiceClient;
    }

    @GetMapping("/status")
    public PlacementModelStatusResponse getModelStatus() {
        return mlServiceClient.getPlacementModelStatus();
    }

    @PostMapping("/predict")
    public PlacementPredictionResponse predict(@Valid @RequestBody PlacementPredictionRequest request) {
        return mlServiceClient.predictPlacement(request);
    }
}
