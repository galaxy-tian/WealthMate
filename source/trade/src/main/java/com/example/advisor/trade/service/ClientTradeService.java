package com.example.advisor.trade.service;

import com.example.advisor.trade.dto.ClientTradeRequest;
import com.example.advisor.trade.dto.ClientPurchasePreviewRequest;
import com.example.advisor.trade.dto.ClientPurchaseSubmitRequest;
import com.example.advisor.trade.dto.ClientRedemptionPreviewRequest;
import com.example.advisor.trade.dto.ClientRedemptionSubmitRequest;
import com.example.advisor.trade.dto.ClientTradePreviewResponse;
import com.example.advisor.trade.dto.ClientTradeSubmitResponse;

public interface ClientTradeService {

    Long buyPortfolio(String authorization, ClientTradeRequest request);

    Long redeemPortfolio(String authorization, ClientTradeRequest request);

    ClientTradePreviewResponse previewPurchase(String authorization, ClientPurchasePreviewRequest request);

    ClientTradeSubmitResponse submitPurchase(String authorization, ClientPurchaseSubmitRequest request);

    ClientTradePreviewResponse previewRedemption(String authorization, ClientRedemptionPreviewRequest request);

    ClientTradeSubmitResponse submitRedemption(String authorization, ClientRedemptionSubmitRequest request);

    ClientTradeSubmitResponse resultByClientRequestId(String authorization, String tradeType, String clientRequestId);
}
