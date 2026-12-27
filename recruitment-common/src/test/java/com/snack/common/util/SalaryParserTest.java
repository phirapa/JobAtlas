package com.snack.common.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class SalaryParserTest {

    @Test
    void parsesKRange() {
        SalaryParser.SalaryRange range = SalaryParser.parse("15k-25k");
        assertEquals(15.0, range.getMin());
        assertEquals(25.0, range.getMax());
        assertEquals(20.0, range.getAvg());
    }

    @Test
    void parsesWanRange() {
        SalaryParser.SalaryRange range = SalaryParser.parse("1.5-2.5万");
        assertEquals(15.0, range.getMin());
        assertEquals(25.0, range.getMax());
    }

    @Test
    void parsesMixedUnits() {
        SalaryParser.SalaryRange range = SalaryParser.parse("8千-1.2万");
        assertEquals(8.0, range.getMin());
        assertEquals(12.0, range.getMax());
        assertEquals(10.0, range.getAvg());
    }

    @Test
    void parsesAnnualSalary() {
        SalaryParser.SalaryRange range = SalaryParser.parse("20-30万/年");
        assertEquals(16.67, range.getMin());
        assertEquals(25.0, range.getMax());
    }

    @Test
    void ignoresThirteenMonthsSuffix() {
        SalaryParser.SalaryRange range = SalaryParser.parse("15-25K·13薪");
        assertEquals(15.0, range.getMin());
        assertEquals(25.0, range.getMax());
    }

    @Test
    void parsesSingleValue() {
        SalaryParser.SalaryRange range = SalaryParser.parse("10k以上");
        assertEquals(10.0, range.getMin());
        assertEquals(10.0, range.getMax());
    }

    @Test
    void returnsNullForNegotiable() {
        assertNull(SalaryParser.parse("面议"));
        assertNull(SalaryParser.parse(""));
        assertNull(SalaryParser.min("薪资面议"));
    }
}
