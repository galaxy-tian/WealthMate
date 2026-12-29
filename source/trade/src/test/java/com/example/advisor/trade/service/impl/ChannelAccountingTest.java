package com.example.advisor.trade.service.impl;

import com.example.advisor.trade.entity.TradeOrder;
import com.example.advisor.trade.mapper.TradeOrderMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class ChannelAccountingTest {
    private static ChannelAccounting.Line line(String side, String amount) {
        return new ChannelAccounting.Line("ST1", side, new BigDecimal(amount), BigDecimal.TEN, null);
    }

    @Test void proceedsUsePostedFeesIncludingPartialFills() {
        var summary = ChannelAccounting.summarize(List.of(line("SELL", "82.16")), List.of(), new BigDecimal("0.12"));
        assertEquals(new BigDecimal("82.04"), summary.netProceeds());
        assertEquals(new BigDecimal("82.16"), summary.saleAmount());
    }

    @Test void mixedAndFailedOrdersAreNotNetRedemptions() {
        var mixed = ChannelAccounting.summarize(List.of(line("SELL", "102.70"), line("BUY", "195.03")), List.of(), new BigDecimal("0.35"));
        assertNull(mixed.netProceeds());
        assertNull(ChannelAccounting.summarize(List.of(line("SELL", "0")), List.of(), BigDecimal.ZERO).netProceeds());
    }

    private ChannelReport.Leg sell(String number) {
        return new ChannelReport.Leg(number, "000001", "SELL", "SUCCESS", new BigDecimal("5.00"),
                BigDecimal.TEN, new BigDecimal("0.5"), "");
    }
    private ChannelReport report() {
        var date = LocalDate.of(2026,12,14);
        return new ChannelReport("CH1", "TO1", "WA1", date, date.plusDays(3), List.of(sell("B"), sell("A"))).normalized();
    }

    @Test void previewDoesNotChangeReceiptOrItsLineItems() throws Exception {
        var json = new ObjectMapper().findAndRegisterModules();
        var input = report();
        var tree = json.readTree(json.writeValueAsString(new TradeChannel.Preview(input, Map.of("A", new BigDecimal("0.15")))));
        assertEquals("CH1", tree.path("receiptNo").asText());
        assertEquals(new BigDecimal("0.15"), tree.path("estimatedFees").path("A").decimalValue());
        assertEquals(json.readTree(json.writeValueAsString(input)).path("items"), tree.path("items"));
        assertFalse(json.writeValueAsString(input).contains("estimatedFees"));
    }

    @Test void clientFeeRoundingFollowsDeliveryIdNotReportOrder() throws Exception {
        var db = mock(JdbcTemplate.class);
        var orders = mock(TradeOrderMapper.class);
        var order = new TradeOrder();
        order.setOrderType("REDEEM"); order.setSourceType("CLIENT_REDEMPTION"); order.setProductId(1L);
        order.setClientFeeRate(new BigDecimal("0.001"));
        when(orders.selectById(1L)).thenReturn(order);
        when(db.query(anyString(), any(RowMapper.class), eq(1L))).thenAnswer(call -> {
            RowMapper<?> mapper = call.getArgument(1);
            var rs = mock(ResultSet.class);
            when(rs.getString(1)).thenReturn("B", "A");
            return List.of(mapper.mapRow(rs,0), mapper.mapRow(rs,1));
        });
        var fees = new ChannelAccounting(db, orders, null, mock(FundCharges.class)).estimate(1L, report());
        assertEquals(new BigDecimal("0.01"),fees.get("B"));
        assertEquals(new BigDecimal("0.00"),fees.get("A"));
    }
}
