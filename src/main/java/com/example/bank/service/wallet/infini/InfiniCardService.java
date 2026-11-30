package com.example.bank.service.wallet.infini;

import com.example.bank.dto.response.wallet.infini.InfiniCardPageResponse;
import com.example.bank.dto.response.wallet.infini.InfiniCardResponse;
import com.example.bank.dto.response.wallet.user.CardDashboardResponse;
import com.example.bank.enums.wallet.CardStatus;

import java.time.Instant;

public interface InfiniCardService {

    /** The user's cards, newest first. Every filter is optional. */
    InfiniCardPageResponse getCards(Long userId, String cardNumber, String cardName, CardStatus status,
                                    Instant fromTime, Instant toTime, int page);

    CardDashboardResponse getDashboard(Long userId);

    InfiniCardResponse getCard(Long userId, Long cardId);
}
