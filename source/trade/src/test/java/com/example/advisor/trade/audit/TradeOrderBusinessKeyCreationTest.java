package com.example.advisor.trade.audit;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertTrue;

class TradeOrderBusinessKeyCreationTest {

    @Test
    void allProductionTradeOrderCreationEntrancesSetBusinessKeyBeforeInsert() throws IOException {
        Path root = Path.of("src/main/java/com/example/advisor/trade/service/impl");
        Pattern creation = Pattern.compile("TradeOrder\\s+order\\s*=\\s*new\\s+TradeOrder\\s*\\(\\s*\\)\\s*;");
        int checked = 0;

        for (Path file : Files.walk(root).filter(path -> path.toString().endsWith(".java")).toList()) {
            String source = Files.readString(file);
            Matcher matcher = creation.matcher(source);
            while (matcher.find()) {
                int insertIndex = source.indexOf("tradeOrderMapper.insert(order)", matcher.end());
                assertTrue(insertIndex > matcher.end(), "TradeOrder creation should be inserted through tradeOrderMapper in " + file);
                String creationBlock = source.substring(matcher.end(), insertIndex);
                assertTrue(creationBlock.contains("setBusinessKey"),
                        "TradeOrder creation must set businessKey before insert in " + file);
                checked++;
            }
        }

        assertTrue(checked >= 4, "Expected to cover rebalance, account rebalance, error retry and client trade creation paths");
    }
}
