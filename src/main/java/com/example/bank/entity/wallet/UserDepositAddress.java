package com.example.bank.entity.wallet;

import com.example.bank.common.model.BaseEntity;
import com.example.bank.enums.wallet.CryptoNetwork;
import com.example.bank.enums.wallet.Stablecoin;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

// The address a user sends deposits to. Each user has one, entered by an admin.
@Entity
@Table(name = "user_deposit_addresses")
@Getter
@Setter
public class UserDepositAddress extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false, unique = true)
    private Long userId;

    @Enumerated(EnumType.STRING)
    @Column(name = "currency", nullable = false, length = 10)
    private Stablecoin currency;

    @Enumerated(EnumType.STRING)
    @Column(name = "network", nullable = false, length = 20)
    private CryptoNetwork network;

    @Column(name = "address", nullable = false, length = 255)
    private String address;
}
