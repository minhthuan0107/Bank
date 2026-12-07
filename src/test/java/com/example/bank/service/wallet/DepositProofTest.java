package com.example.bank.service.wallet;

import com.example.bank.common.config.r2.R2Service;
import com.example.bank.common.constants.MessageKeys;
import com.example.bank.common.exception.wallet.WalletException;
import com.example.bank.entity.wallet.DepositOrder;
import com.example.bank.enums.wallet.DepositOrderStatus;
import com.example.bank.repository.wallet.DepositOrderImageRepository;
import com.example.bank.repository.wallet.DepositOrderRepository;
import com.example.bank.service.wallet.user.impl.DepositServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionStatus;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DepositProofTest {
    @Mock DepositOrderRepository depositOrderRepository;
    @Mock DepositOrderImageRepository depositOrderImageRepository;
    @Mock R2Service r2Service;
    @Mock PlatformTransactionManager transactionManager;
    @InjectMocks DepositServiceImpl service;

    @BeforeEach void transactions() {
        lenient().when(transactionManager.getTransaction(any())).thenReturn(mock(TransactionStatus.class));
    }

    private static MultipartFile png() throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB), "png", out);
        return new MockMultipartFile("images", "proof.png", "image/png", out.toByteArray());
    }

    private static DepositOrder order(DepositOrderStatus status) {
        DepositOrder order = mock(DepositOrder.class);
        lenient().when(order.getStatus()).thenReturn(status);
        lenient().when(order.getId()).thenReturn(5L);
        return order;
    }

    @Test void webpIsRefusedWithAClearMessage() {
        List<MultipartFile> images = List.of(
                new MockMultipartFile("images", "a.webp", "image/webp", new byte[]{1, 2, 3}));
        var error = assertThrows(WalletException.class, () -> service.uploadDepositImages("DP1", images, 1L));
        assertEquals(MessageKeys.FILE_INVALID_TYPE, error.getMessage());
        verifyNoInteractions(depositOrderRepository, r2Service);
        verify(depositOrderImageRepository, never()).saveAll(any());
    }

    @Test void uploadsBeforeSavingAndChecksTheOrderTwice() throws Exception {
        DepositOrder pending = order(DepositOrderStatus.PENDING);
        when(depositOrderRepository.findByOrderNoAndUserId("DP1", 1L)).thenReturn(Optional.of(pending));
        when(r2Service.upload(any(), eq("DP1"))).thenReturn("https://cdn/x.png");

        service.uploadDepositImages("DP1", List.of(png()), 1L);

        var order = inOrder(depositOrderRepository, r2Service, depositOrderImageRepository);
        order.verify(depositOrderRepository).findByOrderNoAndUserId("DP1", 1L);
        order.verify(r2Service).upload(any(), eq("DP1"));
        order.verify(depositOrderRepository).findByOrderNoAndUserId("DP1", 1L);
        order.verify(depositOrderImageRepository).saveAll(any());
        verify(r2Service, never()).deleteQuietly(any());
    }

    @Test void orderApprovedDuringTheUploadDeletesTheFiles() throws Exception {
        DepositOrder pending = order(DepositOrderStatus.PENDING);
        DepositOrder approved = order(DepositOrderStatus.SUCCESS);
        when(depositOrderRepository.findByOrderNoAndUserId("DP1", 1L))
                .thenReturn(Optional.of(pending), Optional.of(approved));
        when(r2Service.upload(any(), eq("DP1"))).thenReturn("https://cdn/x.png");

        var error = assertThrows(WalletException.class, () -> service.uploadDepositImages("DP1", List.of(png()), 1L));

        assertEquals(MessageKeys.DEPOSIT_ORDER_INVALID_STATUS, error.getMessage());
        verify(r2Service).deleteQuietly("https://cdn/x.png");
        verify(depositOrderImageRepository, never()).saveAll(any());
    }

    @Test void closedOrderUploadsNothing() throws Exception {
        DepositOrder failed = order(DepositOrderStatus.FAILED);
        when(depositOrderRepository.findByOrderNoAndUserId("DP1", 1L)).thenReturn(Optional.of(failed));

        assertThrows(WalletException.class, () -> service.uploadDepositImages("DP1", List.of(png()), 1L));

        verifyNoInteractions(r2Service);
    }
}
