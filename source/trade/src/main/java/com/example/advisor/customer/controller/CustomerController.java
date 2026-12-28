package com.example.advisor.customer.controller;

import com.example.advisor.common.api.ApiResponse;
import com.example.advisor.common.api.PageResult;
import com.example.advisor.customer.entity.Customer;
import com.example.advisor.customer.service.CustomerService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/customers")
public class CustomerController {

    private final CustomerService customerService;

    @PostMapping
    public ApiResponse<Long> createCustomer(@RequestBody Customer customer) {
        return ApiResponse.ok(customerService.createCustomer(customer));
    }

    @GetMapping
    public ApiResponse<PageResult<Customer>> searchCustomers(@RequestParam(required = false) String keyword,
                                                             @RequestParam(required = false) String riskLevel,
                                                             @RequestParam(required = false) String status,
                                                             @RequestParam(defaultValue = "1") Integer pageNo,
                                                             @RequestParam(defaultValue = "10") Integer pageSize) {
        return ApiResponse.ok(customerService.searchCustomers(keyword, riskLevel, status, pageNo, pageSize));
    }

    @GetMapping("/{customerId}")
    public ApiResponse<Customer> getCustomer(@PathVariable Long customerId) {
        return ApiResponse.ok(customerService.getCustomer(customerId));
    }
}
