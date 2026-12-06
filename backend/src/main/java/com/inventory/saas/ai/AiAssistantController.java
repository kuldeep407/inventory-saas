package com.inventory.saas.ai;

import com.inventory.saas.common.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "AI Inventory Assistant", description = "Endpoints for grounded AI queries, replenishment suggestions and inventory insights")
@RestController
@RequestMapping("/api/ai")
@RequiredArgsConstructor
public class AiAssistantController {

    private final AiAssistantService aiService;

    @Operation(summary = "Ask grounded inventory assistant question")
    @PostMapping("/query")
    public ResponseEntity<ApiResponse<AiQueryResponse>> queryAssistant(@RequestBody AiQueryRequest request) {
        return ResponseEntity.ok(ApiResponse.success(aiService.queryAssistant(request.getPrompt())));
    }
}

