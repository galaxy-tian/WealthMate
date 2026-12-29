package com.example.advisor.customer.service.impl;

import com.example.advisor.common.util.SearchText;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.advisor.common.api.PageResult;
import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.customer.entity.Customer;
import com.example.advisor.customer.mapper.CustomerMapper;
import com.example.advisor.customer.service.CustomerService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
public class CustomerServiceImpl implements CustomerService {

    private final CustomerMapper customerMapper;

    @Override
    public Long createCustomer(Customer customer) {
        if (!StringUtils.hasText(customer.getCustomerNo())) {
            throw new BusinessException(400, "客户编号不能为空");
        }
        if (!StringUtils.hasText(customer.getCustomerName())) {
            throw new BusinessException(400, "客户名称不能为空");
        }
        Long exists = customerMapper.selectCount(new LambdaQueryWrapper<Customer>()
                .eq(Customer::getCustomerNo, customer.getCustomerNo()));
        if (exists > 0) {
            throw new BusinessException(400, "客户编号已存在");
        }
        if (!StringUtils.hasText(customer.getStatus())) {
            customer.setStatus("ACTIVE");
        }
        customerMapper.insert(customer);
        return customer.getId();
    }

    @Override
    public PageResult<Customer> searchCustomers(String keyword, String riskLevel, String status, Integer pageNo, Integer pageSize) {
        LambdaQueryWrapper<Customer> wrapper = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(keyword)) {
            String value = keyword.trim();
            wrapper.and(query -> query.like(Customer::getCustomerNo, SearchText.likeLiteral(value))
                    .or()
                    .like(Customer::getCustomerName, SearchText.likeLiteral(value))
                    .or()
                    .like(Customer::getMobile, SearchText.likeLiteral(value)));
        }
        if (StringUtils.hasText(riskLevel)) {
            wrapper.eq(Customer::getRiskLevel, riskLevel);
        }
        if (StringUtils.hasText(status)) {
            wrapper.eq(Customer::getStatus, status);
        }
        wrapper.notLike(Customer::getCustomerNo, "E2E")
                .notLike(Customer::getCustomerNo, "DEMO")
                .notLike(Customer::getCustomerNo, "TEST")
                .notLike(Customer::getCustomerName, "E2E")
                .notLike(Customer::getCustomerName, "DEMO")
                .notLike(Customer::getCustomerName, "TEST")
                .notLike(Customer::getCustomerName, "Playwright")
                .notLike(Customer::getCustomerName, "portfolio product")
                .and(query -> query.isNull(Customer::getEmail)
                        .or()
                        .notLike(Customer::getEmail, "example.test"));
        wrapper.orderByDesc(Customer::getId);
        Page<Customer> page = customerMapper.selectPage(new Page<>(normalizePageNo(pageNo), normalizePageSize(pageSize)), wrapper);
        return PageResult.<Customer>builder()
                .records(page.getRecords())
                .total(page.getTotal())
                .pageNo(page.getCurrent())
                .pageSize(page.getSize())
                .build();
    }

    @Override
    public Customer getCustomer(Long customerId) {
        Customer customer = customerMapper.selectById(customerId);
        if (customer == null) {
            throw new BusinessException(404, "客户不存在");
        }
        return customer;
    }

    private long normalizePageNo(Integer pageNo) {
        return pageNo == null || pageNo < 1 ? 1 : pageNo;
    }

    private long normalizePageSize(Integer pageSize) {
        return pageSize == null || pageSize < 1 ? 10 : Math.min(pageSize, 200);
    }
}
