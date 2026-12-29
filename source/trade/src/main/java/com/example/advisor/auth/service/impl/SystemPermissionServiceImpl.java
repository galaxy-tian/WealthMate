package com.example.advisor.auth.service.impl;

import com.example.advisor.common.util.SearchText;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.advisor.auth.dto.StatusUpdateRequest;
import com.example.advisor.auth.dto.SysPermissionQueryRequest;
import com.example.advisor.auth.dto.SysPermissionSaveRequest;
import com.example.advisor.auth.entity.SysPermission;
import com.example.advisor.auth.mapper.SysPermissionMapper;
import com.example.advisor.auth.service.SystemPermissionService;
import com.example.advisor.common.api.PageResult;
import com.example.advisor.common.exception.BusinessException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
public class SystemPermissionServiceImpl implements SystemPermissionService {

    private final SysPermissionMapper sysPermissionMapper;

    @Override
    public PageResult<SysPermission> searchPermissions(SysPermissionQueryRequest request) {
        Page<SysPermission> page = sysPermissionMapper.selectPage(
                new Page<>(request.getPageNo(), request.getPageSize()),
                buildQuery(request)
        );
        return PageResult.<SysPermission>builder()
                .records(page.getRecords())
                .total(page.getTotal())
                .pageNo(page.getCurrent())
                .pageSize(page.getSize())
                .build();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createPermission(SysPermissionSaveRequest request) {
        ensurePermissionCodeUnique(request.getPermissionCode(), null);
        SysPermission permission = new SysPermission();
        fillPermission(permission, request);
        sysPermissionMapper.insert(permission);
        return permission.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updatePermission(Long id, SysPermissionSaveRequest request) {
        SysPermission permission = sysPermissionMapper.selectById(id);
        if (permission == null) {
            throw new BusinessException(404, "权限不存在");
        }
        ensurePermissionCodeUnique(request.getPermissionCode(), id);
        fillPermission(permission, request);
        sysPermissionMapper.updateById(permission);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateStatus(Long id, StatusUpdateRequest request) {
        SysPermission permission = sysPermissionMapper.selectById(id);
        if (permission == null) {
            throw new BusinessException(404, "权限不存在");
        }
        permission.setStatus(request.getStatus());
        sysPermissionMapper.updateById(permission);
    }

    private QueryWrapper<SysPermission> buildQuery(SysPermissionQueryRequest request) {
        QueryWrapper<SysPermission> wrapper = new QueryWrapper<>();
        if (StringUtils.hasText(request.getKeyword())) {
            wrapper.and(w -> w.like("permission_code", SearchText.likeLiteral(request.getKeyword()))
                    .or()
                    .like("permission_name", SearchText.likeLiteral(request.getKeyword())));
        }
        if (StringUtils.hasText(request.getPermissionType())) {
            wrapper.eq("permission_type", request.getPermissionType());
        }
        if (request.getStatus() != null) {
            wrapper.eq("status", request.getStatus());
        }
        wrapper.orderByDesc("id");
        return wrapper;
    }

    private void ensurePermissionCodeUnique(String permissionCode, Long excludeId) {
        QueryWrapper<SysPermission> wrapper = new QueryWrapper<SysPermission>().eq("permission_code", permissionCode);
        if (excludeId != null) {
            wrapper.ne("id", excludeId);
        }
        if (sysPermissionMapper.selectCount(wrapper) > 0) {
            throw new BusinessException(400, "权限编码已存在");
        }
    }

    private void fillPermission(SysPermission permission, SysPermissionSaveRequest request) {
        permission.setPermissionCode(request.getPermissionCode());
        permission.setPermissionName(request.getPermissionName());
        permission.setPermissionType(request.getPermissionType());
        permission.setPath(request.getPath());
        permission.setRequestMethod(request.getRequestMethod());
        permission.setStatus(request.getStatus() == null ? 1 : request.getStatus());
    }
}
