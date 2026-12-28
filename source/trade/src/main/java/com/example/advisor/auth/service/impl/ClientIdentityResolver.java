package com.example.advisor.auth.service.impl;

import com.example.advisor.auth.dto.AuthenticatedClient;
import com.example.advisor.auth.entity.SysUser;
import com.example.advisor.auth.mapper.SysUserMapper;
import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.customer.entity.Customer;
import com.example.advisor.customer.mapper.CustomerMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;


@Component
@RequiredArgsConstructor
@Slf4j
public class ClientIdentityResolver {

    private final SimpleTokenStore simpleTokenStore;
    private final SysUserMapper sysUserMapper;
    private final CustomerMapper customerMapper;

    public AuthenticatedClient requireClient(String authorization) {
        AuthenticatedClient client = resolveClientOrNull(authorization);
        if (client == null) {
            throw new BusinessException(403, "当前账号未绑定客户身份");
        }
        return client;
    }

    public AuthenticatedClient resolveClientOrNull(String authorization) {
        Long userId = simpleTokenStore.resolve(authorization);
        if (userId == null) {
            throw new BusinessException(401, "未登录，请先登录");
        }
        SysUser user = sysUserMapper.selectById(userId);
        if (user == null || user.getStatus() == null || user.getStatus() != 1) {
            throw new BusinessException(401, "未登录，请先登录");
        }
        Customer customer = resolveCustomer(user);
        if (customer == null) {
            return null;
        }
        return AuthenticatedClient.builder()
                .userId(user.getId())
                .username(user.getUsername())
                .customerId(customer.getId())
                .customerNo(customer.getCustomerNo())
                .customerName(customer.getCustomerName())
                .mobile(maskMobile(customer.getMobile()))
                .build();
    }

    boolean hasActiveCustomer(SysUser user) {
        return resolveCustomer(user) != null;
    }

    private Customer resolveCustomer(SysUser user) {
        if (user.getCustomerId() == null) return null;
        Customer customer = customerMapper.selectById(user.getCustomerId());
        return customer != null && "ACTIVE".equals(customer.getStatus()) ? customer : null;
    }

    private String maskMobile(String mobile) {
        if (!StringUtils.hasText(mobile) || mobile.length() < 7) {
            return mobile;
        }
        return mobile.substring(0, 3) + "****" + mobile.substring(mobile.length() - 4);
    }
}
