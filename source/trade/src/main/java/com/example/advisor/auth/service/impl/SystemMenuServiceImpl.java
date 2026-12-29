package com.example.advisor.auth.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.advisor.auth.dto.StatusUpdateRequest;
import com.example.advisor.auth.dto.SysMenuResponse;
import com.example.advisor.auth.dto.SysMenuSaveRequest;
import com.example.advisor.auth.entity.SysMenu;
import com.example.advisor.auth.mapper.SysMenuMapper;
import com.example.advisor.auth.service.SystemMenuService;
import com.example.advisor.common.exception.BusinessException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class SystemMenuServiceImpl implements SystemMenuService {

    private final SysMenuMapper sysMenuMapper;
    private final AuthQueryHelper authQueryHelper;

    @Override
    public List<SysMenuResponse> listMenus(Integer status) {
        return sysMenuMapper.selectList(buildStatusQuery(status))
                .stream()
                .map(authQueryHelper::toMenuResponse)
                .toList();
    }

    @Override
    public List<SysMenuResponse> getMenuTree(Integer status) {
        return authQueryHelper.buildMenuTree(sysMenuMapper.selectList(buildStatusQuery(status)));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createMenu(SysMenuSaveRequest request) {
        ensureMenuCodeUnique(request.getMenuCode(), null);
        if (request.getParentId() != null && request.getParentId() > 0 && sysMenuMapper.selectById(request.getParentId()) == null) {
            throw new BusinessException(400, "父级菜单不存在");
        }
        SysMenu menu = new SysMenu();
        fillMenu(menu, request);
        sysMenuMapper.insert(menu);
        return menu.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateMenu(Long id, SysMenuSaveRequest request) {
        SysMenu menu = sysMenuMapper.selectById(id);
        if (menu == null) {
            throw new BusinessException(404, "菜单不存在");
        }
        ensureMenuCodeUnique(request.getMenuCode(), id);
        if (request.getParentId() != null && request.getParentId() > 0 && sysMenuMapper.selectById(request.getParentId()) == null) {
            throw new BusinessException(400, "父级菜单不存在");
        }
        fillMenu(menu, request);
        sysMenuMapper.updateById(menu);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateStatus(Long id, StatusUpdateRequest request) {
        SysMenu menu = sysMenuMapper.selectById(id);
        if (menu == null) {
            throw new BusinessException(404, "菜单不存在");
        }
        menu.setStatus(request.getStatus());
        sysMenuMapper.updateById(menu);
    }

    private LambdaQueryWrapper<SysMenu> buildStatusQuery(Integer status) {
        LambdaQueryWrapper<SysMenu> wrapper = new LambdaQueryWrapper<SysMenu>()
                .orderByAsc(SysMenu::getSortNo)
                .orderByAsc(SysMenu::getId);
        if (status != null) {
            wrapper.eq(SysMenu::getStatus, status);
        }
        return wrapper;
    }

    private void ensureMenuCodeUnique(String menuCode, Long excludeId) {
        LambdaQueryWrapper<SysMenu> wrapper = new LambdaQueryWrapper<SysMenu>().eq(SysMenu::getMenuCode, menuCode);
        if (excludeId != null) {
            wrapper.ne(SysMenu::getId, excludeId);
        }
        if (sysMenuMapper.selectCount(wrapper) > 0) {
            throw new BusinessException(400, "菜单编码已存在");
        }
    }

    private void fillMenu(SysMenu menu, SysMenuSaveRequest request) {
        menu.setParentId(request.getParentId() == null || request.getParentId() <= 0 ? null : request.getParentId());
        menu.setMenuName(request.getMenuName());
        menu.setMenuCode(request.getMenuCode());
        menu.setPath(request.getPath());
        menu.setComponent(request.getComponent());
        menu.setIcon(request.getIcon());
        menu.setSortNo(request.getSortNo() == null ? 0 : request.getSortNo());
        menu.setStatus(request.getStatus() == null ? 1 : request.getStatus());
    }
}
