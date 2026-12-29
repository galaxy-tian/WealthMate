package com.example.advisor.auth.service.impl;

import com.example.advisor.common.util.SearchText;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.advisor.auth.dto.AssignMenusRequest;
import com.example.advisor.auth.dto.AssignPermissionsRequest;
import com.example.advisor.auth.dto.StatusUpdateRequest;
import com.example.advisor.auth.dto.SysRoleQueryRequest;
import com.example.advisor.auth.dto.SysRoleResponse;
import com.example.advisor.auth.dto.SysRoleSaveRequest;
import com.example.advisor.auth.entity.SysRole;
import com.example.advisor.auth.entity.SysRoleMenu;
import com.example.advisor.auth.entity.SysRolePermission;
import com.example.advisor.auth.mapper.SysRoleMapper;
import com.example.advisor.auth.mapper.SysRoleMenuMapper;
import com.example.advisor.auth.mapper.SysRolePermissionMapper;
import com.example.advisor.auth.service.SystemRoleService;
import com.example.advisor.common.api.PageResult;
import com.example.advisor.common.exception.BusinessException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class SystemRoleServiceImpl implements SystemRoleService {

    private final SysRoleMapper sysRoleMapper;
    private final SysRoleMenuMapper sysRoleMenuMapper;
    private final SysRolePermissionMapper sysRolePermissionMapper;

    @Override
    public PageResult<SysRoleResponse> searchRoles(SysRoleQueryRequest request) {
        Page<SysRole> page = sysRoleMapper.selectPage(
                new Page<>(request.getPageNo(), request.getPageSize()),
                buildQuery(request)
        );
        return PageResult.<SysRoleResponse>builder()
                .records(page.getRecords().stream().map(this::toResponse).toList())
                .total(page.getTotal())
                .pageNo(page.getCurrent())
                .pageSize(page.getSize())
                .build();
    }

    @Override
    public SysRoleResponse getRole(Long id) {
        SysRole role = sysRoleMapper.selectById(id);
        if (role == null) {
            throw new BusinessException(404, "角色不存在");
        }
        return toResponse(role);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createRole(SysRoleSaveRequest request) {
        ensureRoleCodeUnique(request.getRoleCode(), null);
        SysRole role = new SysRole();
        role.setRoleCode(request.getRoleCode());
        role.setRoleName(request.getRoleName());
        role.setStatus(request.getStatus() == null ? 1 : request.getStatus());
        role.setRemark(request.getRemark());
        sysRoleMapper.insert(role);
        return role.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateRole(Long id, SysRoleSaveRequest request) {
        SysRole role = sysRoleMapper.selectById(id);
        if (role == null) {
            throw new BusinessException(404, "角色不存在");
        }
        ensureRoleCodeUnique(request.getRoleCode(), id);
        role.setRoleCode(request.getRoleCode());
        role.setRoleName(request.getRoleName());
        role.setStatus(request.getStatus() == null ? role.getStatus() : request.getStatus());
        role.setRemark(request.getRemark());
        sysRoleMapper.updateById(role);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateStatus(Long id, StatusUpdateRequest request) {
        SysRole role = sysRoleMapper.selectById(id);
        if (role == null) {
            throw new BusinessException(404, "角色不存在");
        }
        role.setStatus(request.getStatus());
        sysRoleMapper.updateById(role);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void assignMenus(Long id, AssignMenusRequest request) {
        if (sysRoleMapper.selectById(id) == null) {
            throw new BusinessException(404, "角色不存在");
        }
        sysRoleMenuMapper.delete(new LambdaQueryWrapper<SysRoleMenu>().eq(SysRoleMenu::getRoleId, id));
        if (CollectionUtils.isEmpty(request.getMenuIds())) {
            return;
        }
        for (Long menuId : request.getMenuIds()) {
            SysRoleMenu relation = new SysRoleMenu();
            relation.setRoleId(id);
            relation.setMenuId(menuId);
            sysRoleMenuMapper.insert(relation);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void assignPermissions(Long id, AssignPermissionsRequest request) {
        if (sysRoleMapper.selectById(id) == null) {
            throw new BusinessException(404, "角色不存在");
        }
        sysRolePermissionMapper.delete(new LambdaQueryWrapper<SysRolePermission>().eq(SysRolePermission::getRoleId, id));
        if (CollectionUtils.isEmpty(request.getPermissionIds())) {
            return;
        }
        for (Long permissionId : request.getPermissionIds()) {
            SysRolePermission relation = new SysRolePermission();
            relation.setRoleId(id);
            relation.setPermissionId(permissionId);
            sysRolePermissionMapper.insert(relation);
        }
    }

    private QueryWrapper<SysRole> buildQuery(SysRoleQueryRequest request) {
        QueryWrapper<SysRole> wrapper = new QueryWrapper<>();
        if (StringUtils.hasText(request.getKeyword())) {
            wrapper.and(w -> w.like("role_code", SearchText.likeLiteral(request.getKeyword()))
                    .or()
                    .like("role_name", SearchText.likeLiteral(request.getKeyword())));
        }
        if (StringUtils.hasText(request.getRoleCode())) {
            wrapper.like("role_code", SearchText.likeLiteral(request.getRoleCode()));
        }
        if (StringUtils.hasText(request.getRoleName())) {
            wrapper.like("role_name", SearchText.likeLiteral(request.getRoleName()));
        }
        if (request.getStatus() != null) {
            wrapper.eq("status", request.getStatus());
        }
        wrapper.orderByDesc("id");
        return wrapper;
    }

    private void ensureRoleCodeUnique(String roleCode, Long excludeId) {
        LambdaQueryWrapper<SysRole> wrapper = new LambdaQueryWrapper<SysRole>().eq(SysRole::getRoleCode, roleCode);
        if (excludeId != null) {
            wrapper.ne(SysRole::getId, excludeId);
        }
        if (sysRoleMapper.selectCount(wrapper) > 0) {
            throw new BusinessException(400, "角色编码已存在");
        }
    }

    private SysRoleResponse toResponse(SysRole role) {
        List<Long> menuIds = sysRoleMenuMapper.selectList(
                new LambdaQueryWrapper<SysRoleMenu>().eq(SysRoleMenu::getRoleId, role.getId())
        ).stream().map(SysRoleMenu::getMenuId).toList();
        List<Long> permissionIds = sysRolePermissionMapper.selectList(
                new LambdaQueryWrapper<SysRolePermission>().eq(SysRolePermission::getRoleId, role.getId())
        ).stream().map(SysRolePermission::getPermissionId).toList();

        return SysRoleResponse.builder()
                .id(role.getId())
                .roleCode(role.getRoleCode())
                .roleName(role.getRoleName())
                .status(role.getStatus())
                .remark(role.getRemark())
                .menuIds(new ArrayList<>(menuIds))
                .permissionIds(new ArrayList<>(permissionIds))
                .createdAt(role.getCreatedAt())
                .updatedAt(role.getUpdatedAt())
                .build();
    }
}
