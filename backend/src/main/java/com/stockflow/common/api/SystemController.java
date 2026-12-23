package com.stockflow.common.api;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.Instant;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/system")
@Tag(name = "System", description = "Service status and API foundation metadata")
public class SystemController {

    private final String applicationName;
    private final String apiVersion;

    public SystemController(
            @Value("${spring.application.name}") String applicationName,
            @Value("${app.api.version}") String apiVersion
    ) {
        this.applicationName = applicationName;
        this.apiVersion = apiVersion;
    }

    @GetMapping("/status")
    @Operation(summary = "Get service status metadata")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getStatus() {
        Map<String, Object> payload = Map.of(
                "service", applicationName,
                "apiVersion", apiVersion,
                "status", "UP",
                "serverTime", Instant.now()
        );
        return ResponseEntity.ok(ApiResponse.ok(payload));
    }
}
