package com.spars.controller;

import com.spars.dto.PlacementModelStatusResponse;
import com.spars.service.MlServiceClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/ml/placement")
public class AdminPlacementMlDashboardController {

    private final MlServiceClient mlServiceClient;

    public AdminPlacementMlDashboardController(MlServiceClient mlServiceClient) {
        this.mlServiceClient = mlServiceClient;
    }

    @PostMapping("/train")
    public PlacementModelStatusResponse trainPlacementModel() {
        return mlServiceClient.trainPlacementModel();
    }
}
