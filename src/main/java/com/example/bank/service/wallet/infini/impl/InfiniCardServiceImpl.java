package com.example.bank.service.wallet.infini.impl;

import com.example.bank.common.constants.MessageKeys;
import com.example.bank.common.exception.wallet.WalletException;
import com.example.bank.dto.response.wallet.infini.InfiniCardPageResponse;
import com.example.bank.dto.response.wallet.infini.InfiniCardResponse;
import com.example.bank.dto.response.wallet.user.CardDashboardResponse;
import com.example.bank.enums.wallet.CardStatus;
import java.time.Instant;
import com.example.bank.entity.wallet.infini.InfiniCard;
import com.example.bank.repository.wallet.infini.InfiniCardRepository;
import com.example.bank.service.wallet.infini.InfiniCardService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class InfiniCardServiceImpl implements InfiniCardService {

    private static final int PAGE_SIZE = 10;

    private final InfiniCardRepository infiniCardRepository;

    @Override
    @Transactional(readOnly = true)
    public InfiniCardPageResponse getCards(Long userId, String cardNumber, String cardName, CardStatus status,
                                           Instant fromTime, Instant toTime, int page) {
        if (page < 0) {
            throw new WalletException(MessageKeys.INVALID_PAGE_NUMBER, HttpStatus.BAD_REQUEST);
        }
        if (fromTime != null && toTime != null && fromTime.isAfter(toTime)) {
            throw new WalletException(MessageKeys.INVALID_TIME_RANGE, HttpStatus.BAD_REQUEST);
        }
        Page<InfiniCard> result = infiniCardRepository.search(userId,
                normalize(cardNumber), normalize(cardName), status, fromTime, toTime,
                PageRequest.of(page, PAGE_SIZE, Sort.by(Sort.Direction.DESC, "id")));

        return InfiniCardPageResponse.builder()
                .items(result.getContent().stream().map(InfiniCardResponse::from).toList())
                .page(page)
                .size(PAGE_SIZE)
                .totalSize(result.getTotalElements())
                .hasNext(result.hasNext())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public InfiniCardResponse getCard(Long userId, Long cardId) {
        InfiniCard card = infiniCardRepository.findByIdAndUserId(cardId, userId)
                .orElseThrow(() -> new WalletException(MessageKeys.CARD_NOT_FOUND, HttpStatus.NOT_FOUND));

        return InfiniCardResponse.from(card);
    }

    @Override
    @Transactional(readOnly = true)
    public CardDashboardResponse getDashboard(Long userId) {
        var summary = infiniCardRepository.getDashboard(userId);
        return CardDashboardResponse.builder()
                .totalBalance(summary.getTotalBalance())
                .activeCount(summary.getActiveCount())
                .blockedCount(summary.getBlockedCount())
                .build();
    }

    private static String normalize(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
