package com.example.advisor.factor.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.factor.dto.FactorTreeCreateRequest;
import com.example.advisor.factor.dto.FactorTreeNodeCreateRequest;
import com.example.advisor.factor.dto.FactorTreeNodeResponse;
import com.example.advisor.factor.dto.FactorTreeResponse;
import com.example.advisor.factor.entity.Factor;
import com.example.advisor.factor.entity.FactorTree;
import com.example.advisor.factor.entity.FactorTreeNode;
import com.example.advisor.factor.mapper.FactorMapper;
import com.example.advisor.factor.mapper.FactorTreeMapper;
import com.example.advisor.factor.mapper.FactorTreeNodeMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FactorTreeServiceImplTest {

    @Mock
    private FactorTreeMapper factorTreeMapper;
    @Mock
    private FactorTreeNodeMapper factorTreeNodeMapper;
    @Mock
    private FactorMapper factorMapper;

    @InjectMocks
    private FactorTreeServiceImpl factorTreeService;

    @Test
    void createTreeSuccess() {
        FactorTreeCreateRequest request = new FactorTreeCreateRequest();
        request.setTreeCode("TREE_001");
        request.setTreeName("选基因子树");

        when(factorTreeMapper.selectCount(any())).thenReturn(0L);
        when(factorTreeMapper.insert(any(FactorTree.class))).thenAnswer(invocation -> {
            FactorTree tree = invocation.getArgument(0);
            tree.setId(1L);
            return 1;
        });

        Long treeId = factorTreeService.createTree(request);

        assertEquals(1L, treeId);
        ArgumentCaptor<FactorTree> captor = ArgumentCaptor.forClass(FactorTree.class);
        verify(factorTreeMapper).insert(captor.capture());
        assertEquals("ACTIVE", captor.getValue().getStatus());
    }

    @Test
    void createTreeDuplicateCodeThrowsBusinessException() {
        FactorTreeCreateRequest request = new FactorTreeCreateRequest();
        request.setTreeCode("TREE_001");
        request.setTreeName("重复树");

        when(factorTreeMapper.selectCount(any())).thenReturn(1L);

        BusinessException exception = assertThrows(BusinessException.class, () -> factorTreeService.createTree(request));

        assertEquals(400, exception.getCode());
    }

    @Test
    void createCategoryNodeSuccess() {
        FactorTree tree = new FactorTree();
        tree.setId(1L);

        FactorTreeNodeCreateRequest request = new FactorTreeNodeCreateRequest();
        request.setTreeId(1L);
        request.setNodeName("收益能力");
        request.setNodeType("CATEGORY");
        request.setSortNo(1);

        when(factorTreeMapper.selectById(1L)).thenReturn(tree);
        when(factorTreeNodeMapper.insert(any(FactorTreeNode.class))).thenAnswer(invocation -> {
            FactorTreeNode node = invocation.getArgument(0);
            node.setId(10L);
            return 1;
        });

        Long nodeId = factorTreeService.createNode(request);

        assertEquals(10L, nodeId);
    }

    @Test
    void createFactorNodeSuccess() {
        FactorTree tree = new FactorTree();
        tree.setId(1L);
        Factor factor = new Factor();
        factor.setId(2L);

        FactorTreeNodeCreateRequest request = new FactorTreeNodeCreateRequest();
        request.setTreeId(1L);
        request.setNodeName("综合评分");
        request.setNodeType("FACTOR");
        request.setFactorId(2L);
        request.setSortNo(2);

        when(factorTreeMapper.selectById(1L)).thenReturn(tree);
        when(factorMapper.selectById(2L)).thenReturn(factor);
        when(factorTreeNodeMapper.insert(any(FactorTreeNode.class))).thenAnswer(invocation -> {
            FactorTreeNode node = invocation.getArgument(0);
            node.setId(20L);
            return 1;
        });

        Long nodeId = factorTreeService.createNode(request);

        assertEquals(20L, nodeId);
    }

    @Test
    void createNodeWithInvalidNodeTypeThrowsBusinessException() {
        FactorTree tree = new FactorTree();
        tree.setId(1L);

        FactorTreeNodeCreateRequest request = new FactorTreeNodeCreateRequest();
        request.setTreeId(1L);
        request.setNodeName("非法节点");
        request.setNodeType("INVALID");
        request.setSortNo(1);

        when(factorTreeMapper.selectById(1L)).thenReturn(tree);

        BusinessException exception = assertThrows(BusinessException.class, () -> factorTreeService.createNode(request));

        assertEquals(400, exception.getCode());
    }

    @Test
    void getTreeNodesSuccess() {
        FactorTree tree = new FactorTree();
        tree.setId(1L);

        FactorTreeNodeResponse root = new FactorTreeNodeResponse();
        root.setNodeId(1L);
        root.setTreeId(1L);
        root.setNodeName("收益能力");

        FactorTreeNodeResponse child = new FactorTreeNodeResponse();
        child.setNodeId(2L);
        child.setTreeId(1L);
        child.setParentId(1L);
        child.setNodeName("近一年收益率");

        when(factorTreeMapper.selectById(1L)).thenReturn(tree);
        when(factorTreeNodeMapper.selectTreeNodeList(1L)).thenReturn(List.of(root, child));

        List<FactorTreeNodeResponse> result = factorTreeService.getTreeNodes(1L);

        assertEquals(1, result.size());
        assertEquals(1, result.get(0).getChildren().size());
        assertNotNull(result.get(0).getChildren().get(0));
    }

    @Test
    void listTreesSuccess() {
        FactorTree tree = new FactorTree();
        tree.setId(1L);
        tree.setTreeCode("TREE_001");
        tree.setTreeName("选基因子树");
        tree.setStatus("ACTIVE");

        Page<FactorTree> page = new Page<>(1, 100);
        page.setTotal(1);
        page.setRecords(List.of(tree));
        when(factorTreeMapper.selectPage(any(Page.class), any())).thenReturn(page);

        List<FactorTreeResponse> result = factorTreeService.listTrees();

        assertEquals(1, result.size());
        assertEquals("TREE_001", result.get(0).getTreeCode());
    }
}
