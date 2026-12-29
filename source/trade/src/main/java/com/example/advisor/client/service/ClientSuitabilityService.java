package com.example.advisor.client.service;

import com.example.advisor.client.dto.ClientSuitabilityCheckRequest;
import com.example.advisor.client.dto.ClientSuitabilityCheckResponse;

public interface ClientSuitabilityService {

    ClientSuitabilityCheckResponse check(String authorization, ClientSuitabilityCheckRequest request);
}
