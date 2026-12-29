package com.example.advisor.auth.service.impl;

import com.example.advisor.common.util.SearchText;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.advisor.auth.dto.AssignRolesRequest;
import com.example.advisor.auth.dto.StatusUpdateRequest;
import com.example.advisor.auth.dto.SysUserQueryRequest;
import com.example.advisor.auth.dto.SysUserResponse;
import com.example.advisor.auth.dto.SysUserSaveRequest;
import com.example.advisor.auth.entity.SysRole;
import com.example.advisor.auth.entity.SysUser;
import com.example.advisor.auth.entity.SysUserRole;
import com.example.advisor.auth.mapper.SysRoleMapper;
import com.example.advisor.auth.mapper.SysUserMapper;
import com.example.advisor.auth.mapper.SysUserRoleMapper;
import com.example.advisor.auth.service.SystemUserService;
import com.example.advisor.common.api.PageResult;
import com.example.advisor.common.exception.BusinessException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.LinkedHashSet;
import java.util.List;

@Service
@RequiredArgsConstructor
public class SystemUserServiceImpl implements SystemUserService {

    private final SysUserMapper sysUserMapper;
    private final SysRoleMapper sysRoleMapper;
    private final SysUserRoleMapper sysUserRoleMapper;
    private final AuthQueryHelper authQueryHelper;
    private final SimpleTokenStore sessions;
    private final ClientIdentityResolver identities;

    @Override
    public PageResult<SysUserResponse> searchUsers(SysUserQueryRequest request) {
        Page<SysUser> page = sysUserMapper.selectPage(
                new Page<>(normalizePageNo(request.getPageNo()), normalizePageSize(request.getPageSize())),
                buildQuery(request)
        );
        return PageResult.<SysUserResponse>builder()
                .records(page.getRecords().stream().map(this::toResponse).toList())
                .total(page.getTotal())
                .pageNo(page.getCurrent())
                .pageSize(page.getSize())
                .build();
    }

    @Override
    public SysUserResponse getUser(Long id) {
        return toResponse(getExistingUser(id));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createUser(SysUserSaveRequest request) {
        ensureUsernameUnique(request.getUsername(), null);
        SysUser user = new SysUser();
        user.setUsername(request.getUsername());
        user.setDisplayName(request.getDisplayName());
        user.setPhone(request.getPhone());
        user.setEmail(request.getEmail());
        user.setStatus(request.getStatus() == null ? 1 : request.getStatus());
        if (!StringUtils.hasText(request.getPassword())) throw new BusinessException(400,"请设置登录密码");
        user.setPasswordHash(new org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder().encode(request.getPassword()));
        sysUserMapper.insert(user);
        return user.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateUser(Long id, SysUserSaveRequest request) {
        getExistingUser(id);
        // Partial updates must not overwrite a concurrent password change or customer binding.
        SysUser user = new SysUser();
        user.setId(id);
        ensureUsernameUnique(request.getUsername(), id);
        user.setUsername(request.getUsername());
        user.setDisplayName(request.getDisplayName());
        user.setPhone(request.getPhone());
        user.setEmail(request.getEmail());
        user.setStatus(request.getStatus());
        if (StringUtils.hasText(request.getPassword())) {
            user.setPasswordHash(new org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder().encode(request.getPassword()));
        }
        sysUserMapper.updateById(user);
        if (StringUtils.hasText(request.getPassword()) || (request.getStatus() != null && request.getStatus() != 1)) {
            sessions.revokeAll(id);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateStatus(Long id, StatusUpdateRequest request) {
        getExistingUser(id);
        SysUser user = new SysUser();
        user.setId(id);
        user.setStatus(request.getStatus());
        sysUserMapper.updateById(user);
        if (!Integer.valueOf(1).equals(user.getStatus())) sessions.revokeAll(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void assignRoles(Long id, AssignRolesRequest request) {
        SysUser user = getExistingUser(id);
        var requested = new LinkedHashSet<>(request.getRoleIds());
        for (Long roleId : requested) {
            SysRole role = roleId == null ? null : sysRoleMapper.selectById(roleId);
            if (role == null) {
                throw new BusinessException(400, "角色不存在: " + roleId);
            }
            String code = String.valueOf(role.getRoleCode()).strip();
            if (("CLIENT".equalsIgnoreCase(code) || "CUSTOMER".equalsIgnoreCase(code))
                    && !identities.hasActiveCustomer(user)) {
                throw new BusinessException(400, user.getCustomerId() == null
                        ? "该账号未绑定客户档案，无法分配个人客户角色。请从登录页选择「注册账户」创建独立的个人客户账号。"
                        : "该账号绑定的客户档案不可用，请先核对档案状态。");
            }
        }
        if (requested.equals(new LinkedHashSet<>(authQueryHelper.roleIdsByUserId(id)))) return;
        sysUserRoleMapper.delete(new LambdaQueryWrapper<SysUserRole>().eq(SysUserRole::getUserId, id));
        for (Long roleId : requested) {
            SysUserRole rel = new SysUserRole();
            rel.setUserId(id);
            rel.setRoleId(roleId);
            sysUserRoleMapper.insert(rel);
        }
        sessions.revokeAll(id);
    }

    private QueryWrapper<SysUser> buildQuery(SysUserQueryRequest request) {
        QueryWrapper<SysUser> wrapper = new QueryWrapper<>();
        if (StringUtils.hasText(request.getKeyword())) {
            wrapper.and(w -> w.like("username", SearchText.likeLiteral(request.getKeyword()))
                    .or()
                    .like("display_name", SearchText.likeLiteral(request.getKeyword())));
        }
        if (StringUtils.hasText(request.getUsername())) {
            wrapper.like("username", SearchText.likeLiteral(request.getUsername()));
        }
        if (request.getStatus() != null) {
            wrapper.eq("status", request.getStatus());
        }
        wrapper.orderByDesc("id");
        return wrapper;
    }

    private SysUser getExistingUser(Long id) {
        SysUser user = sysUserMapper.selectById(id);
        if (user == null) {
            throw new BusinessException(404, "用户不存在");
        }
        return user;
    }

    private void ensureUsernameUnique(String username, Long excludeId) {
        LambdaQueryWrapper<SysUser> wrapper = new LambdaQueryWrapper<SysUser>().eq(SysUser::getUsername, username);
        if (excludeId != null) {
            wrapper.ne(SysUser::getId, excludeId);
        }
        if (sysUserMapper.selectCount(wrapper) > 0) {
            throw new BusinessException(400, "用户名已存在");
        }
    }

    private SysUserResponse toResponse(SysUser user) {
        List<Long> roleIds = authQueryHelper.roleIdsByUserId(user.getId());
        List<String> roles = roleIds.isEmpty() ? List.of() : sysRoleMapper.selectList(new LambdaQueryWrapper<SysRole>().in(SysRole::getId, roleIds))
                .stream()
                .map(SysRole::getRoleCode)
                .toList();
        return SysUserResponse.builder()
                .id(user.getId())
                .username(user.getUsername())
                .displayName(user.getDisplayName())
                .phone(user.getPhone())
                .email(user.getEmail())
                .status(user.getStatus())
                .roleIds(roleIds)
                .roles(roles)
                .createdAt(user.getCreatedAt())
                .updatedAt(user.getUpdatedAt())
                .build();
    }

    private long normalizePageNo(Integer pageNo) {
        return pageNo == null || pageNo < 1 ? 1 : pageNo;
    }

    private long normalizePageSize(Integer pageSize) {
        return pageSize == null || pageSize < 1 ? 10 : Math.min(pageSize, 200);
    }
}
