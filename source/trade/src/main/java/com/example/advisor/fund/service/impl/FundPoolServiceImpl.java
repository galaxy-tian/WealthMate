package com.example.advisor.fund.service.impl;

import com.example.advisor.common.util.SearchText;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.advisor.common.api.PageResult;
import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.fund.dto.FundPoolAuditQueryRequest;
import com.example.advisor.fund.dto.FundPoolAuditRequest;
import com.example.advisor.fund.dto.FundPoolAuditResponse;
import com.example.advisor.fund.dto.FundPoolInRequest;
import com.example.advisor.fund.dto.FundPoolOutRequest;
import com.example.advisor.fund.dto.FundPoolQueryRequest;
import com.example.advisor.fund.dto.FundPoolResponse;
import com.example.advisor.fund.entity.Fund;
import com.example.advisor.fund.entity.FundPool;
import com.example.advisor.fund.entity.FundPoolAudit;
import com.example.advisor.fund.mapper.FundMapper;
import com.example.advisor.fund.mapper.FundPoolAuditMapper;
import com.example.advisor.fund.mapper.FundPoolMapper;
import com.example.advisor.fund.service.FundPoolService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class FundPoolServiceImpl implements FundPoolService {

    private static final String PENDING_IN = "PENDING_IN";
    private static final String IN_POOL = "IN_POOL";
    private static final String PENDING_OUT = "PENDING_OUT";
    private static final String OUT_POOL = "OUT_POOL";
    private static final String REJECTED = "REJECTED";
    private static final String APPROVED = "APPROVED";

    private final FundPoolMapper fundPoolMapper;
    private final FundPoolAuditMapper fundPoolAuditMapper;
    private final FundMapper fundMapper;

    @Override
    public PageResult<FundPoolResponse> searchPools(FundPoolQueryRequest request) {
        Page<FundPool> page = fundPoolMapper.selectPage(
                new Page<>(normalizePageNo(request.getPageNo()), normalizePageSize(request.getPageSize())),
                buildPoolQuery(request)
        );
        return PageResult.<FundPoolResponse>builder()
                .records(page.getRecords().stream().map(this::toPoolResponse).toList())
                .total(page.getTotal())
                .pageNo(page.getCurrent())
                .pageSize(page.getSize())
                .build();
    }

    @Override
    public FundPoolResponse getPool(Long id) {
        return toPoolResponse(getExistingPool(id));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long applyIn(FundPoolInRequest request) {
        ensureFundExists(request.getFundId());
        FundPool pool = fundPoolMapper.selectOne(new LambdaQueryWrapper<FundPool>()
                .eq(FundPool::getFundId, request.getFundId())
                .last("LIMIT 1"));
        if (pool != null && List.of(PENDING_IN, IN_POOL, PENDING_OUT).contains(pool.getPoolStatus())) {
            throw new BusinessException(400, "基金已在备选库流程中，不能重复入库");
        }
        if (pool == null) {
            pool = new FundPool();
            pool.setFundId(request.getFundId());
            pool.setCreatedBy(request.getCreatedBy());
            pool.setPoolStatus(PENDING_IN);
            pool.setInReason(request.getInReason());
            fundPoolMapper.insert(pool);
        } else {
            pool.setPoolStatus(PENDING_IN);
            pool.setInReason(request.getInReason());
            pool.setOutReason(null);
            pool.setCreatedBy(request.getCreatedBy());
            fundPoolMapper.updateById(pool);
        }
        createPendingAudit(pool.getId(), "IN", request.getCreatedBy(), request.getInReason());
        return pool.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long applyOut(FundPoolOutRequest request) {
        ensureFundExists(request.getFundId());
        FundPool pool = fundPoolMapper.selectOne(new LambdaQueryWrapper<FundPool>()
                .eq(FundPool::getFundId, request.getFundId())
                .last("LIMIT 1"));
        if (pool == null || !IN_POOL.equals(pool.getPoolStatus())) {
            throw new BusinessException(400, "基金未在备选库中，不能申请出库");
        }
        pool.setPoolStatus(PENDING_OUT);
        pool.setOutReason(request.getOutReason());
        fundPoolMapper.updateById(pool);
        createPendingAudit(pool.getId(), "OUT", request.getCreatedBy(), request.getOutReason());
        return pool.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void audit(Long id, FundPoolAuditRequest request) {
        FundPool pool = getExistingPool(id);
        String auditType = request.getAuditType().trim().toUpperCase();
        String auditStatus = request.getAuditStatus().trim().toUpperCase();
        if (!List.of("IN", "OUT").contains(auditType)) {
            throw new BusinessException(400, "审批类型只能是 IN 或 OUT");
        }
        if (!List.of(APPROVED, REJECTED).contains(auditStatus)) {
            throw new BusinessException(400, "审批状态只能是 APPROVED 或 REJECTED");
        }
        validatePendingStatus(pool, auditType);
        FundPoolAudit audit = latestPendingAudit(id, auditType);
        if (audit == null) {
            audit = new FundPoolAudit();
            audit.setFundPoolId(id);
            audit.setAuditType(auditType);
        }
        audit.setAuditStatus(auditStatus);
        audit.setAuditorId(request.getAuditorId());
        audit.setAuditOpinion(request.getAuditOpinion());
        audit.setAuditTime(LocalDateTime.now());
        if (audit.getId() == null) {
            fundPoolAuditMapper.insert(audit);
        } else {
            fundPoolAuditMapper.updateById(audit);
        }

        if (APPROVED.equals(auditStatus)) {
            pool.setPoolStatus("IN".equals(auditType) ? IN_POOL : OUT_POOL);
        } else {
            pool.setPoolStatus("OUT".equals(auditType) ? IN_POOL : REJECTED);
        }
        fundPoolMapper.updateById(pool);
    }

    @Override
    public PageResult<FundPoolAuditResponse> searchAudits(FundPoolAuditQueryRequest request) {
        Page<FundPoolAudit> page = fundPoolAuditMapper.selectPage(
                new Page<>(normalizePageNo(request.getPageNo()), normalizePageSize(request.getPageSize())),
                buildAuditQuery(request)
        );
        return PageResult.<FundPoolAuditResponse>builder()
                .records(page.getRecords().stream().map(this::toAuditResponse).toList())
                .total(page.getTotal())
                .pageNo(page.getCurrent())
                .pageSize(page.getSize())
                .build();
    }

    private QueryWrapper<FundPool> buildPoolQuery(FundPoolQueryRequest request) {
        QueryWrapper<FundPool> wrapper = new QueryWrapper<>();
        if (request.getFundId() != null) {
            wrapper.eq("fund_id", request.getFundId());
        }
        if (StringUtils.hasText(request.getPoolStatus())) {
            wrapper.eq("pool_status", request.getPoolStatus());
        }
        if (StringUtils.hasText(request.getKeyword())) {
            String keyword = request.getKeyword().trim();
            List<Long> fundIds = fundMapper.selectList(new LambdaQueryWrapper<Fund>()
                            .like(Fund::getFundCode, SearchText.likeLiteral(keyword))
                            .or()
                            .like(Fund::getFundName, SearchText.likeLiteral(keyword)))
                    .stream()
                    .map(Fund::getId)
                    .toList();
            if (fundIds.isEmpty()) {
                wrapper.eq("fund_id", -1L);
            } else {
                wrapper.in("fund_id", fundIds);
            }
        }
        wrapper.orderByDesc("id");
        return wrapper;
    }

    private QueryWrapper<FundPoolAudit> buildAuditQuery(FundPoolAuditQueryRequest request) {
        QueryWrapper<FundPoolAudit> wrapper = new QueryWrapper<>();
        if (request.getFundPoolId() != null) {
            wrapper.eq("fund_pool_id", request.getFundPoolId());
        }
        if (StringUtils.hasText(request.getAuditType())) {
            wrapper.eq("audit_type", request.getAuditType());
        }
        if (StringUtils.hasText(request.getAuditStatus())) {
            wrapper.eq("audit_status", request.getAuditStatus());
        }
        wrapper.orderByDesc("id");
        return wrapper;
    }

    private void createPendingAudit(Long poolId, String auditType, Long operatorId, String opinion) {
        FundPoolAudit audit = new FundPoolAudit();
        audit.setFundPoolId(poolId);
        audit.setAuditType(auditType);
        audit.setAuditStatus("PENDING");
        audit.setAuditorId(operatorId);
        audit.setAuditOpinion(opinion);
        fundPoolAuditMapper.insert(audit);
    }

    private FundPoolAudit latestPendingAudit(Long poolId, String auditType) {
        return fundPoolAuditMapper.selectOne(new LambdaQueryWrapper<FundPoolAudit>()
                .eq(FundPoolAudit::getFundPoolId, poolId)
                .eq(FundPoolAudit::getAuditType, auditType)
                .eq(FundPoolAudit::getAuditStatus, "PENDING")
                .orderByDesc(FundPoolAudit::getId)
                .last("LIMIT 1"));
    }

    private void validatePendingStatus(FundPool pool, String auditType) {
        if ("IN".equals(auditType) && !PENDING_IN.equals(pool.getPoolStatus())) {
            throw new BusinessException(400, "当前基金备选库状态不允许入库审批");
        }
        if ("OUT".equals(auditType) && !PENDING_OUT.equals(pool.getPoolStatus())) {
            throw new BusinessException(400, "当前基金备选库状态不允许出库审批");
        }
    }

    private FundPool getExistingPool(Long id) {
        FundPool pool = fundPoolMapper.selectById(id);
        if (pool == null) {
            throw new BusinessException(404, "基金备选库记录不存在");
        }
        return pool;
    }

    private void ensureFundExists(Long fundId) {
        if (fundMapper.selectById(fundId) == null) {
            throw new BusinessException(404, "基金不存在");
        }
    }

    private FundPoolResponse toPoolResponse(FundPool pool) {
        Fund fund = fundMapper.selectById(pool.getFundId());
        FundPoolResponse response = new FundPoolResponse();
        response.setPoolId(pool.getId());
        response.setFundId(pool.getFundId());
        response.setFundCode(fund == null ? null : fund.getFundCode());
        response.setFundName(fund == null ? null : fund.getFundName());
        response.setFundType(fund == null ? null : fund.getFundType());
        response.setRiskLevel(fund == null ? null : fund.getRiskLevel());
        response.setPoolStatus(pool.getPoolStatus());
        response.setInReason(pool.getInReason());
        response.setOutReason(pool.getOutReason());
        response.setCreatedBy(pool.getCreatedBy());
        response.setCreatedAt(pool.getCreatedAt());
        response.setUpdatedAt(pool.getUpdatedAt());
        return response;
    }

    private FundPoolAuditResponse toAuditResponse(FundPoolAudit audit) {
        FundPoolAuditResponse response = new FundPoolAuditResponse();
        response.setAuditId(audit.getId());
        response.setFundPoolId(audit.getFundPoolId());
        response.setAuditType(audit.getAuditType());
        response.setAuditStatus(audit.getAuditStatus());
        response.setAuditorId(audit.getAuditorId());
        response.setAuditOpinion(audit.getAuditOpinion());
        response.setAuditTime(audit.getAuditTime());
        response.setCreatedAt(audit.getCreatedAt());
        return response;
    }

    private long normalizePageNo(Integer pageNo) {
        return pageNo == null || pageNo < 1 ? 1 : pageNo;
    }

    private long normalizePageSize(Integer pageSize) {
        return pageSize == null || pageSize < 1 ? 10 : Math.min(pageSize, 200);
    }
}
