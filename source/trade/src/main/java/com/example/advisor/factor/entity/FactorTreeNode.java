package com.example.advisor.factor.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("factor_tree_node")
public class FactorTreeNode {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long treeId;
    private Long parentId;
    private String nodeName;
    private String nodeType;
    private Long factorId;
    private Integer sortNo;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
