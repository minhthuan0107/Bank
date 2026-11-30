package com.example.bank.entity.wallet.infini;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

/** Audit row of an admin decision on an order held for review. */
@Entity
@Table(name = "infini_order_resolutions")
@Getter
@Setter
public class InfiniOrderResolution {

    public static final String CREATION = "CREATION";
    public static final String FUNDING = "FUNDING";
    public static final String COMPLETED = "COMPLETED";
    public static final String FAILED = "FAILED";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 10)
    private String orderKind;

    @Column(nullable = false, length = 36)
    private String requestId;

    @Column(nullable = false)
    private Long adminId;

    @Column(nullable = false, length = 10)
    private String decision;

    @Column(nullable = false, length = 500)
    private String note;

    @Column(length = 100)
    private String previousReason;

    @Column(length = 100)
    private String providerTxId;

    @Column(nullable = false)
    private Instant createdAt;
}
