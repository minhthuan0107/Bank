package com.example.bank.service.cashback.admin.impl;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CashbackMonthsTest {
    @Test void previousMonthIsRecalculatedDuringTheFirstWeek() {
        assertEquals(List.of(YearMonth.of(2026, 12), YearMonth.of(2027, 1)),
                CashbackBatchService.monthsToCalculate(LocalDate.of(2027, 1, 7)));
        assertEquals(List.of(YearMonth.of(2027, 1)),
                CashbackBatchService.monthsToCalculate(LocalDate.of(2027, 1, 8)));
    }
}
