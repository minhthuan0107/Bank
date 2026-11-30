package com.example.bank.service.wallet.infini;

import com.example.bank.common.config.infini.InfiniCardClient;
import com.example.bank.common.constants.MessageKeys;
import com.example.bank.common.exception.wallet.WalletException;
import com.example.bank.dto.request.wallet.infini.ResolveInfiniOrderRequest;
import com.example.bank.entity.wallet.infini.CardCreationOrder;
import com.example.bank.entity.wallet.infini.InfiniFundingOrder;
import com.example.bank.repository.user.UserRepository;
import com.example.bank.repository.wallet.infini.CardCreationOrderRepository;
import com.example.bank.repository.wallet.infini.InfiniCardRepository;
import com.example.bank.repository.wallet.infini.InfiniFundingOrderRepository;
import com.example.bank.service.wallet.infini.impl.InfiniOrderReviewServiceImpl;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class InfiniOrderReviewServiceTest {
    @Mock InfiniCardClient client;
    @Mock CardCreationOrderRepository creationOrders;
    @Mock InfiniFundingOrderRepository fundingOrders;
    @Mock InfiniCardRepository cards;
    @Mock UserRepository users;
    @Mock CardCreationTransactionService creationLedger;
    @Mock InfiniFundingTransactionService fundingLedger;
    @InjectMocks InfiniOrderReviewServiceImpl service;

    private static ResolveInfiniOrderRequest decision(String value) {
        ResolveInfiniOrderRequest request = new ResolveInfiniOrderRequest();
        request.setDecision(value);
        request.setNote("checked on Infini");
        return request;
    }

    private void heldCreation(Instant sentAt) {
        CardCreationOrder order = new CardCreationOrder();
        order.setRequestId("r1");
        order.setStatus("REVIEW_REQUIRED");
        order.setApplyStartedAt(sentAt);
        when(creationOrders.findById("r1")).thenReturn(Optional.of(order));
    }

    private String refusal(String kind, String value) {
        return assertThrows(WalletException.class,
                () -> service.resolve(kind, "r1", decision(value), 9L)).getMessage();
    }

    @Test void moneyStaysHeldWhenTheCardExists() throws Exception {
        heldCreation(Instant.now().minus(Duration.ofHours(3)));
        var json = new ObjectMapper();
        when(client.findByAlias("r1")).thenReturn(List.of(json.readTree("{\"id\":\"c1\"}")));
        when(client.status("c1")).thenReturn(json.readTree("{\"id\":\"c1\",\"status\":\"active\"}"));
        assertEquals(MessageKeys.INFINI_REVIEW_CARD_EXISTS, refusal("CREATION", "FAILED"));
        verify(creationLedger, never()).failByAdmin(any(), any());
    }

    @Test void moneyStaysHeldWhenInfiniCannotBeRead() throws Exception {
        heldCreation(Instant.now().minus(Duration.ofHours(3)));
        when(client.findByAlias("r1")).thenThrow(new HttpTimeoutException("down"));
        assertEquals(MessageKeys.INFINI_FUNDING_PROVIDER_UNAVAILABLE, refusal("CREATION", "FAILED"));
        verify(creationLedger, never()).failByAdmin(any(), any());
    }

    @Test void recentApplicationCannotBeReleased() throws Exception {
        heldCreation(Instant.now());
        when(client.findByAlias("r1")).thenReturn(List.of());
        assertEquals(MessageKeys.INFINI_REVIEW_CARD_EXISTS, refusal("CREATION", "FAILED"));
    }

    @Test void oldApplicationWithoutACardIsReleased() throws Exception {
        heldCreation(Instant.now().minus(Duration.ofHours(3)));
        when(client.findByAlias("r1")).thenReturn(List.of());
        service.resolve("CREATION", "r1", decision("FAILED"), 9L);
        verify(creationLedger).failByAdmin(eq("r1"), argThat(a -> a.getAdminId() == 9L));
    }

    @Test void completingAFundingOrderNeedsTheTransactionId() {
        InfiniFundingOrder order = new InfiniFundingOrder();
        order.setStatus("REVIEW_REQUIRED");
        when(fundingOrders.findById("r1")).thenReturn(Optional.of(order));
        assertEquals(MessageKeys.INFINI_REVIEW_TX_REQUIRED, refusal("FUNDING", "COMPLETED"));
        verify(fundingLedger, never()).resolveByAdmin(any(), any());
    }

    @Test void finishedOrdersCannotBeResolvedAgain() {
        InfiniFundingOrder order = new InfiniFundingOrder();
        order.setStatus("SUCCEEDED");
        when(fundingOrders.findById("r1")).thenReturn(Optional.of(order));
        assertEquals(MessageKeys.INFINI_REVIEW_NOT_PENDING, refusal("FUNDING", "FAILED"));
    }
}
