package com.example.bank.service.wallet;

import com.example.bank.common.constants.MessageKeys;
import com.example.bank.common.exception.wallet.WalletException;
import com.example.bank.entity.wallet.DepositOrder;
import com.example.bank.enums.wallet.DepositOrderStatus;
import com.example.bank.repository.wallet.DepositOrderImageRepository;
import com.example.bank.repository.wallet.DepositOrderRepository;
import com.example.bank.service.wallet.user.impl.DepositServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DepositProofTest {
    @Mock DepositOrderRepository depositOrderRepository;
    @Mock DepositOrderImageRepository depositOrderImageRepository;
    @InjectMocks DepositServiceImpl service;

    @Test void webpIsRefusedWithAClearMessage() {
        DepositOrder order = mock(DepositOrder.class);
        when(order.getStatus()).thenReturn(DepositOrderStatus.PENDING);
        when(depositOrderRepository.findByOrderNoAndUserId("DP1", 1L)).thenReturn(Optional.of(order));
        List<MultipartFile> images = List.of(
                new MockMultipartFile("images", "a.webp", "image/webp", new byte[]{1, 2, 3}));
        var error = assertThrows(WalletException.class, () -> service.uploadDepositImages("DP1", images, 1L));
        assertEquals(MessageKeys.FILE_INVALID_TYPE, error.getMessage());
        verify(depositOrderImageRepository, never()).saveAll(any());
    }
}
