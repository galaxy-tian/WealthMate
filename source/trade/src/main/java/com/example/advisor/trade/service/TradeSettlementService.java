package com.example.advisor.trade.service;

import com.example.advisor.trade.dto.SettlementConfirmRequest;

public interface TradeSettlementService {

    void confirmSettlement(SettlementConfirmRequest request);
    void confirmChannelSettlement(SettlementConfirmRequest request);
}
