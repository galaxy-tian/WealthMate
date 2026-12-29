package com.example.advisor.trade.controller;

import com.example.advisor.common.api.ApiResponse;
import com.example.advisor.trade.service.impl.AdviceBillingService;
import com.example.advisor.trade.service.impl.AdviceBillingService.Bill;
import com.example.advisor.trade.service.impl.AdviceBillingService.Request;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import java.util.*;

@RestController
@RequestMapping("/api/operation/advice-billing")
@RequiredArgsConstructor
public class AdviceBillingController {
    private final AdviceBillingService service;
    @GetMapping public ApiResponse<List<Map<String,Object>>> search(@RequestParam(defaultValue="") String keyword) {
        return ApiResponse.ok(service.search(keyword));
    }
    @PostMapping("/preview") public ApiResponse<Bill> preview(@RequestBody Request query) {return ApiResponse.ok(service.preview(query));}
    @PostMapping("/accrue") public ApiResponse<Bill> accrue(@RequestBody Request query) {return ApiResponse.ok(service.post(query,false));}
    @PostMapping("/collect") public ApiResponse<Bill> collect(@RequestBody Request query) {return ApiResponse.ok(service.post(query,true));}
}
