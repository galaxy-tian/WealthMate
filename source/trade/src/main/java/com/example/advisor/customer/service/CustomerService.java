package com.example.advisor.customer.service;

import com.example.advisor.common.api.PageResult;
import com.example.advisor.customer.entity.Customer;

public interface CustomerService {

    Long createCustomer(Customer customer);

    PageResult<Customer> searchCustomers(String keyword, String riskLevel, String status, Integer pageNo, Integer pageSize);

    Customer getCustomer(Long customerId);
}
