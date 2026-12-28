package com.example.advisor.auth.dto;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class AuthenticatedClient {

    private Long userId;
    private String username;
    private Long customerId;
    private String customerNo;
    private String customerName;
    private String mobile;
}
