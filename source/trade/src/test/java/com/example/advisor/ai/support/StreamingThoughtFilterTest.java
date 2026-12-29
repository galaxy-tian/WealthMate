package com.example.advisor.ai.support;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class StreamingThoughtFilterTest {

    @Test
    void filtersThinkBlockInSingleChunk() {
        assertEquals("final answer", StreamingThoughtFilter.filterComplete("<think>secret</think>final answer"));
    }

    @Test
    void filtersThinkTagsSplitAcrossChunks() {
        StreamingThoughtFilter filter = new StreamingThoughtFilter();

        String output = filter.filterDelta("hello <thi")
                + filter.filterDelta("nk>secret")
                + filter.filterDelta("</thi")
                + filter.filterDelta("nk> world")
                + filter.finish();

        assertEquals("hello  world", output);
    }

    @Test
    void keepsChineseTextOutsideThinkBlocks() {
        StreamingThoughtFilter filter = new StreamingThoughtFilter();

        String output = filter.filterDelta("组合")
                + filter.filterDelta("<think>推理</think>")
                + filter.filterDelta("诊断")
                + filter.finish();

        assertEquals("组合诊断", output);
    }
}
