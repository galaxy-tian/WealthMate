package com.example.advisor.factor.service;

import com.example.advisor.common.api.PageResult;
import com.example.advisor.factor.dto.FactorTreeFactorMountRequest;
import com.example.advisor.factor.dto.FactorTreeCreateRequest;
import com.example.advisor.factor.dto.FactorTreeNodeCreateRequest;
import com.example.advisor.factor.dto.FactorTreeNodeResponse;
import com.example.advisor.factor.dto.FactorTreeNodeUpdateRequest;
import com.example.advisor.factor.dto.FactorTreeResponse;
import com.example.advisor.factor.dto.FactorTreeUpdateRequest;

import java.util.List;

public interface FactorTreeService {

    Long createTree(FactorTreeCreateRequest request);

    List<FactorTreeResponse> listTrees();

    PageResult<FactorTreeResponse> listTrees(String sceneCode, String status, long pageNo, long pageSize);

    FactorTreeResponse getTree(Long treeId);

    void updateTree(Long treeId, FactorTreeUpdateRequest request);

    void deleteTree(Long treeId, boolean confirm);

    Long createNode(FactorTreeNodeCreateRequest request);

    void updateNode(Long nodeId, FactorTreeNodeUpdateRequest request);

    void deleteNode(Long nodeId, boolean confirm);

    List<FactorTreeNodeResponse> getTreeNodes(Long treeId);

    List<Long> mountFactors(Long nodeId, FactorTreeFactorMountRequest request);

    void removeFactor(Long nodeId, Long factorId);
}
