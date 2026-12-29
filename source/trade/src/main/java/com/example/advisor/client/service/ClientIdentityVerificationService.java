package com.example.advisor.client.service;

import com.example.advisor.client.dto.ClientIdentityVerificationRequest;
import com.example.advisor.client.dto.ClientIdentityVerificationResponse;

public interface ClientIdentityVerificationService {

    ClientIdentityVerificationResponse status(String authorization, Long productId, String tradeScene);

    ClientIdentityVerificationResponse verify(String authorization, ClientIdentityVerificationRequest request);
}
