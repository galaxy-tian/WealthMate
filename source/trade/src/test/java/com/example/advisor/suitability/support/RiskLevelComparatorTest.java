package com.example.advisor.suitability.support;

import org.junit.jupiter.api.Test;

import java.util.OptionalInt;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RiskLevelComparatorTest {

    private final RiskLevelComparator comparator = new RiskLevelComparator();

    @Test
    void supportsRiskAliasesCaseAndWhitespace() {
        assertTrue(comparator.supports(" low "));
        assertTrue(comparator.supports("R3"));
        assertTrue(comparator.supports("c5"));
        assertTrue(comparator.supports("4"));
        assertFalse(comparator.supports("UNKNOWN"));
        assertFalse(comparator.supports(" "));
    }

    @Test
    void riskValueNormalizesKnownLevels() {
        assertEquals(OptionalInt.of(1), comparator.riskValue("LOW"));
        assertEquals(OptionalInt.of(2), comparator.riskValue("medium_low"));
        assertEquals(OptionalInt.of(3), comparator.riskValue("C3"));
        assertEquals(OptionalInt.of(5), comparator.riskValue("r5"));
        assertTrue(comparator.riskValue(null).isEmpty());
    }

    @Test
    void matchesOnlyWhenCustomerRiskCoversProductRisk() {
        assertTrue(comparator.matches("R4", "MEDIUM"));
        assertTrue(comparator.matches("5", "C5"));
        assertFalse(comparator.matches("R2", "R4"));
        assertFalse(comparator.matches("UNKNOWN", "R1"));
        assertFalse(comparator.matches("R3", "UNKNOWN"));
    }

    @Test
    void higherKeepsRecognizedHigherRiskAndFallsBackForUnknowns() {
        assertEquals("R5", comparator.higher("R5", "R2"));
        assertEquals("C4", comparator.higher("R2", "C4"));
        assertEquals("R3", comparator.higher("UNKNOWN", "R3"));
        assertEquals("R2", comparator.higher("R2", "UNKNOWN"));
        assertEquals("LEFT", comparator.higher("LEFT", "RIGHT"));
    }
}
