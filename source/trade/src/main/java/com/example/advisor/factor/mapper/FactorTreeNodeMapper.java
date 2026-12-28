package com.example.advisor.factor.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.advisor.factor.dto.FactorTreeNodeResponse;
import com.example.advisor.factor.entity.FactorTreeNode;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface FactorTreeNodeMapper extends BaseMapper<FactorTreeNode> {

    List<FactorTreeNodeResponse> selectTreeNodeList(@Param("treeId") Long treeId);
}
