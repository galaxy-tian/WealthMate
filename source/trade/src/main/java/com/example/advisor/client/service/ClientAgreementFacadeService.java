package com.example.advisor.client.service;

import com.example.advisor.client.dto.ClientAgreementResponse;
import com.example.advisor.client.dto.ClientAgreementSignRequest;

import java.util.List;

public interface ClientAgreementFacadeService {

    List<ClientAgreementResponse> required(String authorization, Long productId);

    ClientAgreementResponse detail(String authorization, Long templateId, Long productId);

    ClientAgreementResponse sign(String authorization, Long templateId, ClientAgreementSignRequest request);

    List<ClientAgreementResponse> signed(String authorization, Long productId);
}
