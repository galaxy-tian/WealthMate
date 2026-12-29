package com.example.advisor.factor.controller;

import com.example.advisor.common.api.ApiResponse;
import com.example.advisor.common.api.PageResult;
import com.example.advisor.factor.dto.FactorTreeFactorMountRequest;
import com.example.advisor.factor.dto.FactorTreeCreateRequest;
import com.example.advisor.factor.dto.FactorTreeNodeCreateRequest;
import com.example.advisor.factor.dto.FactorTreeNodeResponse;
import com.example.advisor.factor.dto.FactorTreeNodeUpdateRequest;
import com.example.advisor.factor.dto.FactorTreeResponse;
import com.example.advisor.factor.dto.FactorTreeUpdateRequest;
import com.example.advisor.factor.service.FactorTreeService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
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
@RequestMapping("/api/factor-trees")
public class FactorTreeController {

    private final FactorTreeService factorTreeService;

    @GetMapping
    public ApiResponse<PageResult<FactorTreeResponse>> listTrees(
            @RequestParam(required = false) String sceneCode,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "1") long pageNo,
            @RequestParam(defaultValue = "20") long pageSize) {
        return ApiResponse.ok(factorTreeService.listTrees(sceneCode, status, pageNo, pageSize));
    }

    @GetMapping("/{treeId}")
    public ApiResponse<FactorTreeResponse> getTree(
            @PathVariable @Min(value = 1, message = "treeId must be greater than 0") Long treeId) {
        return ApiResponse.ok(factorTreeService.getTree(treeId));
    }

    @PostMapping
    public ApiResponse<Map<String, Long>> createTree(@Valid @RequestBody FactorTreeCreateRequest request) {
        return ApiResponse.ok(Map.of("treeId", factorTreeService.createTree(request)));
    }

    @PutMapping("/{treeId}")
    public ApiResponse<Void> updateTree(
            @PathVariable @Min(value = 1, message = "treeId must be greater than 0") Long treeId,
            @Valid @RequestBody FactorTreeUpdateRequest request) {
        factorTreeService.updateTree(treeId, request);
        return ApiResponse.ok(null);
    }

    @DeleteMapping("/{treeId}")
    public ApiResponse<Void> deleteTree(
            @PathVariable @Min(value = 1, message = "treeId must be greater than 0") Long treeId,
            @RequestParam(defaultValue = "false") boolean confirm) {
        factorTreeService.deleteTree(treeId, confirm);
        return ApiResponse.ok(null);
    }

    @PostMapping("/nodes")
    public ApiResponse<Map<String, Long>> createNode(@Valid @RequestBody FactorTreeNodeCreateRequest request) {
        return ApiResponse.ok(Map.of("nodeId", factorTreeService.createNode(request)));
    }

    @PostMapping("/{treeId}/nodes")
    public ApiResponse<Map<String, Long>> createTreeNode(
            @PathVariable @Min(value = 1, message = "treeId must be greater than 0") Long treeId,
            @RequestBody FactorTreeNodeCreateRequest request) {
        request.setTreeId(treeId);
        return ApiResponse.ok(Map.of("nodeId", factorTreeService.createNode(request)));
    }

    @GetMapping("/{treeId}/nodes")
    public ApiResponse<List<FactorTreeNodeResponse>> getTreeNodes(
            @PathVariable @Min(value = 1, message = "treeId must be greater than 0") Long treeId) {
        return ApiResponse.ok(factorTreeService.getTreeNodes(treeId));
    }

    @PutMapping("/nodes/{nodeId}")
    public ApiResponse<Void> updateNodeAlias(
            @PathVariable @Min(value = 1, message = "nodeId must be greater than 0") Long nodeId,
            @Valid @RequestBody FactorTreeNodeUpdateRequest request) {
        factorTreeService.updateNode(nodeId, request);
        return ApiResponse.ok(null);
    }

    @DeleteMapping("/nodes/{nodeId}")
    public ApiResponse<Void> deleteNodeAlias(
            @PathVariable @Min(value = 1, message = "nodeId must be greater than 0") Long nodeId,
            @RequestParam(defaultValue = "false") boolean confirm) {
        factorTreeService.deleteNode(nodeId, confirm);
        return ApiResponse.ok(null);
    }

    @PostMapping("/nodes/{nodeId}/factors")
    public ApiResponse<Map<String, List<Long>>> mountFactorsAlias(
            @PathVariable @Min(value = 1, message = "nodeId must be greater than 0") Long nodeId,
            @Valid @RequestBody FactorTreeFactorMountRequest request) {
        return ApiResponse.ok(Map.of("nodeIds", factorTreeService.mountFactors(nodeId, request)));
    }

    @DeleteMapping("/nodes/{nodeId}/factors/{factorId}")
    public ApiResponse<Void> removeFactorAlias(
            @PathVariable @Min(value = 1, message = "nodeId must be greater than 0") Long nodeId,
            @PathVariable @Min(value = 1, message = "factorId must be greater than 0") Long factorId) {
        factorTreeService.removeFactor(nodeId, factorId);
        return ApiResponse.ok(null);
    }
}
