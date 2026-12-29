package com.example.advisor.portfolio.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.advisor.portfolio.dto.ProductApprovalResponse;
import com.example.advisor.portfolio.entity.ProductApproval;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface ProductApprovalMapper extends BaseMapper<ProductApproval> {

    List<ProductApprovalResponse> selectApprovalList(@Param("productId") Long productId);

    List<ProductApprovalResponse> selectAuditList(@Param("status") String status, @Param("keyword") String keyword);

    ProductApprovalResponse selectAuditDetail(@Param("approvalId") Long approvalId);
}
