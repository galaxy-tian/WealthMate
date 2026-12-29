package com.example.advisor.factor.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.advisor.common.api.PageResult;
import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.factor.dto.FactorTreeFactorMountRequest;
import com.example.advisor.factor.dto.FactorTreeCreateRequest;
import com.example.advisor.factor.dto.FactorTreeNodeCreateRequest;
import com.example.advisor.factor.dto.FactorTreeNodeResponse;
import com.example.advisor.factor.dto.FactorTreeNodeUpdateRequest;
import com.example.advisor.factor.dto.FactorTreeResponse;
import com.example.advisor.factor.dto.FactorTreeUpdateRequest;
import com.example.advisor.factor.entity.Factor;
import com.example.advisor.factor.entity.FactorTree;
import com.example.advisor.factor.entity.FactorTreeNode;
import com.example.advisor.factor.mapper.FactorMapper;
import com.example.advisor.factor.mapper.FactorTreeMapper;
import com.example.advisor.factor.mapper.FactorTreeNodeMapper;
import com.example.advisor.factor.service.FactorTreeService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.LinkedHashSet;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class FactorTreeServiceImpl implements FactorTreeService {

    private final FactorTreeMapper factorTreeMapper;
    private final FactorTreeNodeMapper factorTreeNodeMapper;
    private final FactorMapper factorMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createTree(FactorTreeCreateRequest request) {
        if (!StringUtils.hasText(request.getTreeCode())) {
            throw new BusinessException(400, "treeCode cannot be blank");
        }
        if (!StringUtils.hasText(request.getTreeName())) {
            throw new BusinessException(400, "treeName cannot be blank");
        }

        String treeCode = request.getTreeCode().trim();
        long duplicatedCount = factorTreeMapper.selectCount(new LambdaQueryWrapper<FactorTree>()
                .eq(FactorTree::getTreeCode, treeCode));
        if (duplicatedCount > 0) {
            throw new BusinessException(400, "treeCode already exists");
        }

        FactorTree tree = new FactorTree();
        tree.setTreeCode(treeCode);
        tree.setTreeName(request.getTreeName().trim());
        tree.setSceneCode(trimToNull(request.getSceneCode()));
        tree.setDescription(trimToNull(request.getDescription()));
        tree.setStatus("ACTIVE");
        int insertCount = factorTreeMapper.insert(tree);
        if (insertCount != 1 || tree.getId() == null) {
            throw new BusinessException(500, "因子树创建失败");
        }
        return tree.getId();
    }

    @Override
    public List<FactorTreeResponse> listTrees() {
        return listTrees(null, null, 1, 100).getRecords();
    }

    @Override
    public PageResult<FactorTreeResponse> listTrees(String sceneCode, String status, long pageNo, long pageSize) {
        LambdaQueryWrapper<FactorTree> wrapper = new LambdaQueryWrapper<FactorTree>()
                .orderByAsc(FactorTree::getId);
        if (StringUtils.hasText(sceneCode)) {
            wrapper.eq(FactorTree::getSceneCode, sceneCode);
        }
        if (StringUtils.hasText(status)) {
            wrapper.eq(FactorTree::getStatus, status);
        }
        Page<FactorTree> page = factorTreeMapper.selectPage(new Page<>(Math.max(pageNo, 1), Math.min(Math.max(pageSize, 1), 100)), wrapper);
        return PageResult.<FactorTreeResponse>builder()
                .records(page.getRecords().stream().map(this::toResponse).toList())
                .total(page.getTotal())
                .pageNo(page.getCurrent())
                .pageSize(page.getSize())
                .build();
    }

    @Override
    public FactorTreeResponse getTree(Long treeId) {
        return toResponse(ensureTree(treeId));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateTree(Long treeId, FactorTreeUpdateRequest request) {
        FactorTree tree = ensureTree(treeId);
        if (StringUtils.hasText(request.getTreeName())) {
            tree.setTreeName(request.getTreeName().trim());
        }
        if (StringUtils.hasText(request.getSceneCode())) {
            tree.setSceneCode(request.getSceneCode().trim());
        }
        if (StringUtils.hasText(request.getDescription())) {
            tree.setDescription(request.getDescription().trim());
        }
        if (StringUtils.hasText(request.getStatus())) {
            tree.setStatus(request.getStatus().trim().toUpperCase(Locale.ROOT));
        }
        factorTreeMapper.updateById(tree);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteTree(Long treeId, boolean confirm) {
        ensureTree(treeId);
        Long nodeCount = factorTreeNodeMapper.selectCount(new LambdaQueryWrapper<FactorTreeNode>()
                .eq(FactorTreeNode::getTreeId, treeId));
        if (nodeCount > 0 && !confirm) {
            throw new BusinessException(400, "因子树包含节点，请确认后再删除");
        }
        factorTreeNodeMapper.delete(new LambdaQueryWrapper<FactorTreeNode>().eq(FactorTreeNode::getTreeId, treeId));
        factorTreeMapper.deleteById(treeId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createNode(FactorTreeNodeCreateRequest request) {
        FactorTree tree = factorTreeMapper.selectById(request.getTreeId());
        if (tree == null) {
            throw new BusinessException(404, "因子树不存在");
        }
        if (!StringUtils.hasText(request.getNodeName())) {
            throw new BusinessException(400, "nodeName cannot be blank");
        }
        if (!StringUtils.hasText(request.getNodeType())) {
            throw new BusinessException(400, "nodeType cannot be blank");
        }

        String nodeType = request.getNodeType().trim().toUpperCase(Locale.ROOT);
        if (!"CATEGORY".equals(nodeType) && !"FACTOR".equals(nodeType)) {
            throw new BusinessException(400, "nodeType must be CATEGORY or FACTOR");
        }

        Long parentId = request.getParentId();
        if (parentId != null) {
            FactorTreeNode parentNode = factorTreeNodeMapper.selectById(parentId);
            if (parentNode == null) {
                throw new BusinessException(400, "父节点不存在");
            }
            if (!request.getTreeId().equals(parentNode.getTreeId())) {
                throw new BusinessException(400, "父节点不属于当前因子树");
            }
        }

        Long factorId = request.getFactorId();
        if ("FACTOR".equals(nodeType)) {
            if (factorId == null) {
                throw new BusinessException(400, "nodeType = FACTOR requires factorId");
            }
            Factor factor = factorMapper.selectById(factorId);
            if (factor == null) {
                throw new BusinessException(400, "factorId does not exist");
            }
        } else {
            factorId = null;
        }

        FactorTreeNode node = new FactorTreeNode();
        node.setTreeId(request.getTreeId());
        node.setParentId(parentId);
        node.setNodeName(request.getNodeName().trim());
        node.setNodeType(nodeType);
        node.setFactorId(factorId);
        node.setSortNo(request.getSortNo() == null ? 0 : request.getSortNo());

        int insertCount = factorTreeNodeMapper.insert(node);
        if (insertCount != 1 || node.getId() == null) {
            throw new BusinessException(500, "因子树节点创建失败");
        }
        return node.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateNode(Long nodeId, FactorTreeNodeUpdateRequest request) {
        FactorTreeNode node = ensureNode(nodeId);
        if (StringUtils.hasText(request.getNodeName())) {
            node.setNodeName(request.getNodeName().trim());
        }
        if (request.getSortNo() != null) {
            node.setSortNo(request.getSortNo());
        }
        if (request.getParentId() != null) {
            FactorTreeNode parentNode = ensureNode(request.getParentId());
            if (!node.getTreeId().equals(parentNode.getTreeId())) {
                throw new BusinessException(400, "父节点不属于当前因子树");
            }
            if (nodeId.equals(request.getParentId()) || isDescendant(request.getParentId(), nodeId)) {
                throw new BusinessException(400, "不允许形成循环节点");
            }
            node.setParentId(request.getParentId());
        }
        factorTreeNodeMapper.updateById(node);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteNode(Long nodeId, boolean confirm) {
        FactorTreeNode node = ensureNode(nodeId);
        Long childCount = factorTreeNodeMapper.selectCount(new LambdaQueryWrapper<FactorTreeNode>()
                .eq(FactorTreeNode::getParentId, nodeId));
        if (childCount > 0 && !confirm) {
            throw new BusinessException(400, "节点包含子节点，请确认后再删除");
        }
        deleteNodeAndChildren(node);
    }

    @Override
    public List<FactorTreeNodeResponse> getTreeNodes(Long treeId) {
        FactorTree tree = factorTreeMapper.selectById(treeId);
        if (tree == null) {
            throw new BusinessException(404, "因子树不存在");
        }

        List<FactorTreeNodeResponse> flatNodes = factorTreeNodeMapper.selectTreeNodeList(treeId);
        Map<Long, FactorTreeNodeResponse> nodeMap = new LinkedHashMap<>();
        List<FactorTreeNodeResponse> roots = new ArrayList<>();

        for (FactorTreeNodeResponse node : flatNodes) {
            node.setChildren(new ArrayList<>());
            nodeMap.put(node.getNodeId(), node);
        }

        for (FactorTreeNodeResponse node : flatNodes) {
            if (node.getParentId() == null) {
                roots.add(node);
                continue;
            }
            FactorTreeNodeResponse parentNode = nodeMap.get(node.getParentId());
            if (parentNode != null) {
                parentNode.getChildren().add(node);
            }
        }
        return roots;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public List<Long> mountFactors(Long nodeId, FactorTreeFactorMountRequest request) {
        FactorTreeNode parent = ensureNode(nodeId);
        if ("FACTOR".equalsIgnoreCase(parent.getNodeType())) {
            throw new BusinessException(400, "因子节点下不能继续挂载因子");
        }
        Set<Long> factorIds = new LinkedHashSet<>();
        if (request.getFactorId() != null) {
            factorIds.add(request.getFactorId());
        }
        if (request.getFactorIds() != null) {
            factorIds.addAll(request.getFactorIds());
        }
        if (factorIds.isEmpty()) {
            throw new BusinessException(400, "请选择要挂载的因子");
        }
        List<Long> nodeIds = new ArrayList<>();
        int index = 0;
        for (Long factorId : factorIds) {
            Factor factor = factorMapper.selectById(factorId);
            if (factor == null) {
                throw new BusinessException(400, "factorId不存在: " + factorId);
            }
            Long duplicated = factorTreeNodeMapper.selectCount(new LambdaQueryWrapper<FactorTreeNode>()
                    .eq(FactorTreeNode::getTreeId, parent.getTreeId())
                    .eq(FactorTreeNode::getParentId, nodeId)
                    .eq(FactorTreeNode::getNodeType, "FACTOR")
                    .eq(FactorTreeNode::getFactorId, factorId));
            if (duplicated > 0) {
                continue;
            }
            FactorTreeNode node = new FactorTreeNode();
            node.setTreeId(parent.getTreeId());
            node.setParentId(nodeId);
            node.setNodeName(factor.getFactorName());
            node.setNodeType("FACTOR");
            node.setFactorId(factorId);
            node.setSortNo(index++);
            factorTreeNodeMapper.insert(node);
            nodeIds.add(node.getId());
        }
        return nodeIds;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void removeFactor(Long nodeId, Long factorId) {
        ensureNode(nodeId);
        factorTreeNodeMapper.delete(new LambdaQueryWrapper<FactorTreeNode>()
                .eq(FactorTreeNode::getParentId, nodeId)
                .eq(FactorTreeNode::getNodeType, "FACTOR")
                .eq(FactorTreeNode::getFactorId, factorId));
    }

    private FactorTreeResponse toResponse(FactorTree tree) {
        FactorTreeResponse response = new FactorTreeResponse();
        response.setTreeId(tree.getId());
        response.setTreeCode(tree.getTreeCode());
        response.setTreeName(tree.getTreeName());
        response.setSceneCode(tree.getSceneCode());
        response.setDescription(tree.getDescription());
        response.setStatus(tree.getStatus());
        return response;
    }

    private FactorTree ensureTree(Long treeId) {
        FactorTree tree = factorTreeMapper.selectById(treeId);
        if (tree == null) {
            throw new BusinessException(404, "因子树不存在");
        }
        return tree;
    }

    private FactorTreeNode ensureNode(Long nodeId) {
        FactorTreeNode node = factorTreeNodeMapper.selectById(nodeId);
        if (node == null) {
            throw new BusinessException(404, "因子树节点不存在");
        }
        return node;
    }

    private boolean isDescendant(Long candidateParentId, Long nodeId) {
        Long currentId = candidateParentId;
        while (currentId != null) {
            if (currentId.equals(nodeId)) {
                return true;
            }
            FactorTreeNode current = factorTreeNodeMapper.selectById(currentId);
            currentId = current == null ? null : current.getParentId();
        }
        return false;
    }

    private void deleteNodeAndChildren(FactorTreeNode node) {
        List<FactorTreeNode> children = factorTreeNodeMapper.selectList(new LambdaQueryWrapper<FactorTreeNode>()
                .eq(FactorTreeNode::getParentId, node.getId()));
        for (FactorTreeNode child : children) {
            deleteNodeAndChildren(child);
        }
        factorTreeNodeMapper.deleteById(node.getId());
    }

    private String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }
}
