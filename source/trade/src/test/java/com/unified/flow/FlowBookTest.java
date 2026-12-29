package com.unified.flow;

import java.math.BigDecimal;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.unified.flow.FlowBook.*;

class FlowBookTest {
    @Test void tiesAndDirection() {
        var items=List.of(new Item("a",200000),new Item("b",200000),new Item("c",200000),new Item("d",200000),new Item("e",200000));
        var raw=Map.of("a",BigDecimal.ZERO,"b",BigDecimal.ONE,"c",BigDecimal.ONE,"d",BigDecimal.TEN,"e",BigDecimal.TEN);
        var high=grade(items,raw,true);var low=grade(items,raw,false);
        assertEquals(0,high.get(0).score()); assertEquals(100,low.get(0).score());
        assertEquals(high.get(1).score(),high.get(2).score());
        assertTrue(high.get(4).ppm()>high.get(0).ppm());assertTrue(low.get(4).ppm()<low.get(0).ppm());
        assertEquals(1_000_000,high.stream().mapToInt(Grade::ppm).sum());
    }
    @Test void cappedWeightsReconcileForEveryBasketSize() {
        var random=new Random(1612);
        for(int n=4;n<=68;n++) {
            var items=new ArrayList<Item>();var values=new HashMap<String,BigDecimal>();int total=0;
            for(int i=0;i<n;i++) {
                String key=String.valueOf(i);int size=i==n-1?1_000_000-total:100+random.nextInt(2000);
                items.add(new Item(key,size));values.put(key,BigDecimal.valueOf(random.nextInt(20)));total+=size;
            }
            var grades=grade(items,values,true);
            assertEquals(1_000_000,grades.stream().mapToInt(Grade::ppm).sum());
            assertTrue(grades.stream().allMatch(g->g.ppm()>0 && g.ppm()<=300_000));
            assertEquals(300_000,grades.get(n-1).ppm());
        }
    }
    @Test void malformedFileNeverGetsToTheDatabase() {
        assertThrows(Invalid.class, () -> checkName("观察" + Character.toString(0x6f14) + Character.toString(0x793a)));
        var book=new FlowBook(null);
        assertThrows(Invalid.class,()->book.receive(new Upload("{\"digest\":\"x\",\"digest\":\"y\"}"),SIGNAL,2));
        assertThrows(Invalid.class,()->book.receive(new Upload("{\"account\":4}"),SIGNAL,2));
        assertThrows(Invalid.class,()->book.receive(new Upload("{} {}"),RESEARCH,2));
        assertThrows(Invalid.class,()->book.receive(new Upload("x".repeat(65537)),RESEARCH,2));
    }
}
