package com.example.bank.listener;

import com.example.bank.event.UserLockedEvent;
import com.example.bank.event.UserUnlockedEvent;
import com.example.bank.service.wallet.infini.InfiniCardLockService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class UserCardStatusEventListenerTest {
    @Mock InfiniCardLockService infiniCardLockService;
    @InjectMocks UserCardStatusEventListener listener;

    @Test void lockingAUserLocksTheirInfiniCards() {
        listener.onUserLocked(new UserLockedEvent(5L));
        verify(infiniCardLockService).lockAllCardsOfUser(5L);
    }

    @Test void unlockingAUserUnlocksTheirInfiniCards() {
        listener.onUserUnlocked(new UserUnlockedEvent(5L));
        verify(infiniCardLockService).unlockAllCardsOfUser(5L);
    }

    @Test void failuresStayInsideTheListener() {
        doThrow(new RuntimeException("infini down")).when(infiniCardLockService).lockAllCardsOfUser(5L);
        assertDoesNotThrow(() -> listener.onUserLocked(new UserLockedEvent(5L)));
    }
}
