package com.example.bank.entity.wallet.infini;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;

/** One transaction of an Infini card, as of the last sync. type and status are lower case. */
@Entity
@Table(name = "infini_card_transactions")
@Getter
@Setter
public class InfiniCardTransaction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long cardId;

    @Column(nullable = false)
    private Long userId;

    @Column(nullable = false, length = 30)
    private String type;

    @Column(nullable = false, length = 30)
    private String status;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal amount;

    @Column(precision = 19, scale = 4)
    private BigDecimal fee;

    @Column(length = 10)
    private String currency;

    @Column(length = 255)
    private String merchant;

    @Column(precision = 19, scale = 4)
    private BigDecimal transactionAmount;

    @Column(length = 10)
    private String transactionCurrency;

    @Column
    private Instant transactionTime;

    @Column
    private Instant settledAt;

    @Column(nullable = false)
    private Instant syncedAt;
}
