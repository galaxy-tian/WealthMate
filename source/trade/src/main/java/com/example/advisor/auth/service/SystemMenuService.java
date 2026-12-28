package com.example.advisor.auth.service;

import com.example.advisor.auth.dto.StatusUpdateRequest;
import com.example.advisor.auth.dto.SysMenuResponse;
import com.example.advisor.auth.dto.SysMenuSaveRequest;

import java.util.List;

public interface SystemMenuService {

    List<SysMenuResponse> listMenus(Integer status);

    List<SysMenuResponse> getMenuTree(Integer status);

    Long createMenu(SysMenuSaveRequest request);

    void updateMenu(Long id, SysMenuSaveRequest request);

    void updateStatus(Long id, StatusUpdateRequest request);
}
