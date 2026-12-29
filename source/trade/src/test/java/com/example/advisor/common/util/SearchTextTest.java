package com.example.advisor.common.util;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SearchTextTest {
    @Test void matchesAnywhereButNotAcrossFields() {
        for (String value : new String[]{"AB", "ABC", "ABCD", "EABC", "eab", "EabC"}) {
            assertTrue(SearchText.matches(" ab ", null, value));
        }
        assertTrue(SearchText.matches("均衡", "溪桥均衡配置"));
        assertTrue(SearchText.matches("  ", (String) null));
        assertFalse(SearchText.matches("AB", "A", "B", null));
        assertFalse(SearchText.matches("AB", "ACB"));
        assertFalse(SearchText.matches("null", (String) null));
    }

    @Test void wildcardCharactersAreLiteral() {
        assertTrue(SearchText.matches("_%", "x_%y"));
        assertFalse(SearchText.matches("_%", "anything"));
        assertEquals("a\\_b\\%c\\\\d", SearchText.likeLiteral(" a_b%c\\d "));
        assertNull(SearchText.likeLiteral(null));
    }
}
