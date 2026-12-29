package com.example.advisor.trade.service.impl;

import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.trade.dto.AccountDeviationItemResponse;
import com.example.advisor.trade.dto.AccountRebalanceCreateRequest.Suggestion;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static com.example.advisor.trade.service.impl.AccountRebalanceServiceImpl.verifySuggestions;
import static java.math.BigDecimal.*;
import static org.junit.jupiter.api.Assertions.*;

class AccountRebalanceServiceImplTest {
    private static AccountDeviationItemResponse current(long id) {
        var item = new AccountDeviationItemResponse();
        item.setFundId(id);
        item.setAdjustmentDirection("BUY");
        item.setAdjustmentAmount(new BigDecimal("10.000000"));
        item.setEstimatedShare(ONE);
        item.setCurrentMarketValue(ZERO);
        item.setCurrentShare(ZERO);
        item.setTargetMarketValue(TEN);
        return item;
    }

    private static Suggestion expected(long id) {
        return new Suggestion(id, "BUY", TEN, ONE, ZERO, ZERO, TEN);
    }

    @Test
    void previewComparisonIsIndependentOfScaleAndRowOrder() {
        var items = List.of(current(1), current(2));
        assertDoesNotThrow(() -> verifySuggestions(items, List.of(expected(2), expected(1))));
        assertDoesNotThrow(() -> verifySuggestions(items, null));
    }

    @Test
    void stalePreviewDoesNotAuthorizeOtherFundsOrDuplicateRows() {
        var items = List.of(current(1), current(2));
        for (var seen : List.of(List.of(expected(1)), List.of(expected(1), expected(1)),
                List.of(expected(1), expected(3)))) {
            assertEquals(409, assertThrows(BusinessException.class, () -> verifySuggestions(items, seen)).getCode());
        }
    }

    @Test
    void sameFundButChangedDirectionAmountNavOrPositionRequiresFreshPreview() {
        var items = List.of(current(1));
        for (var seen : List.of(new Suggestion(1L, "SELL", TEN, ONE, ZERO, ZERO, TEN),
                new Suggestion(1L, "BUY", ONE, ONE, ZERO, ZERO, TEN),
                new Suggestion(1L, "BUY", TEN, null, ZERO, ZERO, TEN),
                new Suggestion(1L, "BUY", TEN, ONE, ONE, ZERO, TEN),
                new Suggestion(1L, "BUY", TEN, ONE, ZERO, TEN, TEN),
                new Suggestion(1L, "BUY", TEN, ONE, ZERO, ZERO, ONE))) {
            assertEquals(409, assertThrows(BusinessException.class,
                    () -> verifySuggestions(items, List.of(seen))).getCode());
        }
    }
}
