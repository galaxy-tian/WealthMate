package com.example.advisor.trade.dto;

import lombok.Data;

import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
public class ReconciliationSummaryResponse extends TraceMetrics {

    private long openIssueCount;
    private long p0IssueCount;
    private long p1IssueCount;
    private long p2IssueCount;
    private long pendingManualEvidenceCount;
    private long blockedIssueCount;
}
