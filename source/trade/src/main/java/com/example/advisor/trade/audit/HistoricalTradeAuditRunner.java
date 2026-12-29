package com.example.advisor.trade.audit;

import com.example.advisor.trade.audit.HistoricalTradeAuditService.AuditRunResult;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.stereotype.Component;

import java.nio.file.Path;

@Component
@RequiredArgsConstructor
@Slf4j
public class HistoricalTradeAuditRunner implements ApplicationRunner {

    private final HistoricalTradeAuditService auditService;
    private final TradeExceptionChainAuditService exceptionChainAuditService;
    private final P0OverdeliveryAuditService p0OverdeliveryAuditService;
    private final P0RepairApprovalAuditService p0RepairApprovalAuditService;
    private final ConfigurableApplicationContext applicationContext;

    @Value("${audit.historical-trade.enabled:false}")
    private boolean enabled;

    @Value("${audit.historical-trade.exit-after-run:false}")
    private boolean exitAfterRun;

    @Value("${audit.historical-trade.output-dir:audit-output}")
    private String outputDir;

    @Override
    public void run(ApplicationArguments args) throws Exception {
        if (!enabled) {
            return;
        }
        AuditRunResult result = auditService.runAudit(Path.of(outputDir));
        TradeExceptionChainAuditService.ExceptionAuditRunResult exceptionResult =
                exceptionChainAuditService.runAudit(Path.of(outputDir));
        P0OverdeliveryAuditService.P0AuditRunResult p0Result =
                p0OverdeliveryAuditService.runAudit(Path.of(outputDir));
        P0RepairApprovalAuditService.RepairApprovalRunResult repairApprovalResult =
                p0RepairApprovalAuditService.runAudit(Path.of(outputDir));
        log.info("历史交易只读审计完成 outputDir={}, repeatGroups={}, nullKeyGroups={}, parentExceptions={}, violations={}",
                result.outputDir(), result.duplicateGroupCount(), result.nullBusinessKeyGroupCount(),
                result.parentExceptionCount(), result.consistencyViolationCount());
        log.info("失败费用与差错补单专项审计完成 outputDir={}, feeRows={}, distinctFeeIssues={}, errorViolations={}, errorChains={}, manualReviewRows={}",
                exceptionResult.outputDir(), exceptionResult.feeRawCount(), exceptionResult.distinctFeeIssueCount(),
                exceptionResult.errorViolationCount(), exceptionResult.errorChainCount(), exceptionResult.manualReviewCount());
        log.info("P0超额交割只读审计完成 outputDir={}, timelineRows={}, positionRows={}, cashRows={}, repairRows={}, dryRunRows={}",
                p0Result.outputDir(), p0Result.timelineCount(), p0Result.positionCount(), p0Result.cashCount(),
                p0Result.repairPlanCount(), p0Result.dryRunCount());
        log.info("P0证据补齐与人工审批包生成完成 outputDir={}, evidenceMatrixRows={}, precheckRows={}, approvalRows={}",
                repairApprovalResult.outputDir(), repairApprovalResult.evidenceMatrixCount(),
                repairApprovalResult.precheckCount(), repairApprovalResult.manualApprovalCount());
        if (exitAfterRun) {
            int exitCode = SpringApplication.exit(applicationContext, () -> 0);
            System.exit(exitCode);
        }
    }
}
