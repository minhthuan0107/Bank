package com.example.bank.repository.wallet.infini;

import com.example.bank.entity.wallet.infini.InfiniWebhookEvent;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;

public interface InfiniWebhookEventRepository extends JpaRepository<InfiniWebhookEvent, String> {

    @Query("select e.eventId from InfiniWebhookEvent e where e.status = 'RECEIVED' " +
           "and e.receivedAt < :before and e.attempts < :maxAttempts order by e.receivedAt")
    List<String> findPending(@Param("before") Instant before, @Param("maxAttempts") int maxAttempts,
                             Pageable pageable);

    /**
     * Deletes up to {@code limit} handled events received before {@code before}.
     * RECEIVED and FAILED events are kept: they still need processing or a look.
     */
    @Modifying
    @Transactional
    @Query(value = "DELETE FROM infini_webhook_events " +
                   "WHERE status IN ('PROCESSED', 'IGNORED') AND received_at < :before " +
                   "LIMIT :limit", nativeQuery = true)
    int deleteHandledBefore(@Param("before") Instant before, @Param("limit") int limit);
}
