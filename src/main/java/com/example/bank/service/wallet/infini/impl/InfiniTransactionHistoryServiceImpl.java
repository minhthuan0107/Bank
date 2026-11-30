package com.example.bank.service.wallet.infini.impl;

import com.example.bank.common.config.properties.WalletProperties;
import com.example.bank.common.constants.MessageKeys;
import com.example.bank.common.exception.wallet.WalletException;
import com.example.bank.dto.response.wallet.infini.InfiniTransactionItem;
import com.example.bank.dto.response.wallet.infini.InfiniTransactionPage;
import com.example.bank.entity.wallet.infini.InfiniCard;
import com.example.bank.entity.wallet.infini.InfiniCardTransaction;
import com.example.bank.projection.UserNameProjection;
import com.example.bank.repository.user.UserRepository;
import com.example.bank.repository.wallet.infini.InfiniCardRepository;
import com.example.bank.repository.wallet.infini.InfiniCardTransactionRepository;
import com.example.bank.service.wallet.infini.InfiniTransactionHistoryService;
import com.example.bank.service.wallet.infini.InfiniTransactionQuery;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class InfiniTransactionHistoryServiceImpl implements InfiniTransactionHistoryService {

    private final InfiniCardTransactionRepository transactions;
    private final InfiniCardRepository cards;
    private final UserRepository users;
    private final WalletProperties walletProperties;

    @Override
    @Transactional(readOnly = true)
    public InfiniTransactionPage forUser(Long userId, InfiniTransactionQuery query, int page) {
        // A user ID is mandatory here: null would mean "every user".
        if (userId == null) throw new IllegalArgumentException("userId is required");
        return search(userId, null, query, page, false);
    }

    @Override
    @Transactional(readOnly = true)
    public InfiniTransactionPage forAdmin(Long userId, String username, InfiniTransactionQuery query, int page) {
        return search(userId, username, query, page, true);
    }

    private InfiniTransactionPage search(Long userId, String username, InfiniTransactionQuery q, int page,
                                         boolean admin) {
        if (q.fromTime() != null && q.toTime() != null && q.fromTime().isAfter(q.toTime())) {
            throw new WalletException(MessageKeys.INVALID_TIME_RANGE, HttpStatus.BAD_REQUEST);
        }
        int size = walletProperties.getDefaultPageSize();
        int safePage = Math.max(page, 0);
        Page<InfiniCardTransaction> result = transactions.search(userId, normalize(username), normalize(q.last4()),
                normalize(q.merchant()), lower(q.type()), lower(q.status()), q.fromTime(), q.toTime(),
                PageRequest.of(safePage, size,
                        Sort.by(Sort.Direction.DESC, "transactionTime").and(Sort.by(Sort.Direction.DESC, "id"))));

        Map<Long, InfiniCard> cardsById = cards.findAllById(
                        result.getContent().stream().map(InfiniCardTransaction::getCardId).distinct().toList()).stream()
                .collect(Collectors.toMap(InfiniCard::getId, Function.identity()));
        List<Long> userIds = result.getContent().stream().map(InfiniCardTransaction::getUserId).distinct().toList();
        Map<Long, String> usernames = !admin || userIds.isEmpty() ? Map.of() : users.findByIdIn(userIds).stream()
                .collect(Collectors.toMap(UserNameProjection::getId, UserNameProjection::getUsername, (a, b) -> a));

        return InfiniTransactionPage.builder()
                .items(result.getContent().stream()
                        .map(t -> InfiniTransactionItem.from(t, cardsById.get(t.getCardId()),
                                admin ? t.getUserId() : null, usernames.get(t.getUserId())))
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

    private static String lower(String value) {
        String normalized = normalize(value);
        return normalized == null ? null : normalized.toLowerCase(Locale.ROOT);
    }
}
