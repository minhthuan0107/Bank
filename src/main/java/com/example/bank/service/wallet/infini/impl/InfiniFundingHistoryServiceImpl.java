package com.example.bank.service.wallet.infini.impl;

import com.example.bank.common.config.properties.WalletProperties;
import com.example.bank.common.constants.MessageKeys;
import com.example.bank.common.exception.wallet.WalletException;
import com.example.bank.dto.response.wallet.infini.InfiniFundingHistoryItem;
import com.example.bank.dto.response.wallet.infini.InfiniFundingHistoryPage;
import com.example.bank.entity.wallet.infini.InfiniCard;
import com.example.bank.entity.wallet.infini.InfiniFundingOrder;
import com.example.bank.projection.UserNameProjection;
import com.example.bank.repository.user.UserRepository;
import com.example.bank.repository.wallet.infini.InfiniCardRepository;
import com.example.bank.repository.wallet.infini.InfiniFundingOrderRepository;
import com.example.bank.service.wallet.infini.InfiniFundingHistoryService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class InfiniFundingHistoryServiceImpl implements InfiniFundingHistoryService {

    private final InfiniFundingOrderRepository orders;
    private final InfiniCardRepository cards;
    private final UserRepository users;
    private final WalletProperties walletProperties;

    @Override
    @Transactional(readOnly = true)
    public InfiniFundingHistoryPage forUser(Long userId, String last4, String type, String status,
                                            Instant fromTime, Instant toTime, int page) {
        // A user ID is mandatory here: null would mean "every user".
        if (userId == null) throw new IllegalArgumentException("userId is required");
        return search(userId, null, last4, type, status, fromTime, toTime, page, false);
    }

    @Override
    @Transactional(readOnly = true)
    public InfiniFundingHistoryPage forAdmin(Long userId, String username, String last4, String type, String status,
                                             Instant fromTime, Instant toTime, int page) {
        return search(userId, username, last4, type, status, fromTime, toTime, page, true);
    }

    private InfiniFundingHistoryPage search(Long userId, String username, String last4, String type, String status,
                                            Instant fromTime, Instant toTime, int page, boolean admin) {
        if (fromTime != null && toTime != null && fromTime.isAfter(toTime)) {
            throw new WalletException(MessageKeys.INVALID_TIME_RANGE, HttpStatus.BAD_REQUEST);
        }
        int size = walletProperties.getDefaultPageSize();
        int safePage = Math.max(page, 0);
        Page<InfiniFundingOrder> result = orders.search(userId, normalize(username), normalize(last4),
                normalize(type), normalize(status), fromTime, toTime,
                PageRequest.of(safePage, size, Sort.by(Sort.Direction.DESC, "createdAt")));

        Map<Long, InfiniCard> cardsById = cards.findAllById(
                        result.getContent().stream().map(InfiniFundingOrder::getCardId).distinct().toList()).stream()
                .collect(Collectors.toMap(InfiniCard::getId, Function.identity()));
        List<Long> userIds = result.getContent().stream().map(InfiniFundingOrder::getUserId).distinct().toList();
        Map<Long, String> usernames = !admin || userIds.isEmpty() ? Map.of() : users.findByIdIn(userIds).stream()
                .collect(Collectors.toMap(UserNameProjection::getId, UserNameProjection::getUsername, (a, b) -> a));

        return InfiniFundingHistoryPage.builder()
                .items(result.getContent().stream()
                        .map(o -> InfiniFundingHistoryItem.from(o, cardsById.get(o.getCardId()),
                                admin ? o.getUserId() : null, usernames.get(o.getUserId())))
                        .toList())
                .page(safePage)
                .size(size)
                .totalSize(result.getTotalElements())
                .hasNext(result.hasNext())
                .build();
    }

    private static String normalize(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
