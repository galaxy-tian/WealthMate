package com.example.advisor.trade.service.impl;

import com.example.advisor.common.exception.BusinessException;
import com.example.advisor.trade.dto.SettlementConfirmItemRequest;
import com.example.advisor.trade.dto.SettlementConfirmRequest;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

/** Channel keys are public business numbers. Bind the actual order and legs on the server. */
public record ChannelReport(String receiptNo, String orderNo, String accountNo, LocalDate tradeDate, LocalDate actualConfirmDate, List<Leg> items) {
    public record Leg(String deliveryNo,String fundCode,String direction,String result,BigDecimal confirmedAmount,
                      BigDecimal confirmedShare,BigDecimal nav,String reason) {}
    public record Target(long id,String deliveryNo,String fundCode,String direction,BigDecimal amount,BigDecimal shares) {}
    private static boolean positive(BigDecimal v,int scale) {
        return v!=null && v.signum()>0 && v.scale()<=scale && v.precision()-v.scale()<=14;
    }
    private static boolean zero(BigDecimal v) {return v==null || v.signum()==0;}
    static BusinessException invalid(String reason) {return new BusinessException(400,reason);}
    public ChannelReport normalized() {
        if(receiptNo==null || !receiptNo.matches("[A-Z0-9][A-Z0-9_-]{2,63}") || orderNo==null || accountNo==null
                || orderNo.length()>64 || accountNo.length()>64 || tradeDate==null || items==null || items.isEmpty() || items.size()>200)
            throw invalid("请核对回报编号、交易单、账户、交易日和明细");
        List<Leg> sorted=new ArrayList<>();
        for(var row:items){
            if(row==null || row.deliveryNo()==null || row.fundCode()==null || row.direction()==null || row.result()==null
                    || !Set.of("SUCCESS","PARTIAL_SUCCESS","FAILED").contains(row.result()))
                throw invalid("交割单、基金、方向或结果无效");
            boolean failed="FAILED".equals(row.result());
            String reason=Objects.toString(row.reason(),"").trim();
            if(reason.length()>300 || ("SUCCESS".equals(row.result()) ? !reason.isEmpty() : reason.isEmpty()))
                throw invalid("部分成交及失败明细必须提供未成交原因，成功明细请留空");
            if(failed ? !zero(row.confirmedAmount()) || !zero(row.confirmedShare()) || !zero(row.nav())
                    : !positive(row.confirmedAmount(),6) || !positive(row.confirmedShare(),6) || !positive(row.nav(),8))
                throw invalid("请核对成交金额、份额和净值，失败明细不可带有成交数据");
            sorted.add(new Leg(row.deliveryNo(),row.fundCode(),row.direction(),row.result(),
                    failed?null:row.confirmedAmount().stripTrailingZeros(),failed?null:row.confirmedShare().stripTrailingZeros(),
                    failed?null:row.nav().stripTrailingZeros(),reason));
        }
        sorted.sort(Comparator.comparing(Leg::deliveryNo));
        boolean filled=sorted.stream().anyMatch(row->!"FAILED".equals(row.result()));
        if(filled!=(actualConfirmDate!=null) || (filled && actualConfirmDate.isBefore(tradeDate)))
            throw invalid("成交回报须提供不早于交易日的份额确认日，整单失败请留空");
        return new ChannelReport(receiptNo,orderNo,accountNo,tradeDate,actualConfirmDate,sorted);
    }
    SettlementConfirmRequest bind(long orderId,List<Target> targets) {
        var remaining=new HashMap<String,Target>();
        for(var t:targets) remaining.put(t.deliveryNo(),t);
        if(items.size()!=targets.size() || remaining.size()!=targets.size()) throw invalid("回报必须覆盖原单全部交割明细");
        var request=new SettlementConfirmRequest(); request.setOrderId(orderId);
        List<SettlementConfirmItemRequest> rows=new ArrayList<>();
        int full=0,failed=0;
        for(var leg:items) {
            var t=remaining.remove(leg.deliveryNo());
            if(t==null || !leg.fundCode().equals(t.fundCode()) || !leg.direction().equals(t.direction()))
                throw invalid("交割单重复或与原单的基金、方向不一致");
            var row=new SettlementConfirmItemRequest();
            row.setDeliveryId(t.id());row.setTradeDate(tradeDate);row.setResult(leg.result());
            if("FAILED".equals(leg.result())) failed++;
            else {
                boolean success="SUCCESS".equals(leg.result());
                if(success) full++;
                boolean sale=("SELL".equals(t.direction()) || "REDEEM".equals(t.direction())) && t.shares()!=null && t.shares().signum()>0;
                int cmp=sale?leg.confirmedShare().compareTo(t.shares()):leg.confirmedAmount().compareTo(t.amount());
                if(success?cmp!=0:cmp>=0) throw invalid("成交数量或金额与原单申请上限不符");
                row.setExecutionNav(leg.nav());row.setConfirmedAmount(leg.confirmedAmount());row.setConfirmedShare(leg.confirmedShare());
            }
            if(!leg.reason().isEmpty()) row.setErrorReason(leg.reason());
            rows.add(row);
        }
        request.setItems(rows);
        request.setActualConfirmDate(actualConfirmDate);
        request.setResult(full==items.size()?"SUCCESS":failed==items.size()?"FAILED":"PARTIAL_SUCCESS");
        return request;
    }
}
