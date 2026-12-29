package com.example.advisor.fund.service.impl;

import com.example.advisor.common.util.SearchText;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.advisor.common.api.PageResult;
import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.fund.dto.FundAnnouncementQueryRequest;
import com.example.advisor.fund.dto.FundAnnouncementResponse;
import com.example.advisor.fund.dto.FundAnnouncementSaveRequest;
import com.example.advisor.fund.entity.Fund;
import com.example.advisor.fund.entity.FundAnnouncement;
import com.example.advisor.fund.mapper.FundAnnouncementMapper;
import com.example.advisor.fund.mapper.FundMapper;
import com.example.advisor.fund.service.FundAnnouncementService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
public class FundAnnouncementServiceImpl implements FundAnnouncementService {

    private final FundAnnouncementMapper fundAnnouncementMapper;
    private final FundMapper fundMapper;

    @Override
    public PageResult<FundAnnouncementResponse> searchAnnouncements(FundAnnouncementQueryRequest request) {
        Page<FundAnnouncement> page = fundAnnouncementMapper.selectPage(
                new Page<>(normalizePageNo(request.getPageNo()), normalizePageSize(request.getPageSize())),
                buildQuery(request)
        );
        return PageResult.<FundAnnouncementResponse>builder()
                .records(page.getRecords().stream().map(this::toResponse).toList())
                .total(page.getTotal())
                .pageNo(page.getCurrent())
                .pageSize(page.getSize())
                .build();
    }

    @Override
    public FundAnnouncementResponse getAnnouncement(Long id) {
        FundAnnouncement announcement = getExistingAnnouncement(id);
        return toResponse(announcement);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createAnnouncement(FundAnnouncementSaveRequest request) {
        ensureFundExists(request.getFundId());
        FundAnnouncement announcement = new FundAnnouncement();
        fillAnnouncement(announcement, request);
        fundAnnouncementMapper.insert(announcement);
        return announcement.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateAnnouncement(Long id, FundAnnouncementSaveRequest request) {
        FundAnnouncement announcement = getExistingAnnouncement(id);
        ensureFundExists(request.getFundId());
        fillAnnouncement(announcement, request);
        fundAnnouncementMapper.updateById(announcement);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateStatus(Long id, String status) {
        FundAnnouncement announcement = getExistingAnnouncement(id);
        if (!StringUtils.hasText(status)) {
            throw new BusinessException(400, "公告状态不能为空");
        }
        announcement.setStatus(status);
        fundAnnouncementMapper.updateById(announcement);
    }

    private QueryWrapper<FundAnnouncement> buildQuery(FundAnnouncementQueryRequest request) {
        QueryWrapper<FundAnnouncement> wrapper = new QueryWrapper<>();
        if (request.getFundId() != null) {
            wrapper.eq("fund_id", request.getFundId());
        }
        if (StringUtils.hasText(request.getAnnouncementType())) {
            wrapper.eq("announcement_type", request.getAnnouncementType());
        }
        if (StringUtils.hasText(request.getKeyword())) {
            wrapper.and(w -> w.like("title", SearchText.likeLiteral(request.getKeyword())).or().like("content", SearchText.likeLiteral(request.getKeyword())));
        }
        if (StringUtils.hasText(request.getStatus())) {
            wrapper.eq("status", request.getStatus());
        }
        if (request.getStartDate() != null) {
            wrapper.ge("publish_date", request.getStartDate());
        }
        if (request.getEndDate() != null) {
            wrapper.le("publish_date", request.getEndDate());
        }
        wrapper.orderByDesc("publish_date").orderByDesc("id");
        return wrapper;
    }

    private FundAnnouncement getExistingAnnouncement(Long id) {
        FundAnnouncement announcement = fundAnnouncementMapper.selectById(id);
        if (announcement == null) {
            throw new BusinessException(404, "基金公告不存在");
        }
        return announcement;
    }

    private void ensureFundExists(Long fundId) {
        if (fundMapper.selectById(fundId) == null) {
            throw new BusinessException(404, "基金不存在");
        }
    }

    private void fillAnnouncement(FundAnnouncement announcement, FundAnnouncementSaveRequest request) {
        announcement.setFundId(request.getFundId());
        announcement.setTitle(request.getTitle());
        announcement.setAnnouncementType(request.getAnnouncementType());
        announcement.setPublishDate(request.getPublishDate());
        announcement.setContent(request.getContent());
        announcement.setSourceUrl(request.getSourceUrl());
        announcement.setStatus(StringUtils.hasText(request.getStatus()) ? request.getStatus() : "ACTIVE");
    }

    private FundAnnouncementResponse toResponse(FundAnnouncement announcement) {
        Fund fund = fundMapper.selectById(announcement.getFundId());
        FundAnnouncementResponse response = new FundAnnouncementResponse();
        response.setAnnouncementId(announcement.getId());
        response.setFundId(announcement.getFundId());
        response.setFundCode(fund == null ? null : fund.getFundCode());
        response.setFundName(fund == null ? null : fund.getFundName());
        response.setTitle(announcement.getTitle());
        response.setAnnouncementType(announcement.getAnnouncementType());
        response.setPublishDate(announcement.getPublishDate());
        response.setContent(announcement.getContent());
        response.setSourceUrl(announcement.getSourceUrl());
        response.setStatus(announcement.getStatus());
        response.setCreatedAt(announcement.getCreatedAt());
        return response;
    }

    private long normalizePageNo(Integer pageNo) {
        return pageNo == null || pageNo < 1 ? 1 : pageNo;
    }

    private long normalizePageSize(Integer pageSize) {
        return pageSize == null || pageSize < 1 ? 10 : Math.min(pageSize, 200);
    }
}
