package com.example.advisor.auth.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.advisor.auth.dto.SysMenuResponse;
import com.example.advisor.auth.entity.SysMenu;
import com.example.advisor.auth.entity.SysPermission;
import com.example.advisor.auth.entity.SysRole;
import com.example.advisor.auth.entity.SysRoleMenu;
import com.example.advisor.auth.entity.SysRolePermission;
import com.example.advisor.auth.entity.SysUserRole;
import com.example.advisor.auth.mapper.SysMenuMapper;
import com.example.advisor.auth.mapper.SysPermissionMapper;
import com.example.advisor.auth.mapper.SysRoleMapper;
import com.example.advisor.auth.mapper.SysRoleMenuMapper;
import com.example.advisor.auth.mapper.SysRolePermissionMapper;
import com.example.advisor.auth.mapper.SysUserRoleMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
@RequiredArgsConstructor
class AuthQueryHelper {

    private final SysUserRoleMapper sysUserRoleMapper;
    private final SysRoleMapper sysRoleMapper;
    private final SysRoleMenuMapper sysRoleMenuMapper;
    private final SysMenuMapper sysMenuMapper;
    private final SysRolePermissionMapper sysRolePermissionMapper;
    private final SysPermissionMapper sysPermissionMapper;

    List<Long> roleIdsByUserId(Long userId) {
        if (userId == null) {
            return List.of();
        }
        return sysUserRoleMapper.selectList(new LambdaQueryWrapper<SysUserRole>()
                        .eq(SysUserRole::getUserId, userId))
                .stream()
                .map(SysUserRole::getRoleId)
                .distinct()
                .toList();
    }

    List<String> roleCodesByIds(List<Long> roleIds) {
        if (roleIds == null || roleIds.isEmpty()) {
            return List.of();
        }
        return sysRoleMapper.selectList(new LambdaQueryWrapper<SysRole>()
                        .in(SysRole::getId, roleIds)
                        .eq(SysRole::getStatus, 1))
                .stream()
                .map(SysRole::getRoleCode)
                .distinct()
                .toList();
    }

    List<Long> menuIdsByRoleId(Long roleId) {
        return sysRoleMenuMapper.selectList(new LambdaQueryWrapper<SysRoleMenu>()
                        .eq(SysRoleMenu::getRoleId, roleId))
                .stream()
                .map(SysRoleMenu::getMenuId)
                .distinct()
                .toList();
    }

    List<Long> permissionIdsByRoleId(Long roleId) {
        return sysRolePermissionMapper.selectList(new LambdaQueryWrapper<SysRolePermission>()
                        .eq(SysRolePermission::getRoleId, roleId))
                .stream()
                .map(SysRolePermission::getPermissionId)
                .distinct()
                .toList();
    }

    List<String> permissionCodesByRoleIds(List<Long> roleIds) {
        if (roleIds == null || roleIds.isEmpty()) {
            return List.of();
        }
        List<Long> permissionIds = sysRolePermissionMapper.selectList(new LambdaQueryWrapper<SysRolePermission>()
                        .in(SysRolePermission::getRoleId, roleIds))
                .stream()
                .map(SysRolePermission::getPermissionId)
                .distinct()
                .toList();
        if (permissionIds.isEmpty()) {
            return List.of();
        }
        return sysPermissionMapper.selectList(new LambdaQueryWrapper<SysPermission>()
                        .in(SysPermission::getId, permissionIds)
                        .eq(SysPermission::getStatus, 1))
                .stream()
                .map(SysPermission::getPermissionCode)
                .distinct()
                .toList();
    }

    List<SysMenuResponse> menuTreeByRoleIds(List<Long> roleIds) {
        if (roleIds == null || roleIds.isEmpty()) {
            return List.of();
        }
        List<Long> menuIds = sysRoleMenuMapper.selectList(new LambdaQueryWrapper<SysRoleMenu>()
                        .in(SysRoleMenu::getRoleId, roleIds))
                .stream()
                .map(SysRoleMenu::getMenuId)
                .distinct()
                .toList();
        if (menuIds.isEmpty()) {
            return List.of();
        }
        List<SysMenu> menus = sysMenuMapper.selectList(new LambdaQueryWrapper<SysMenu>()
                .in(SysMenu::getId, menuIds)
                .eq(SysMenu::getStatus, 1)
                .orderByAsc(SysMenu::getSortNo)
                .orderByAsc(SysMenu::getId));
        return buildMenuTree(menus);
    }

    List<SysMenuResponse> buildMenuTree(List<SysMenu> menus) {
        Map<Long, SysMenuResponse> nodeMap = new LinkedHashMap<>();
        List<SysMenuResponse> roots = new ArrayList<>();
        menus.stream()
                .sorted(Comparator.comparing(SysMenu::getSortNo, Comparator.nullsLast(Integer::compareTo))
                        .thenComparing(SysMenu::getId))
                .forEach(menu -> nodeMap.put(menu.getId(), toMenuResponse(menu)));
        nodeMap.values().forEach(node -> {
            if (node.getParentId() == null || !nodeMap.containsKey(node.getParentId())) {
                roots.add(node);
            } else {
                nodeMap.get(node.getParentId()).getChildren().add(node);
            }
        });
        return roots;
    }

    SysMenuResponse toMenuResponse(SysMenu menu) {
        return SysMenuResponse.builder()
                .id(menu.getId())
                .parentId(menu.getParentId())
                .menuName(menu.getMenuName())
                .menuCode(menu.getMenuCode())
                .path(menu.getPath())
                .component(menu.getComponent())
                .icon(menu.getIcon())
                .sortNo(menu.getSortNo())
                .status(menu.getStatus())
                .createdAt(menu.getCreatedAt())
                .updatedAt(menu.getUpdatedAt())
                .build();
    }
}
