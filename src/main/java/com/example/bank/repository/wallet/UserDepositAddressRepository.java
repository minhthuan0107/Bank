package com.example.bank.repository.wallet;

import com.example.bank.entity.wallet.UserDepositAddress;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface UserDepositAddressRepository extends JpaRepository<UserDepositAddress, Long> {

    Optional<UserDepositAddress> findByUserId(Long userId);

    List<UserDepositAddress> findAllByUserIdIn(Collection<Long> userIds);
}
