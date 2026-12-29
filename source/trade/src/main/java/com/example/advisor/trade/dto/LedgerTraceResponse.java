package com.example.advisor.trade.dto;

import com.example.advisor.trade.entity.DeliveryOrder;
import com.example.advisor.trade.entity.ErrorTradeRecord;
import com.example.advisor.trade.entity.FeeDetail;
import com.example.advisor.trade.entity.PositionChangeLog;
import com.example.advisor.trade.entity.TradeOrder;
import com.example.advisor.trade.entity.TransactionFlow;
import com.example.advisor.trade.entity.WealthAccountAsset;
import lombok.Data;

import java.util.ArrayList;
import java.util.List;

@Data
public class LedgerTraceResponse {
    private List<RetrySummary> retrySummaries = new ArrayList<>();

    private String accountNo;
    private TradeOrder tradeOrder;
    private DeliveryOrder deliveryOrder;
    private List<DeliveryOrder> deliveries = new ArrayList<>();
    private List<PositionChangeLog> positionChanges = new ArrayList<>();
    private List<TransactionFlow> transactionFlows = new ArrayList<>();
    private List<FeeDetail> fees = new ArrayList<>();
    private List<WealthAccountAsset> assetSnapshots = new ArrayList<>();
    private List<ErrorTradeRecord> errorRecords = new ArrayList<>();
    private List<TradeOrder> retryOrders = new ArrayList<>();
    private List<ChainNode> chainNodes = new ArrayList<>();
    private List<String> consistencyMessages = new ArrayList<>();

    @Data
    public static class ChainNode {
        private String nodeKey;
        private String nodeName;
        private String status;
        private String statusText;
        private String message;
    }
}
