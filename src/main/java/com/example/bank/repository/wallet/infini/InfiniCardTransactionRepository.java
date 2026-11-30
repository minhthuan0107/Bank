package com.example.bank.repository.wallet.infini;

import com.example.bank.entity.wallet.infini.InfiniCardTransaction;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;

public interface InfiniCardTransactionRepository extends JpaRepository<InfiniCardTransaction, Long> {

    @Modifying
    @Query("delete from InfiniCardTransaction t where t.cardId = :cardId")
    void deleteByCard(@Param("cardId") Long cardId);

    boolean existsByCardId(Long cardId);

    // History for one user (userId set) or for admins (userId null).
    @Query("""
        SELECT t
        FROM InfiniCardTransaction t, InfiniCard c, User u
        WHERE c.id = t.cardId AND u.id = t.userId
          AND (:userId IS NULL OR t.userId = :userId)
          AND (:username IS NULL OR LOWER(u.username) LIKE LOWER(CONCAT('%', :username, '%')))
          AND (:last4 IS NULL OR c.last4 LIKE CONCAT('%', :last4, '%'))
          AND (:merchant IS NULL OR LOWER(t.merchant) LIKE LOWER(CONCAT('%', :merchant, '%')))
          AND (:type IS NULL OR t.type = :type)
          AND (:status IS NULL OR t.status = :status)
          AND (:fromTime IS NULL OR t.transactionTime >= :fromTime)
          AND (:toTime IS NULL OR t.transactionTime <= :toTime)
        """)
    Page<InfiniCardTransaction> search(@Param("userId") Long userId,
                                       @Param("username") String username,
                                       @Param("last4") String last4,
                                       @Param("merchant") String merchant,
                                       @Param("type") String type,
                                       @Param("status") String status,
                                       @Param("fromTime") Instant fromTime,
                                       @Param("toTime") Instant toTime,
                                       Pageable pageable);
}
