package com.inventory.saas.analytics;

import com.inventory.saas.analytics.dto.DashboardMetricsDto;
import com.inventory.saas.common.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;

@Tag(name = "Analytics & Reports", description = "Endpoints for executive dashboard KPIs, charts and CSV data exports")
@RestController
@RequestMapping("/api/analytics")
@RequiredArgsConstructor
public class AnalyticsController {

    private final AnalyticsService analyticsService;

    @Operation(summary = "Get executive dashboard metrics, sales trends and breakdowns")
    @PreAuthorize("hasAnyRole('ADMIN', 'EMPLOYEE')")
    @GetMapping("/dashboard")
    public ResponseEntity<ApiResponse<DashboardMetricsDto>> getDashboardMetrics(
            @RequestParam(defaultValue = "6M") String range) {
        return ResponseEntity.ok(ApiResponse.success(analyticsService.getDashboardMetrics(range)));
    }

    @Operation(summary = "Export current inventory catalog and valuation to CSV (Admin only)")
    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping(value = "/reports/inventory-csv", produces = "text/csv")
    public ResponseEntity<byte[]> exportInventoryCsv() {
        byte[] csvData = analyticsService.exportInventoryCsv();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"inventory-valuation-report.csv\"")
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .body(csvData);
    }

    @Operation(summary = "Export order history to CSV (Admin only)")
    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping(value = "/reports/orders-csv", produces = "text/csv")
    public ResponseEntity<byte[]> exportOrdersCsv() {
        byte[] csvData = analyticsService.exportOrdersCsv();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"sales-orders-report.csv\"")
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .body(csvData);
    }
}

