package com.example.bank.repository.wallet.infini;

import com.example.bank.entity.wallet.infini.InfiniCardTransaction;
import com.example.bank.projection.UserSpentProjection;
import com.example.bank.repository.projection.AdminCardTransactionStatisticsProjection;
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

    // Net spend per user for cashback: completed purchases minus completed refunds and reversals.
    // Fees are excluded. Every user with a transaction in the period is returned, also with 0.
    @Query("""
            SELECT t.userId AS userId, SUM(CASE
                       WHEN t.status = 'completed' AND t.type = 'consume' THEN ABS(t.amount)
                       WHEN t.status = 'completed' AND t.type IN ('refund', 'reversal') THEN -ABS(t.amount)
                       ELSE 0
                   END) AS totalSpent
            FROM InfiniCardTransaction t
            WHERE t.transactionTime >= :start AND t.transactionTime < :end
              AND (t.currency IS NULL OR t.currency = 'USD')
            GROUP BY t.userId
            ORDER BY t.userId
            """)
    java.util.List<UserSpentProjection> sumSpentPerUser(@Param("start") Instant start, @Param("end") Instant end);

    // Same rule for one user; null when there is no transaction.
    @Query("""
            SELECT SUM(CASE
                       WHEN t.status = 'completed' AND t.type = 'consume' THEN ABS(t.amount)
                       WHEN t.status = 'completed' AND t.type IN ('refund', 'reversal') THEN -ABS(t.amount)
                       ELSE 0
                   END)
            FROM InfiniCardTransaction t
            WHERE t.userId = :userId AND t.transactionTime >= :start AND t.transactionTime < :end
              AND (t.currency IS NULL OR t.currency = 'USD')
            """)
    java.math.BigDecimal sumSpentByUser(@Param("userId") Long userId, @Param("start") Instant start,
                                        @Param("end") Instant end);

    // Admin statistics of one user: purchases by state, and completed refunds/reversals as "reversed".
    @Query("""
            SELECT
                COALESCE(SUM(CASE WHEN t.type IN ('consume') AND t.status IN ('completed') THEN 1 ELSE 0 END), 0) AS postedCount,
                COALESCE(SUM(CASE WHEN t.type IN ('consume') AND t.status IN ('completed') THEN ABS(t.amount) ELSE 0 END), 0) AS postedAmount,
                COALESCE(SUM(CASE WHEN t.type IN ('consume') AND t.status IN ('pending', 'authorized') THEN 1 ELSE 0 END), 0) AS pendingCount,
                COALESCE(SUM(CASE WHEN t.type IN ('consume') AND t.status IN ('pending', 'authorized') THEN ABS(t.amount) ELSE 0 END), 0) AS pendingAmount,
                COALESCE(SUM(CASE WHEN t.type IN ('consume') AND t.status IN ('failed') THEN 1 ELSE 0 END), 0) AS failedCount,
                COALESCE(SUM(CASE WHEN t.type IN ('consume') AND t.status IN ('failed') THEN ABS(t.amount) ELSE 0 END), 0) AS failedAmount,
                COALESCE(SUM(CASE WHEN t.type IN ('refund', 'reversal') AND t.status IN ('completed') THEN 1 ELSE 0 END), 0) AS reversedCount,
                COALESCE(SUM(CASE WHEN t.type IN ('refund', 'reversal') AND t.status IN ('completed') THEN ABS(t.amount) ELSE 0 END), 0) AS reversedAmount
            FROM InfiniCardTransaction t
            WHERE t.userId = :userId
            """)
    AdminCardTransactionStatisticsProjection getAdminUserStatistics(@Param("userId") Long userId);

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
