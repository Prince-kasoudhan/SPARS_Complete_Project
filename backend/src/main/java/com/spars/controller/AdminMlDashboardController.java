package com.spars.controller;

import com.spars.dto.RiskModelStatusResponse;
import com.spars.service.MlServiceClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/ml/risk")
public class AdminMlDashboardController {

    private final MlServiceClient mlServiceClient;

    public AdminMlDashboardController(MlServiceClient mlServiceClient) {
        this.mlServiceClient = mlServiceClient;
    }

    @PostMapping("/train-demo")
    public RiskModelStatusResponse trainDemoModel() {
        return mlServiceClient.trainDemoRiskModel();
    }
}
