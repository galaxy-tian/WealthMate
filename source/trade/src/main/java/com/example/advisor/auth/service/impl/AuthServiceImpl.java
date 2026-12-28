package com.example.advisor.auth.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.advisor.auth.dto.LoginRequest;
import com.example.advisor.auth.dto.LoginResponse;
import com.example.advisor.auth.dto.UserInfoResponse;
import com.example.advisor.auth.entity.SysUser;
import com.example.advisor.auth.mapper.SysUserMapper;
import com.example.advisor.auth.service.AuthService;
import com.example.advisor.common.exception.BusinessException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private final SysUserMapper sysUserMapper;
    private final AuthQueryHelper authQueryHelper;
    private final SimpleTokenStore simpleTokenStore;

    @Override
    public LoginResponse login(LoginRequest request) {
        SysUser user = sysUserMapper.selectOne(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getUsername, request.getUsername())
                .last("LIMIT 1"));
        if (user == null || !PasswordUtils.matches(request.getPassword(), user.getPasswordHash())) {
            throw new BusinessException(400, "用户名或密码错误");
        }
        if (user.getStatus() == null || user.getStatus() != 1) {
            throw new BusinessException(400, "用户已停用");
        }
        List<Long> roleIds = authQueryHelper.roleIdsByUserId(user.getId());
        List<String> roles = authQueryHelper.roleCodesByIds(roleIds);
        if (roles.isEmpty()) throw new BusinessException(403, "该账户尚未分配有效角色，请联系管理员");
        String token = simpleTokenStore.issue(user.getId());
        return LoginResponse.builder()
                .token(token)
                .userId(user.getId())
                .username(user.getUsername())
                .displayName(user.getDisplayName())
                .roles(roles)
                .permissions(authQueryHelper.permissionCodesByRoleIds(roleIds))
                .menus(authQueryHelper.menuTreeByRoleIds(roleIds))
                .build();
    }

    @Override
    public void logout(String token) {
        simpleTokenStore.revoke(token);
    }

    @Override
    public UserInfoResponse getUserInfo(String token, Long userId) {
        Long resolvedUserId = simpleTokenStore.resolve(token);
        if (resolvedUserId == null) {
            throw new BusinessException(401, "未登录或 token 已失效");
        }
        SysUser user = sysUserMapper.selectById(resolvedUserId);
        if (user == null || !Integer.valueOf(1).equals(user.getStatus())) {
            simpleTokenStore.revoke(token);
            throw new BusinessException(401, "账户不可用，请重新登录");
        }
        List<Long> roleIds = authQueryHelper.roleIdsByUserId(user.getId());
        List<String> roles = authQueryHelper.roleCodesByIds(roleIds);
        if (roles.isEmpty()) {
            simpleTokenStore.revoke(token);
            throw new BusinessException(401, "账户权限已变更，请重新登录");
        }
        return UserInfoResponse.builder()
                .userId(user.getId())
                .username(user.getUsername())
                .displayName(user.getDisplayName())
                .roles(roles)
                .permissions(authQueryHelper.permissionCodesByRoleIds(roleIds))
                .menus(authQueryHelper.menuTreeByRoleIds(roleIds))
                .build();
    }
}
