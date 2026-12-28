package com.example.advisor.factor.dto;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

@Data
public class FactorTreeNodeResponse {

    private Long nodeId;
    private Long treeId;
    private Long parentId;
    private String nodeName;
    private String nodeType;
    private Long factorId;
    private String factorCode;
    private String factorName;
    private Integer sortNo;
    private List<FactorTreeNodeResponse> children = new ArrayList<>();
}
