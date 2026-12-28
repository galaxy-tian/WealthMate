package com.example.advisor.factor.controller;

import com.example.advisor.common.api.ApiResponse;
import com.example.advisor.factor.dto.FactorTreeFactorMountRequest;
import com.example.advisor.factor.dto.FactorTreeNodeUpdateRequest;
import com.example.advisor.factor.service.FactorTreeService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/factor-tree-nodes")
public class FactorTreeNodeController {

    private final FactorTreeService factorTreeService;

    @PutMapping("/{nodeId}")
    public ApiResponse<Void> updateNode(
            @PathVariable @Min(value = 1, message = "nodeId must be greater than 0") Long nodeId,
            @Valid @RequestBody FactorTreeNodeUpdateRequest request) {
        factorTreeService.updateNode(nodeId, request);
        return ApiResponse.ok(null);
    }

    @DeleteMapping("/{nodeId}")
    public ApiResponse<Void> deleteNode(
            @PathVariable @Min(value = 1, message = "nodeId must be greater than 0") Long nodeId,
            @RequestParam(defaultValue = "false") boolean confirm) {
        factorTreeService.deleteNode(nodeId, confirm);
        return ApiResponse.ok(null);
    }

    @PostMapping("/{nodeId}/factors")
    public ApiResponse<Map<String, List<Long>>> mountFactors(
            @PathVariable @Min(value = 1, message = "nodeId must be greater than 0") Long nodeId,
            @Valid @RequestBody FactorTreeFactorMountRequest request) {
        return ApiResponse.ok(Map.of("nodeIds", factorTreeService.mountFactors(nodeId, request)));
    }

    @DeleteMapping("/{nodeId}/factors/{factorId}")
    public ApiResponse<Void> removeFactor(
            @PathVariable @Min(value = 1, message = "nodeId must be greater than 0") Long nodeId,
            @PathVariable @Min(value = 1, message = "factorId must be greater than 0") Long factorId) {
        factorTreeService.removeFactor(nodeId, factorId);
        return ApiResponse.ok(null);
    }
}
