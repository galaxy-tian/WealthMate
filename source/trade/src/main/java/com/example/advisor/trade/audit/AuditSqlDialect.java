package com.example.advisor.trade.audit;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class AuditSqlDialect {

    private static final Pattern GROUP_CONCAT_PATTERN = Pattern.compile(
            "GROUP_CONCAT\\((DISTINCT\\s+)?(.+?)\\s+ORDER BY\\s+(.+?)\\s+SEPARATOR\\s+'([^']*)'\\)",
            Pattern.CASE_INSENSITIVE | Pattern.DOTALL);

    private static final Pattern NULL_SAFE_EQUALS_PATTERN = Pattern.compile(
            "\\(([^()]+?)\\s+<=>\\s+([^()]+?)\\)");

    private static final Pattern TIMESTAMPDIFF_DAY_PATTERN = Pattern.compile(
            "TIMESTAMPDIFF\\(DAY,\\s*DATE\\(tf\\.flow_time\\),\\s*"
                    + "COALESCE\\(f\\.charge_date,\\s*f\\.fee_date,\\s*DATE\\(f\\.create_time\\),\\s*DATE\\(f\\.created_at\\)\\)\\)",
            Pattern.CASE_INSENSITIVE | Pattern.DOTALL);

    private AuditSqlDialect() {
    }

    static String adapt(Connection connection, String sql) throws SQLException {
        String productName = connection.getMetaData().getDatabaseProductName();
        if (!isPostgresFamily(productName)) {
            return sql;
        }
        return toPostgresFamily(sql);
    }

    private static boolean isPostgresFamily(String productName) {
        String normalized = productName == null ? "" : productName.toLowerCase(Locale.ROOT);
        return normalized.contains("kingbase") || normalized.contains("postgresql");
    }

    private static String toPostgresFamily(String sql) {
        String adapted = replaceGroupConcat(sql);
        adapted = TIMESTAMPDIFF_DAY_PATTERN.matcher(adapted).replaceAll(
                "(CAST(COALESCE(f.charge_date, f.fee_date, DATE(f.create_time), DATE(f.created_at)) AS DATE) "
                        + "- CAST(tf.flow_time AS DATE))");
        adapted = NULL_SAFE_EQUALS_PATTERN.matcher(adapted).replaceAll("($1 IS NOT DISTINCT FROM $2)");
        adapted = adapted.replaceAll("(?i)CAST\\(([^)]+)\\s+AS\\s+CHAR\\)", "CAST($1 AS VARCHAR)");
        return adapted;
    }

    private static String replaceGroupConcat(String sql) {
        Matcher matcher = GROUP_CONCAT_PATTERN.matcher(sql);
        StringBuffer buffer = new StringBuffer();
        while (matcher.find()) {
            String distinct = matcher.group(1) == null ? "" : "DISTINCT ";
            String expression = matcher.group(2).trim();
            String orderBy = matcher.group(3).trim();
            String separator = matcher.group(4).replace("'", "''");
            String orderExpression = distinct.isEmpty() ? orderBy : "CAST(" + expression + " AS VARCHAR)";
            String replacement = "STRING_AGG(" + distinct + "CAST(" + expression + " AS VARCHAR), '"
                    + separator + "' ORDER BY " + orderExpression + ")";
            matcher.appendReplacement(buffer, Matcher.quoteReplacement(replacement));
        }
        matcher.appendTail(buffer);
        return buffer.toString();
    }
}
