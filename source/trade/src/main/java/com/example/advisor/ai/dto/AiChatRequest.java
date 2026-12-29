package com.example.advisor.ai.dto;

import com.example.advisor.ai.enums.AiChatScene;
import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.util.HashSet;
import java.util.Set;

@Data
public class AiChatRequest {

    private static final Set<String> FORBIDDEN_IDENTITY_FIELDS = Set.of(
            "customerId", "customer_id", "userId", "user_id", "accountId", "account_id",
            "portfolioId", "portfolio_id", "user", "difyUser", "dify_user");

    @NotBlank(message = "问题不能为空")
    private String query;

    private String conversationId;

    private String clientRequestId;

    private AiChatScene scene;

    private String fundCode;

    @JsonIgnore
    private final Set<String> submittedIdentityFields = new HashSet<>();

    @JsonAnySetter
    public void recordUnsupportedField(String name, Object value) {
        if (FORBIDDEN_IDENTITY_FIELDS.contains(name)) {
            submittedIdentityFields.add(name);
        }
    }

    @JsonIgnore
    public boolean hasSubmittedIdentityFields() {
        return !submittedIdentityFields.isEmpty();
    }
}
