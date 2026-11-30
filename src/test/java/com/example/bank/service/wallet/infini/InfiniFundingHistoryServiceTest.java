package com.example.bank.service.wallet.infini;

import com.example.bank.common.config.properties.WalletProperties;
import com.example.bank.common.exception.wallet.WalletException;
import com.example.bank.entity.wallet.infini.InfiniCard;
import com.example.bank.entity.wallet.infini.InfiniFundingOrder;
import com.example.bank.projection.UserNameProjection;
import com.example.bank.repository.user.UserRepository;
import com.example.bank.repository.wallet.infini.InfiniCardRepository;
import com.example.bank.repository.wallet.infini.InfiniFundingOrderRepository;
import com.example.bank.service.wallet.infini.impl.InfiniFundingHistoryServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class InfiniFundingHistoryServiceTest {
    @Mock InfiniFundingOrderRepository orders;
    @Mock InfiniCardRepository cards;
    @Mock UserRepository users;
    @Mock WalletProperties walletProperties;
    @InjectMocks InfiniFundingHistoryServiceImpl service;

    private void oneOrder(Long userIdFilter) {
        var order = new InfiniFundingOrder();
        order.setRequestId("r1");
        order.setUserId(1L);
        order.setCardId(9L);
        order.setStatus(InfiniFundingOrder.FAILED);
        order.setReviewReason("PROVIDER_ERROR_21026");
        when(walletProperties.getDefaultPageSize()).thenReturn(15);
        when(orders.search(eq(userIdFilter), isNull(), isNull(), isNull(), isNull(), isNull(), isNull(), any()))
                .thenReturn(new PageImpl<>(List.of(order)));
        when(cards.findAllById(List.of(9L)))
                .thenReturn(List.of(InfiniCard.builder().id(9L).name("Card").last4("1335").build()));
    }

    @Test void userHistoryIsLimitedToTheUserAndHidesAccountData() {
        oneOrder(1L);
        var item = service.forUser(1L, " ", null, null, null, null, -2).getItems().get(0);
        assertEquals("**** **** **** 1335", item.getMaskedCard());
        assertEquals("WITHDRAW_COOLDOWN", item.getFailureReason());
        assertNull(item.getUserId());
        assertNull(item.getUsername());
        verifyNoInteractions(users);
    }

    @Test void adminHistoryShowsTheOwner() {
        oneOrder(null);
        UserNameProjection owner = mock(UserNameProjection.class);
        when(owner.getId()).thenReturn(1L);
        when(owner.getUsername()).thenReturn("alice");
        when(users.findByIdIn(List.of(1L))).thenReturn(List.of(owner));
        var item = service.forAdmin(null, null, null, null, null, null, null, 0).getItems().get(0);
        assertEquals(1L, item.getUserId());
        assertEquals("alice", item.getUsername());
    }

    @Test void userHistoryNeverRunsWithoutAUser() {
        assertThrows(IllegalArgumentException.class, () -> service.forUser(null, null, null, null, null, null, 0));
        verifyNoInteractions(orders);
    }

    @Test void invalidTimeRangeIsRejected() {
        Instant now = Instant.now();
        assertThrows(WalletException.class,
                () -> service.forUser(1L, null, null, null, now, now.minusSeconds(1), 0));
    }
}
