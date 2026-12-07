package com.example.bank.repository.wallet;

import com.example.bank.entity.wallet.WithdrawOrder;
import com.example.bank.enums.wallet.WithdrawOrderStatus;
import com.example.bank.projection.CashFlowProjection;
import com.example.bank.repository.projection.AdminWithdrawStatisticsProjection;
import com.example.bank.repository.projection.WithdrawDashboardProjection;
import io.lettuce.core.dynamic.annotation.Param;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Repository
public interface WithdrawOrderRepository extends JpaRepository<WithdrawOrder, Long> {
    @Query("SELECT w " +
            "FROM WithdrawOrder w " +
            "WHERE w.userId = :userId " +
            "AND w.status IN :statuses " +
            "ORDER BY w.createdAt DESC"
    )
    Optional<WithdrawOrder> findFirstByUserIdAndStatusIn(
            @Param("userId") Long userId,
            @Param("statuses") List<WithdrawOrderStatus> statuses
    );

    @Query("""
        SELECT w
        FROM WithdrawOrder w
        JOIN User u ON u.id = w.userId
        WHERE w.status IN :adminStatuses

          AND (
                :orderNo IS NULL
                OR LOWER(w.orderNo) LIKE LOWER(CONCAT('%', :orderNo, '%'))
          )

          AND (
                :username IS NULL
                OR LOWER(u.username) LIKE LOWER(CONCAT('%', :username, '%'))
          )

          AND (
                :status IS NULL
                OR w.status = :status
          )

          AND (
                :fromTime IS NULL
                OR w.createdAt >= :fromTime
          )

          AND (
                :toTime IS NULL
                OR w.createdAt <= :toTime
          )
        """)
    Page<WithdrawOrder> searchAdminOrders(
            @Param("adminStatuses") List<WithdrawOrderStatus> adminStatuses,
            @Param("orderNo") String orderNo,
            @Param("username") String username,
            @Param("status") WithdrawOrderStatus status,
            @Param("fromTime") Instant fromTime,
            @Param("toTime") Instant toTime,
            Pageable pageable
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT w
            FROM WithdrawOrder w
            WHERE w.userId = :userId
            AND w.orderNo = :orderNo
            """)
    Optional<WithdrawOrder> findByOrderNoAndUserIdForUpdate(
            @Param("orderNo") String orderNo,
            @Param("userId") Long userId
    );

    Page<WithdrawOrder> findByUserId(Long userId, Pageable pageable);


    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
                SELECT w
                FROM WithdrawOrder w
                WHERE w.orderNo = :orderNo
            """)
    Optional<WithdrawOrder> findByOrderNoForUpdate(String orderNo);

    // No lock: only used to find whose wallet to lock first.
    @Query("SELECT w.userId FROM WithdrawOrder w WHERE w.orderNo = :orderNo")
    Optional<Long> findUserIdByOrderNo(@org.springframework.data.repository.query.Param("orderNo") String orderNo);


    @Query("""
                SELECT w FROM WithdrawOrder w
                WHERE w.status IN :statuses
                ORDER BY w.createdAt DESC
            """)
    Page<WithdrawOrder> findAdminOrders(
            @Param("statuses") List<WithdrawOrderStatus> statuses,
            Pageable pageable
    );

    Optional<WithdrawOrder> findByUserIdAndStatus(
            Long userId,
            WithdrawOrderStatus status
    );

    @Query("""
            SELECT w
            FROM WithdrawOrder w
            WHERE w.userId = :userId
              AND (:orderNo IS NULL OR w.orderNo LIKE %:orderNo%)
              AND (:address IS NULL OR LOWER(w.toAddress) LIKE LOWER(CONCAT('%', :address, '%')))
              AND (:status IS NULL OR w.status = :status)
              AND (:fromTime IS NULL OR w.createdAt >= :fromTime)
              AND (:toTime IS NULL OR w.createdAt <= :toTime)
            """)
    Page<WithdrawOrder> search(
            Long userId,
            String orderNo,
            String address,
            WithdrawOrderStatus status,
            Instant fromTime,
            Instant toTime,
            Pageable pageable
    );

    @Query("""
            SELECT 
                COALESCE(SUM(w.amount), 0) as totalAmount,
                COALESCE(SUM(CASE WHEN w.status = 'SUCCESS' THEN 1 ELSE 0 END), 0) as successCount,
                COALESCE(SUM(CASE WHEN w.status = 'FAILED' THEN 1 ELSE 0 END), 0) as failedCount
            FROM WithdrawOrder w
            WHERE w.userId = :userId
            """)
    WithdrawDashboardProjection getDashboard(Long userId);

    @Query("""
        SELECT COUNT(w)
        FROM WithdrawOrder w
        WHERE w.status = com.example.bank.enums.wallet.WithdrawOrderStatus.PENDING_ADMIN
        """)
    long countPendingAdminWithdraws();

    @Query("""
        SELECT COALESCE(SUM(w.amount), 0)
        FROM WithdrawOrder w
        WHERE w.status = com.example.bank.enums.wallet.WithdrawOrderStatus.PENDING_ADMIN
        """)
    BigDecimal sumPendingAdminWithdrawAmount();

    @Query(value = """
        SELECT DAYOFWEEK(w.updated_at) AS groupKey,
               COALESCE(SUM(w.amount), 0) AS amount
        FROM withdraw_orders w
        WHERE w.status = 'SUCCESS'
          AND w.updated_at >= :start
          AND w.updated_at < :end
        GROUP BY DAYOFWEEK(w.updated_at)
        """, nativeQuery = true)
    List<CashFlowProjection> sumWithdrawByWeek(
            @Param("start") Instant start,
            @Param("end") Instant end
    );

    @Query(value = """
        SELECT DAY(w.updated_at) AS groupKey,
               COALESCE(SUM(w.amount), 0) AS amount
        FROM withdraw_orders w
        WHERE w.status = 'SUCCESS'
          AND w.updated_at >= :start
          AND w.updated_at < :end
        GROUP BY DAY(w.updated_at)
        """, nativeQuery = true)
    List<CashFlowProjection> sumWithdrawByMonth(
            @Param("start") Instant start,
            @Param("end") Instant end
    );

    @Query(value = """
        SELECT MONTH(w.updated_at) AS groupKey,
               COALESCE(SUM(w.amount), 0) AS amount
        FROM withdraw_orders w
        WHERE w.status = 'SUCCESS'
          AND w.updated_at >= :start
          AND w.updated_at < :end
        GROUP BY MONTH(w.updated_at)
        """, nativeQuery = true)
    List<CashFlowProjection> sumWithdrawByYear(
            @Param("start") Instant start,
            @Param("end") Instant end
    );

    @Query(value = """
    SELECT DAYOFWEEK(w.updated_at) AS groupKey,
           COALESCE(SUM(w.amount), 0) AS amount
    FROM withdraw_orders w
    WHERE w.user_id = :userId
      AND w.status = 'SUCCESS'
      AND w.updated_at >= :start
      AND w.updated_at < :end
    GROUP BY DAYOFWEEK(w.updated_at)
    """, nativeQuery = true)
    List<CashFlowProjection> sumUserWithdrawByWeek(
            @Param("userId") Long userId,
            @Param("start") Instant start,
            @Param("end") Instant end
    );

    @Query(value = """
    SELECT DAY(w.updated_at) AS groupKey,
           COALESCE(SUM(w.amount), 0) AS amount
    FROM withdraw_orders w
    WHERE w.user_id = :userId
      AND w.status = 'SUCCESS'
      AND w.updated_at >= :start
      AND w.updated_at < :end
    GROUP BY DAY(w.updated_at)
    """, nativeQuery = true)
    List<CashFlowProjection> sumUserWithdrawByMonth(
            @Param("userId") Long userId,
            @Param("start") Instant start,
            @Param("end") Instant end
    );

    @Query(value = """
    SELECT MONTH(w.updated_at) AS groupKey,
           COALESCE(SUM(w.amount), 0) AS amount
    FROM withdraw_orders w
    WHERE w.user_id = :userId
      AND w.status = 'SUCCESS'
      AND w.updated_at >= :start
      AND w.updated_at < :end
    GROUP BY MONTH(w.updated_at)
    """, nativeQuery = true)
    List<CashFlowProjection> sumUserWithdrawByYear(
            @Param("userId") Long userId,
            @Param("start") Instant start,
            @Param("end") Instant end
    );

    @Query("""
        SELECT
            COALESCE(SUM(CASE
                WHEN w.status = com.example.bank.enums.wallet.WithdrawOrderStatus.SUCCESS
                THEN 1 ELSE 0 END), 0) AS successCount,

            COALESCE(SUM(CASE
                WHEN w.status = com.example.bank.enums.wallet.WithdrawOrderStatus.SUCCESS
                THEN w.amount ELSE 0 END), 0) AS successAmount,

            COALESCE(SUM(CASE
                WHEN w.status IN (
                    com.example.bank.enums.wallet.WithdrawOrderStatus.PENDING_OTP,
                    com.example.bank.enums.wallet.WithdrawOrderStatus.PENDING_ADMIN
                )
                THEN 1 ELSE 0 END), 0) AS pendingCount,

            COALESCE(SUM(CASE
                WHEN w.status IN (
                    com.example.bank.enums.wallet.WithdrawOrderStatus.PENDING_OTP,
                    com.example.bank.enums.wallet.WithdrawOrderStatus.PENDING_ADMIN
                )
                THEN w.amount ELSE 0 END), 0) AS pendingAmount,

            COALESCE(SUM(CASE
                WHEN w.status IN (
                    com.example.bank.enums.wallet.WithdrawOrderStatus.FAILED,
                    com.example.bank.enums.wallet.WithdrawOrderStatus.EXPIRED
                )
                THEN 1 ELSE 0 END), 0) AS failedCount,

            COALESCE(SUM(CASE
                WHEN w.status IN (
                    com.example.bank.enums.wallet.WithdrawOrderStatus.FAILED,
                    com.example.bank.enums.wallet.WithdrawOrderStatus.EXPIRED
                )
                THEN w.amount ELSE 0 END), 0) AS failedAmount

        FROM WithdrawOrder w
        WHERE w.userId = :userId
        """)
    AdminWithdrawStatisticsProjection getAdminUserStatistics(
            @Param("userId") Long userId
    );

    boolean existsByUserIdAndStatus(
            Long userId,
            WithdrawOrderStatus status
    );

    boolean existsByUserIdAndStatusAndCreatedAtGreaterThanEqualAndCreatedAtLessThan(
            Long userId,
            WithdrawOrderStatus status,
            Instant startOfDay,
            Instant nextDay
    );

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = """
        UPDATE withdraw_orders
        SET status = 'EXPIRED',
            updated_at = UTC_TIMESTAMP(6)
        WHERE status = 'PENDING_OTP'
          AND (
              otp_expires_at IS NULL
              OR otp_expires_at <= UTC_TIMESTAMP(6)
          )
        ORDER BY otp_expires_at ASC, id ASC
        LIMIT :batchSize
        """, nativeQuery = true)
    int expirePendingOtpBatch(
            @Param("batchSize") int batchSize
    );


}
