package com.example.advisor.trade.support;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

public final class BusinessNoGenerator {

    private static final DateTimeFormatter DAY_FORMATTER = DateTimeFormatter.BASIC_ISO_DATE;
    private static final Map<String, AtomicLong> SEQUENCES = new ConcurrentHashMap<>();

    private BusinessNoGenerator() {
    }

    public static String next(String prefix, long existingCount) {
        String day = LocalDate.now().format(DAY_FORMATTER);
        String key = prefix + day;
        long value = SEQUENCES
                .computeIfAbsent(key, ignored -> new AtomicLong(existingCount))
                .incrementAndGet();
        return prefix + day + String.format("%04d", value);
    }
}
