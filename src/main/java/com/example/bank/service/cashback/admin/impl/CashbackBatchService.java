package com.example.bank.service.cashback.admin.impl;

import com.example.bank.entity.wallet.CashbackRule;
import com.example.bank.projection.UserSpentProjection;
import com.example.bank.repository.wallet.infini.InfiniCardTransactionRepository;
import com.example.bank.repository.wallet.CashbackRuleRepository;
import com.example.bank.scheduler.CashbackBatchProcessor;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class CashbackBatchService {

    private final InfiniCardTransactionRepository cardTransactions;
    private final CashbackRuleRepository ruleRepository;
    private final CashbackBatchProcessor batchProcessor;

    private static final int BATCH_SIZE = 200;
    // Purchases can complete or be refunded after the month ended.
    private static final int PREVIOUS_MONTH_DAYS = 7;

    public void generateMonthlyCashback() {
        for (YearMonth month : monthsToCalculate(java.time.LocalDate.now(ZoneOffset.UTC))) {
            generate(month);
        }
    }

    static List<YearMonth> monthsToCalculate(java.time.LocalDate today) {
        YearMonth current = YearMonth.from(today);
        return today.getDayOfMonth() <= PREVIOUS_MONTH_DAYS
                ? List.of(current.minusMonths(1), current)
                : List.of(current);
    }

    private void generate(YearMonth ym) {
        String month = ym.toString();

        Instant start = ym.atDay(1)
                .atStartOfDay(ZoneOffset.UTC)
                .toInstant();

        Instant end = ym.plusMonths(1)
                .atDay(1)
                .atStartOfDay(ZoneOffset.UTC)
                .toInstant();

        // ===== SUM tất cả user =====
        List<UserSpentProjection> all =
                cardTransactions.sumSpentPerUser(start, end);

        if (all.isEmpty()) {
            log.info("No cashback transaction data found month={}", month);
            return;
        }

        // ===== Load rules =====
        List<CashbackRule> rules =
                ruleRepository.findAllByIsActiveTrueOrderByMinSpentAsc();

        if (rules.isEmpty()) {
            log.warn("No active cashback rules found. Skip cashback batch month={}", month);
            return;
        }

        // ===== Chia batch =====
        for (int i = 0; i < all.size(); i += BATCH_SIZE) {
            List<UserSpentProjection> batch =
                    all.subList(i, Math.min(i + BATCH_SIZE, all.size()));

            batchProcessor.processBatch(batch, rules, month);
        }

        log.info("End cashback monthly batch month={} totalUsers={}", month, all.size());
    }
}