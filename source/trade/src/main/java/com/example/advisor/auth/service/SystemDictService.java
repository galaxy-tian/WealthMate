package com.example.advisor.auth.service;

import com.example.advisor.auth.dto.StatusUpdateRequest;
import com.example.advisor.auth.dto.SysDictQueryRequest;
import com.example.advisor.auth.dto.SysDictSaveRequest;
import com.example.advisor.auth.entity.SysDict;
import com.example.advisor.common.api.PageResult;

import java.util.List;

public interface SystemDictService {

    PageResult<SysDict> searchDicts(SysDictQueryRequest request);

    List<SysDict> listByType(String dictType);

    Long createDict(SysDictSaveRequest request);

    void updateDict(Long id, SysDictSaveRequest request);

    void updateStatus(Long id, StatusUpdateRequest request);
}
