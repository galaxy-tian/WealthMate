package com.example.advisor.auth.service.impl;

import com.example.advisor.common.util.SearchText;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.advisor.auth.dto.StatusUpdateRequest;
import com.example.advisor.auth.dto.SysDictQueryRequest;
import com.example.advisor.auth.dto.SysDictSaveRequest;
import com.example.advisor.auth.entity.SysDict;
import com.example.advisor.auth.mapper.SysDictMapper;
import com.example.advisor.auth.service.SystemDictService;
import com.example.advisor.common.api.PageResult;
import com.example.advisor.common.exception.BusinessException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;

@Service
@RequiredArgsConstructor
public class SystemDictServiceImpl implements SystemDictService {

    private final SysDictMapper sysDictMapper;

    @Override
    public PageResult<SysDict> searchDicts(SysDictQueryRequest request) {
        Page<SysDict> page = sysDictMapper.selectPage(
                new Page<>(request.getPageNo(), request.getPageSize()),
                buildQuery(request)
        );
        return PageResult.<SysDict>builder()
                .records(page.getRecords())
                .total(page.getTotal())
                .pageNo(page.getCurrent())
                .pageSize(page.getSize())
                .build();
    }

    @Override
    public List<SysDict> listByType(String dictType) {
        return sysDictMapper.selectList(new QueryWrapper<SysDict>()
                .eq("dict_type", dictType)
                .eq("status", 1)
                .orderByAsc("sort_no")
                .orderByAsc("id"));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createDict(SysDictSaveRequest request) {
        ensureDictUnique(request.getDictType(), request.getDictValue(), null);
        SysDict dict = new SysDict();
        fillDict(dict, request);
        sysDictMapper.insert(dict);
        return dict.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateDict(Long id, SysDictSaveRequest request) {
        SysDict dict = sysDictMapper.selectById(id);
        if (dict == null) {
            throw new BusinessException(404, "字典不存在");
        }
        ensureDictUnique(request.getDictType(), request.getDictValue(), id);
        fillDict(dict, request);
        sysDictMapper.updateById(dict);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateStatus(Long id, StatusUpdateRequest request) {
        SysDict dict = sysDictMapper.selectById(id);
        if (dict == null) {
            throw new BusinessException(404, "字典不存在");
        }
        dict.setStatus(request.getStatus());
        sysDictMapper.updateById(dict);
    }

    private QueryWrapper<SysDict> buildQuery(SysDictQueryRequest request) {
        QueryWrapper<SysDict> wrapper = new QueryWrapper<>();
        if (StringUtils.hasText(request.getDictType())) {
            wrapper.like("dict_type", SearchText.likeLiteral(request.getDictType()));
        }
        if (StringUtils.hasText(request.getKeyword())) {
            wrapper.and(w -> w.like("dict_label", SearchText.likeLiteral(request.getKeyword()))
                    .or()
                    .like("dict_value", SearchText.likeLiteral(request.getKeyword())));
        }
        if (request.getStatus() != null) {
            wrapper.eq("status", request.getStatus());
        }
        wrapper.orderByAsc("dict_type").orderByAsc("sort_no").orderByAsc("id");
        return wrapper;
    }

    private void ensureDictUnique(String dictType, String dictValue, Long excludeId) {
        QueryWrapper<SysDict> wrapper = new QueryWrapper<SysDict>()
                .eq("dict_type", dictType)
                .eq("dict_value", dictValue);
        if (excludeId != null) {
            wrapper.ne("id", excludeId);
        }
        if (sysDictMapper.selectCount(wrapper) > 0) {
            throw new BusinessException(400, "字典值已存在");
        }
    }

    private void fillDict(SysDict dict, SysDictSaveRequest request) {
        dict.setDictType(request.getDictType());
        dict.setDictLabel(request.getDictLabel());
        dict.setDictValue(request.getDictValue());
        dict.setSortNo(request.getSortNo() == null ? 0 : request.getSortNo());
        dict.setStatus(request.getStatus() == null ? 1 : request.getStatus());
        dict.setRemark(request.getRemark());
    }
}
