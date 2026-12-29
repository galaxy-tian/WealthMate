package com.example.advisor.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.core.Ordered;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.stereotype.Component;
import org.springframework.util.StreamUtils;

import javax.sql.DataSource;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

@Component
@Profile("kingbase")
@ConditionalOnProperty(name = "app.kingbase-demo-migration.enabled", havingValue = "true")
public class KingbaseDemoMigrationRunner implements ApplicationRunner, Ordered {

    private static final Logger log = LoggerFactory.getLogger(KingbaseDemoMigrationRunner.class);
    private static final String[] SCRIPT_LOCATIONS = {
            "classpath:db/kingbase/V51__ai_conversation_history.sql",
            "classpath:db/kingbase/V54__seed_large_demo_data_for_showcase.sql",
            "classpath:db/kingbase/V55__polish_demo_ui_validation_data.sql",
            "classpath:db/kingbase/V56__client_purchase_flow_identity_and_account.sql",
            "classpath:db/kingbase/V57__fix_client_demo_rebalance_and_purchase_showcase.sql",
            "classpath:db/kingbase/V58__complete_rebalance_approval_demo_flow.sql",
            "classpath:db/kingbase/V59__finalize_transaction_demo_routes_and_ordering.sql",
            "classpath:db/kingbase/V60__make_transaction_demo_paths_actionable.sql",
            "classpath:db/kingbase/V61__polish_transaction_demo_presentation.sql",
            "classpath:db/kingbase/V62__standardize_client_showcase_flow_numbers.sql",
            "classpath:db/kingbase/V63__ensure_trade_error_detail_3853_showcase.sql",
            "classpath:db/kingbase/V64__business_no_counter_for_showcase_order_numbers.sql",
            "classpath:db/kingbase/V65__optimize_client_core_flow_queries.sql",
            "classpath:db/kingbase/V66__optimize_operation_trade_flow_indexes.sql",
            "classpath:db/kingbase/V67__ensure_showcase_trade_order_68876.sql"
    };

    private final DataSource dataSource;
    private final ResourceLoader resourceLoader;

    public KingbaseDemoMigrationRunner(DataSource dataSource, ResourceLoader resourceLoader) {
        this.dataSource = dataSource;
        this.resourceLoader = resourceLoader;
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE;
    }

    @Override
    public void run(ApplicationArguments args) throws Exception {
        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement()) {
            for (String scriptLocation : SCRIPT_LOCATIONS) {
                Resource resource = resourceLoader.getResource(scriptLocation);
                if (!resource.exists()) {
                    throw new IllegalStateException("Kingbase demo migration script not found: " + scriptLocation);
                }

                long startedAt = System.currentTimeMillis();
                String sql;
                try (var inputStream = resource.getInputStream()) {
                    sql = StreamUtils.copyToString(inputStream, StandardCharsets.UTF_8);
                }
                int statementCount = executeSqlScript(statement, sql);
                log.info("Applied Kingbase demo migration {} in {} ms",
                        scriptLocation,
                        System.currentTimeMillis() - startedAt);
                log.debug("Kingbase demo migration {} executed {} statement(s)", scriptLocation, statementCount);
            }
        }
    }

    private int executeSqlScript(Statement statement, String sql) throws Exception {
        List<String> statements = splitSqlStatements(sql);
        int executed = 0;
        for (String command : statements) {
            if (command.isBlank()) {
                continue;
            }
            statement.execute(command);
            executed++;
        }
        return executed;
    }

    private static List<String> splitSqlStatements(String sql) {
        List<String> statements = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inSingleQuote = false;
        boolean inDoubleQuote = false;
        boolean inLineComment = false;
        boolean inBlockComment = false;
        String dollarQuoteTag = null;

        for (int i = 0; i < sql.length(); i++) {
            char ch = sql.charAt(i);
            char next = i + 1 < sql.length() ? sql.charAt(i + 1) : '\0';

            if (inLineComment) {
                current.append(ch);
                if (ch == '\n' || ch == '\r') {
                    inLineComment = false;
                }
                continue;
            }

            if (inBlockComment) {
                current.append(ch);
                if (ch == '*' && next == '/') {
                    current.append(next);
                    i++;
                    inBlockComment = false;
                }
                continue;
            }

            if (dollarQuoteTag != null) {
                if (sql.startsWith(dollarQuoteTag, i)) {
                    current.append(dollarQuoteTag);
                    i += dollarQuoteTag.length() - 1;
                    dollarQuoteTag = null;
                } else {
                    current.append(ch);
                }
                continue;
            }

            if (inSingleQuote) {
                current.append(ch);
                if (ch == '\'' && next == '\'') {
                    current.append(next);
                    i++;
                } else if (ch == '\'') {
                    inSingleQuote = false;
                }
                continue;
            }

            if (inDoubleQuote) {
                current.append(ch);
                if (ch == '"' && next == '"') {
                    current.append(next);
                    i++;
                } else if (ch == '"') {
                    inDoubleQuote = false;
                }
                continue;
            }

            if (ch == '-' && next == '-') {
                current.append(ch).append(next);
                i++;
                inLineComment = true;
                continue;
            }

            if (ch == '/' && next == '*') {
                current.append(ch).append(next);
                i++;
                inBlockComment = true;
                continue;
            }

            if (ch == '\'') {
                current.append(ch);
                inSingleQuote = true;
                continue;
            }

            if (ch == '"') {
                current.append(ch);
                inDoubleQuote = true;
                continue;
            }

            if (ch == '$') {
                String tag = readDollarQuoteTag(sql, i);
                if (tag != null) {
                    current.append(tag);
                    i += tag.length() - 1;
                    dollarQuoteTag = tag;
                    continue;
                }
            }

            if (ch == ';') {
                String command = current.toString().trim();
                if (!command.isBlank()) {
                    statements.add(command);
                }
                current.setLength(0);
                continue;
            }

            current.append(ch);
        }

        String command = current.toString().trim();
        if (!command.isBlank()) {
            statements.add(command);
        }
        return statements;
    }

    private static String readDollarQuoteTag(String sql, int start) {
        int end = sql.indexOf('$', start + 1);
        if (end < 0) {
            return null;
        }
        for (int i = start + 1; i < end; i++) {
            char ch = sql.charAt(i);
            if (!Character.isLetterOrDigit(ch) && ch != '_') {
                return null;
            }
        }
        return sql.substring(start, end + 1);
    }
}
