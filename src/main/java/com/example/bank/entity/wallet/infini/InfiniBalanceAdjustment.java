package com.example.bank.entity.wallet.infini;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;

/** Audit row written whenever a balance sync changes money. */
@Entity
@Table(name = "infini_balance_adjustments")
@Getter
@Setter
public class InfiniBalanceAdjustment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long cardId;

    @Column(nullable = false)
    private Long userId;

    @Column(nullable = false, length = 20)
    private String cardStatus;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal previousBalance;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal providerBalance;

    @Column(nullable = false)
    private Instant createdAt;
}
