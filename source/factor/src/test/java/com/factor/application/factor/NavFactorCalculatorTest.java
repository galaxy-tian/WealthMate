package com.factor.application.factor;

import com.unified.flow.NavFactorCalculator;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class NavFactorCalculatorTest {
    @Test void partialWindowDoesNotInventLongHistory() {
        var rows=NavFactorCalculator.metrics(List.of(1d,2d,3d,4d,5d),1.42);
        assertEquals(1.42,rows.get("NAV"),1e-9);
        assertEquals(5,rows.get("DAILY_RETURN"),1e-9);
        assertEquals((1.01*1.02*1.03*1.04*1.05-1)*100,rows.get("RET_5"),1e-9);
        assertFalse(rows.containsKey("RET_21"));
        assertFalse(rows.containsKey("BALANCED"));
    }
    @Test void flatNavNeverProducesArtificialSharpe() {
        var rows=NavFactorCalculator.metrics(Collections.nCopies(252,0d),1d);
        assertFalse(rows.containsKey("SHARPE_252"));
        assertEquals(0,rows.get("MDD_252"));
        assertEquals(0,rows.get("VOL_252"));
        assertEquals(50,rows.get("MOMENTUM"));
        assertEquals(100,rows.get("STABILITY"));
        assertEquals(75,rows.get("BALANCED"));
    }
    @Test void constantNonzeroReturnHasNoSharpe(){
        assertFalse(NavFactorCalculator.metrics(Collections.nCopies(252,0.1d),1d).containsKey("SHARPE_252"));
    }
    @Test void lossUsesPeakAndPercentUnits() {
        List<Double> rates=new ArrayList<>(Collections.nCopies(250,0d));
        rates.add(10d);
        rates.add(-20d);
        var rows=NavFactorCalculator.metrics(rates,0.88);
        assertEquals(-12,rows.get("RET_252"),1e-9);
        assertEquals(20,rows.get("MDD_252"),1e-9);
        assertEquals(Math.sqrt((500d-100d/252)*252/251),rows.get("VOL_252"),1e-9);
        assertEquals(26,rows.get("MOMENTUM"),1e-9);
        assertEquals((rows.get("STABILITY")+26)/2,rows.get("BALANCED"),1e-9);
    }
}
