package com.example.bank.repository.wallet;

import com.example.bank.entity.wallet.UserDepositAddress;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

@Repository
public interface UserDepositAddressRepository extends JpaRepository<UserDepositAddress, Long> {

    List<UserDepositAddress> findAllByUserId(Long userId);

    List<UserDepositAddress> findAllByUserIdIn(Collection<Long> userIds);
}
