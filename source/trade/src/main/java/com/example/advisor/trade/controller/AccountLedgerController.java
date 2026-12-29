package com.example.advisor.trade.controller;

import com.example.advisor.common.api.ApiResponse;
import com.example.advisor.common.api.PageResult;
import com.example.advisor.trade.entity.FeeDetail;
import com.example.advisor.trade.entity.IncomeDetail;
import com.example.advisor.trade.entity.TransactionFlow;
import com.example.advisor.trade.entity.WealthAccountAsset;
import com.example.advisor.trade.service.AccountLedgerService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class AccountLedgerController {

    private final AccountLedgerService accountLedgerService;

    @GetMapping("/api/wealth-account-assets")
    public ApiResponse<PageResult<WealthAccountAsset>> searchAssets(@RequestParam(required = false) Long accountId,
                                                                    @RequestParam(defaultValue = "false") boolean includeTestData,
                                                                    @RequestParam(defaultValue = "1") Integer pageNo,
                                                                    @RequestParam(defaultValue = "10") Integer pageSize) {
        return ApiResponse.ok(accountLedgerService.searchAssets(accountId, pageNo, pageSize, includeTestData));
    }

    @GetMapping("/api/income-details")
    public ApiResponse<PageResult<IncomeDetail>> searchIncomeDetails(@RequestParam(required = false) Long accountId,
                                                                     @RequestParam(required = false) Long productId,
                                                                     @RequestParam(required = false) Long fundId,
                                                                     @RequestParam(defaultValue = "false") boolean includeTestData,
                                                                     @RequestParam(defaultValue = "1") Integer pageNo,
                                                                     @RequestParam(defaultValue = "10") Integer pageSize) {
        return ApiResponse.ok(accountLedgerService.searchIncomeDetails(accountId, productId, fundId, pageNo, pageSize, includeTestData));
    }

    @GetMapping("/api/fee-details")
    public ApiResponse<PageResult<FeeDetail>> searchFeeDetails(@RequestParam(required = false) Long accountId,
                                                               @RequestParam(required = false) Long productId,
                                                               @RequestParam(defaultValue = "false") boolean includeTestData,
                                                               @RequestParam(defaultValue = "1") Integer pageNo,
                                                               @RequestParam(defaultValue = "10") Integer pageSize) {
        return ApiResponse.ok(accountLedgerService.searchFeeDetails(accountId, productId, pageNo, pageSize, includeTestData));
    }

    @GetMapping("/api/transaction-flows")
    public ApiResponse<PageResult<TransactionFlow>> searchTransactionFlows(@RequestParam(required = false) Long accountId,
                                                                          @RequestParam(required = false) Long customerId,
                                                                          @RequestParam(required = false) Long productId,
                                                                          @RequestParam(required = false) String flowType,
                                                                          @RequestParam(defaultValue = "false") boolean includeTestData,
                                                                          @RequestParam(defaultValue = "1") Integer pageNo,
                                                                          @RequestParam(defaultValue = "10") Integer pageSize) {
        return ApiResponse.ok(accountLedgerService.searchTransactionFlows(accountId, customerId, productId, flowType, pageNo, pageSize, includeTestData));
    }
}
