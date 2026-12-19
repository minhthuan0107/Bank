package com.example.bank.entity.wallet;

import com.example.bank.common.model.BaseEntity;
import com.example.bank.enums.wallet.CryptoNetwork;
import com.example.bank.enums.wallet.Stablecoin;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.util.Comparator;

// An address a user sends deposits to, entered by an admin. A user has at most two,
// one per currency and network (unique key on user_id, currency, network).
@Entity
@Table(name = "user_deposit_addresses")
@Getter
@Setter
public class UserDepositAddress extends BaseEntity {

    // Stable order for showing a user's addresses.
    public static final Comparator<UserDepositAddress> DISPLAY_ORDER =
            Comparator.comparing((UserDepositAddress a) -> a.getCurrency().ordinal())
                    .thenComparing(a -> a.getNetwork().ordinal());

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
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
