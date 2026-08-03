package com.vaultx.backend.controller;

import com.vaultx.backend.dto.AdminMetricsResponse;
import com.vaultx.backend.dto.ApiResponse;
import com.vaultx.backend.dto.UserDashboardResponse;
import com.vaultx.backend.service.DashboardService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.security.Principal;

@RestController
@RequestMapping("/api/v1/dashboard")
@RequiredArgsConstructor
@Tag(name = "Dashboard Services", description = "Endpoints for fetching customer homepage metrics and bank statistics")
public class DashboardController {

    private final DashboardService dashboardService;

    @GetMapping("/user")
    @Operation(summary = "Get user dashboard data", description = "Retrieves wallet, account lists, and 10 recent transactions")
    public ResponseEntity<ApiResponse<UserDashboardResponse>> getUserDashboard(Principal principal) {
        UserDashboardResponse data = dashboardService.getUserDashboard(principal.getName());
        return ResponseEntity.ok(ApiResponse.success(data, "User dashboard loaded"));
    }

    @GetMapping("/admin")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Get bank system metrics", description = "Calculates deposit sums, total transactions, fees revenue, and reconciliation audits (Admin operation)")
    public ResponseEntity<ApiResponse<AdminMetricsResponse>> getAdminMetrics() {
        AdminMetricsResponse metrics = dashboardService.getAdminMetrics();
        return ResponseEntity.ok(ApiResponse.success(metrics, "Admin metrics loaded"));
    }
}
