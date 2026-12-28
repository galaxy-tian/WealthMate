package com.example.advisor.trade.service.impl;

import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.trade.mapper.TradeOrderMapper;
import com.example.advisor.trade.entity.TradeOrder;
import com.example.advisor.trade.entity.ErrorTradeRecord;
import org.junit.jupiter.api.Test;
import static org.mockito.Mockito.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class FundingTest {
    private final LocalDate friday=LocalDate.of(2026,12,11);
    private TradeCalendar.Day day(int offset,boolean open) { return new TradeCalendar.Day(friday.plusDays(offset),open,""); }
    @Test void forecastSkipsClosedDaysButDoesNotGuessAcrossGaps() {
        var days=List.of(day(1,false),day(2,false),day(3,true),day(4,true));
        assertEquals(friday.plusDays(3),FundingCalendar.after(friday,1,days));
        assertEquals(friday.plusDays(4),FundingCalendar.after(friday,2,days));
        assertNull(FundingCalendar.after(friday,3,days));
        assertNull(FundingCalendar.after(friday,1,days.subList(1,4)));
    }
    @ParameterizedTest @ValueSource(strings={"-1","0","0.001","1000000000000000000"})
    void noZeroFractionalOrExcessiveCredits(String amount) {
        assertThrows(BusinessException.class,()->validate("BANK-01",amount,friday));
    }
    @Test void valueDateAndVoucherAreBounded() {
        assertEquals("BANK-01",validate(" bank-01 ","10.00",friday));
        assertThrows(BusinessException.class,()->validate("B1","1",friday));
        assertThrows(BusinessException.class,()->validate("BANK-01","1",friday.minusDays(1)));
        assertThrows(BusinessException.class,()->validate("BANK-01","1",friday.plusDays(4)));
    }
    String validate(String number,String amount,LocalDate date) {
        return TradeFunding.validate(new TradeFunding.Deposit(number,new BigDecimal(amount),date),friday,friday.plusDays(3));
    }
    @Test void saleIsNotSpendableAtPreflight() {
        var gap=FundingPreflight.gap(new BigDecimal("520.52"),BigDecimal.TEN);
        assertEquals(new BigDecimal("510.52"),gap);
        assertTrue(FundingPreflight.canSplit(true,true,gap,gap));
        assertFalse(FundingPreflight.canSplit(true,false,gap,gap));
        assertFalse(FundingPreflight.canSplit(true,true,gap.subtract(new BigDecimal("0.01")),gap));
        assertFalse(FundingPreflight.canSplit(false,true,gap,gap));
    }
    @Test void everyFailedLegNeedsItsOwnSuccessfulRetryBeforeBuying() {
        var mapper=mock(TradeOrderMapper.class);
        var sale=new TradeOrder(); sale.setId(101L);sale.setWealthAccountId(7L);
        var resolved=new ErrorTradeRecord();resolved.setId(1L);resolved.setHandleStatus("RESOLVED");resolved.setRetryOrderId(103L);
        var skipped=new ErrorTradeRecord();skipped.setId(2L);skipped.setHandleStatus("IGNORED");
        var child=new TradeOrder();child.setStatus("CONFIRMED");child.setWealthAccountId(7L);child.setOriginalOrderId(101L);child.setErrorRecordId(1L);child.setId(103L);
        when(mapper.selectById(103L)).thenReturn(child);
        assertTrue(TradeParentStatusAggregator.recovered(sale,List.of(resolved),mapper));
        assertFalse(TradeParentStatusAggregator.recovered(sale,List.of(resolved,skipped),mapper));
        child.setWealthAccountId(8L);
        assertFalse(TradeParentStatusAggregator.recovered(sale,List.of(resolved),mapper));
        child.setWealthAccountId(7L);child.setStatus("SUBMITTED");
        assertFalse(TradeParentStatusAggregator.recovered(sale,List.of(resolved),mapper));
    }
}
