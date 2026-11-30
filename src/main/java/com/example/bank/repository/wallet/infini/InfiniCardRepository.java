package com.example.bank.repository.wallet.infini;

import com.example.bank.entity.wallet.infini.InfiniCard;
import com.example.bank.enums.wallet.CardLockedBy;
import com.example.bank.enums.wallet.CardStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.Optional;

public interface InfiniCardRepository extends JpaRepository<InfiniCard, Long> {

    long countByUserId(Long userId);

    @Query("select c.userId from InfiniCard c where c.id = :id")
    Optional<Long> findOwnerId(@Param("id") Long id);

    @Query("select c.id from InfiniCard c where c.userId = :userId and c.status = :status and c.lockedBy = :lockedBy")
    java.util.List<Long> findIdsByUserIdAndLockedBy(@Param("userId") Long userId, @Param("status") CardStatus status,
                                                    @Param("lockedBy") CardLockedBy lockedBy);

    Optional<InfiniCard> findByInfiniCardId(String infiniCardId);

    // Cards not synced since "before", oldest first (never synced first).
    @Query("select c.id from InfiniCard c where c.status in ('ACTIVE', 'BLOCKED') " +
           "and (c.syncedAt is null or c.syncedAt < :before) order by c.syncedAt asc nulls first")
    java.util.List<Long> findIdsToSync(@Param("before") java.time.Instant before, Pageable pageable);

    @Query("select c.id from InfiniCard c where c.userId = :userId and c.status in ('ACTIVE', 'BLOCKED') " +
           "and (c.syncedAt is null or c.syncedAt < :before) order by c.syncedAt asc nulls first")
    java.util.List<Long> findUserIdsToSync(@Param("userId") Long userId, @Param("before") java.time.Instant before,
                                           Pageable pageable);

    @org.springframework.data.jpa.repository.Modifying
    @Query("update InfiniCard c set c.syncedAt = :now where c.id = :id")
    void markSynced(@Param("id") Long id, @Param("now") java.time.Instant now);

    // Owner search. cardNumber matches the last four digits.
    @Query("""
        SELECT c
        FROM InfiniCard c
        WHERE c.userId = :userId
          AND (:cardNumber IS NULL OR c.last4 LIKE CONCAT('%', :cardNumber, '%'))
          AND (:cardName IS NULL OR LOWER(c.name) LIKE LOWER(CONCAT('%', :cardName, '%')))
          AND (:status IS NULL OR c.status = :status)
          AND (:fromTime IS NULL OR c.createdAt >= :fromTime)
          AND (:toTime IS NULL OR c.createdAt <= :toTime)
        """)
    Page<InfiniCard> search(@Param("userId") Long userId,
                            @Param("cardNumber") String cardNumber,
                            @Param("cardName") String cardName,
                            @Param("status") CardStatus status,
                            @Param("fromTime") java.time.Instant fromTime,
                            @Param("toTime") java.time.Instant toTime,
                            Pageable pageable);

    @Query("""
            SELECT
            COALESCE(SUM(CASE WHEN c.status = 'ACTIVE' THEN c.remainingAmount ELSE 0 END), 0) as totalBalance,
            COALESCE(SUM(CASE WHEN c.status = 'ACTIVE' THEN 1 ELSE 0 END), 0) as activeCount,
            COALESCE(SUM(CASE WHEN c.status = 'BLOCKED' THEN 1 ELSE 0 END), 0) as blockedCount
            FROM InfiniCard c
            WHERE c.userId = :userId
            """)
    com.example.bank.repository.projection.CardDashboardProjection getDashboard(@Param("userId") Long userId);

    // Admin search across all users. cardNumber matches the last four digits.
    @Query("""
        SELECT c
        FROM InfiniCard c
        JOIN User u ON u.id = c.userId
        WHERE (:cardNumber IS NULL OR c.last4 LIKE CONCAT('%', :cardNumber, '%'))
          AND (:cardName IS NULL OR LOWER(c.name) LIKE LOWER(CONCAT('%', :cardName, '%')))
          AND (:username IS NULL OR LOWER(u.username) LIKE LOWER(CONCAT('%', :username, '%')))
          AND (:status IS NULL OR c.status = :status)
          AND (:fromTime IS NULL OR c.createdAt >= :fromTime)
          AND (:toTime IS NULL OR c.createdAt <= :toTime)
        """)
    Page<InfiniCard> searchAdmin(@Param("cardNumber") String cardNumber,
                                 @Param("cardName") String cardName,
                                 @Param("username") String username,
                                 @Param("status") CardStatus status,
                                 @Param("fromTime") java.time.Instant fromTime,
                                 @Param("toTime") java.time.Instant toTime,
                                 Pageable pageable);

    @Query("select c.id from InfiniCard c where c.userId = :userId and c.status = :status")
    java.util.List<Long> findIdsByUserIdAndStatus(@Param("userId") Long userId, @Param("status") CardStatus status);

    long countByUserIdAndStatus(Long userId, CardStatus status);

    Page<InfiniCard> findByUserId(Long userId, Pageable pageable);

    Optional<InfiniCard> findByIdAndUserId(Long id, Long userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from InfiniCard c where c.id = :id and c.userId = :userId")
    Optional<InfiniCard> findByIdAndUserIdForUpdate(@Param("id") Long id, @Param("userId") Long userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from InfiniCard c where c.id = :id")
    Optional<InfiniCard> findByIdForUpdate(@Param("id") Long id);

    @Query("select coalesce(sum(c.remainingAmount), 0) from InfiniCard c " +
            "where c.userId = :userId and c.status = 'ACTIVE'")
    BigDecimal sumRemainingAmountByUserId(@Param("userId") Long userId);
}
