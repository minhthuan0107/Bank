package com.example.bank.service.cashback;

import com.example.bank.entity.wallet.CashbackRule;
import com.example.bank.entity.wallet.UserCashbackMonthly;
import com.example.bank.enums.wallet.CashbackStatus;
import com.example.bank.projection.UserSpentProjection;
import com.example.bank.repository.wallet.UserCashbackMonthlyRepository;
import com.example.bank.scheduler.CashbackBatchProcessor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CashbackBatchProcessorTest {
    @Mock UserCashbackMonthlyRepository monthly;
    @InjectMocks CashbackBatchProcessor processor;
    @Captor ArgumentCaptor<List<UserCashbackMonthly>> saved;

    private final List<CashbackRule> rules = List.of(CashbackRule.builder()
            .minSpent(new BigDecimal("100")).cashbackPercent(new BigDecimal("2")).isActive(true).build());

    private static UserSpentProjection spent(long userId, String amount) {
        return new UserSpentProjection() {
            public Long getUserId() { return userId; }
            public BigDecimal getTotalSpent() { return new BigDecimal(amount); }
        };
    }

    private UserCashbackMonthly existing(CashbackStatus status) {
        UserCashbackMonthly row = UserCashbackMonthly.builder().userId(1L).month("2026-11")
                .totalSpent(new BigDecimal("500")).cashbackAmount(new BigDecimal("10"))
                .percent(new BigDecimal("2")).status(status).build();
        when(monthly.findForUpdate(any(), any())).thenReturn(List.of(row));
        return row;
    }

    @Test void createsPendingCashback() {
        processor.processBatch(List.of(spent(1, "250")), rules, "2026-11");
        verify(monthly).saveAll(saved.capture());
        var row = saved.getValue().get(0);
        assertEquals(0, row.getCashbackAmount().compareTo(new BigDecimal("5")));
        assertEquals(CashbackStatus.PENDING, row.getStatus());
    }

    @Test void refundsBelowTheTierRemoveThePendingAmount() {
        var row = existing(CashbackStatus.PENDING);
        processor.processBatch(List.of(spent(1, "40")), rules, "2026-11");
        verify(monthly).delete(row);
        verify(monthly, never()).saveAll(any());
    }

    @Test void approvedCashbackIsNeverChanged() {
        existing(CashbackStatus.APPROVED);
        processor.processBatch(List.of(spent(1, "0")), rules, "2026-11");
        verify(monthly, never()).delete(any());
        verify(monthly, never()).saveAll(any());
    }

    @Test void negativeSpendCreatesNothing() {
        processor.processBatch(List.of(spent(1, "-30")), rules, "2026-11");
        verify(monthly, never()).saveAll(any());
    }
}
