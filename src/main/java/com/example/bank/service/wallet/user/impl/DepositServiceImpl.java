package com.example.bank.service.wallet.user.impl;

import com.example.bank.common.config.r2.R2Service;
import com.example.bank.common.constants.MessageKeys;
import com.example.bank.common.constants.RedisKeys;
import com.example.bank.common.exception.auth.OtpException;
import com.example.bank.common.exception.wallet.WalletException;
import com.example.bank.dto.request.wallet.user.CreateDepositOrderRequest;
import com.example.bank.dto.request.wallet.user.DepositPreviewRequest;
import com.example.bank.dto.response.wallet.user.*;
import com.example.bank.entity.wallet.*;
import com.example.bank.enums.wallet.CryptoNetwork;
import com.example.bank.enums.wallet.DepositOrderStatus;
import com.example.bank.enums.wallet.Stablecoin;
import com.example.bank.event.DepositOrderCreatedEvent;
import com.example.bank.repository.projection.DepositDashboardProjection;
import com.example.bank.repository.user.UserRepository;
import com.example.bank.repository.wallet.*;
import com.example.bank.service.wallet.user.DepositService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;

@Service
@RequiredArgsConstructor
public class DepositServiceImpl implements DepositService {

    private final WalletSettingsRepository walletSettingsRepository;
    private final WalletRepository walletRepository;
    private final UserRepository userRepository;
    private final UserDepositAddressRepository userDepositAddressRepository;
    private final DepositOrderRepository depositOrderRepository;
    private final StringRedisTemplate stringRedisTemplate;
    private final R2Service r2Service;
    private final DepositOrderImageRepository depositOrderImageRepository;
    private final PlatformTransactionManager transactionManager;

    private static final int DEFAULT_PAGE_SIZE = 10;
    private static final int MAX_DEPOSIT_PER_HOUR = 10;
    private static final long MAX_FILE_SIZE = 5 * 1024 * 1024;
    private static final int MAX_IMAGES = 5;
    private static final List<String> ALLOWED_TYPES = List.of(
            "image/jpeg",
            "image/png"
    );
    private final ApplicationEventPublisher applicationEventPublisher;


    @Override
    @Transactional(readOnly = true)
    public DepositConfigResponse getDepositConfig(Long userId) {

        // Lấy cấu hình chung
        WalletSettings settings = walletSettingsRepository
                .findByIdAndStatus(1L, "ACTIVE")
                .orElseThrow(() -> new WalletException(
                        MessageKeys.WALLET_SETTINGS_NOT_FOUND,
                        HttpStatus.NOT_FOUND
                ));

        // Lấy Wallet USD của user
        Wallet wallet = walletRepository
                .findByUserIdAndCurrency(userId, Stablecoin.USD)
                .orElseThrow(() -> new WalletException(
                        MessageKeys.WALLET_NOT_FOUND,
                        HttpStatus.NOT_FOUND
                ));

        return DepositConfigResponse.builder()
                .availableBalance(wallet.getAvailableBalance())
                .feePercent(settings.getDepositFeePercent())
                .minAmount(settings.getMinDepositAmount())
                .depositAddresses(userDepositAddressRepository.findAllByUserId(userId).stream()
                        .sorted(UserDepositAddress.DISPLAY_ORDER)
                        .map(AssignedDepositAddressResponse::from)
                        .toList())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public DepositPreviewResponse previewDeposit(
            DepositPreviewRequest request,
            Long userId
    ) {

        // ===== GET WALLET SETTINGS =====
        WalletSettings settings = walletSettingsRepository
                .findByIdAndStatus(1L, "ACTIVE")
                .orElseThrow(() -> new WalletException(
                        MessageKeys.WALLET_SETTINGS_NOT_FOUND,
                        HttpStatus.NOT_FOUND
                ));

        // ===== CHECK MINIMUM DEPOSIT =====
        if (request.getAmount().compareTo(settings.getMinDepositAmount()) < 0) {
            throw new WalletException(
                    MessageKeys.DEPOSIT_AMOUNT_BELOW_MIN,
                    HttpStatus.BAD_REQUEST
            );
        }


        // ===== GET THE USER'S CHOSEN DEPOSIT ADDRESS =====
        UserDepositAddress depositAddress = assignedAddress(userId, request.getCurrency(), request.getNetwork());

        // ===== CALCULATE FEE =====
        BigDecimal fee = request.getAmount()
                .multiply(settings.getDepositFeePercent())
                .divide(
                        BigDecimal.valueOf(100),
                        4,
                        RoundingMode.HALF_UP
                );

        BigDecimal expectedAmount = request.getAmount().subtract(fee);


        return DepositPreviewResponse.from(
                depositAddress,
                request,
                fee,
                expectedAmount
        );
    }


    @Override
    @Transactional
    public CreateDepositOrderResponse createDepositOrder(
            CreateDepositOrderRequest request,
            Long userId
    ) {

        // ===== CHECK DEPOSIT LIMIT =====
        checkDepositLimit(userId);

        // ===== GET WALLET SETTINGS =====
        WalletSettings settings = walletSettingsRepository
                .findByIdAndStatus(1L, "ACTIVE")
                .orElseThrow(() -> new WalletException(
                        MessageKeys.WALLET_SETTINGS_NOT_FOUND,
                        HttpStatus.NOT_FOUND
                ));


        // ===== CHECK MINIMUM DEPOSIT AMOUNT =====
        if (request.getAmount().compareTo(settings.getMinDepositAmount()) < 0) {
            throw new WalletException(
                    MessageKeys.DEPOSIT_AMOUNT_BELOW_MIN,
                    HttpStatus.BAD_REQUEST
            );
        }

        // ===== GET THE USER'S CHOSEN DEPOSIT ADDRESS =====
        UserDepositAddress depositAddress = assignedAddress(userId, request.getCurrency(), request.getNetwork());

        // ===== CALCULATE DEPOSIT FEE =====
        BigDecimal fee = request.getAmount()
                .multiply(settings.getDepositFeePercent())
                .divide(
                        BigDecimal.valueOf(100),
                        4,
                        RoundingMode.HALF_UP
                );

        // ===== CALCULATE EXPECTED AMOUNT =====
        BigDecimal expectedAmount = request.getAmount().subtract(fee);

        // ===== GENERATE ORDER NUMBER =====
        String orderNo = generateOrderNo();

        // ===== CREATE DEPOSIT ORDER =====
        DepositOrder order = DepositOrder.create(
                userId,
                orderNo,
                depositAddress.getCurrency(),
                depositAddress.getNetwork().name(),

                // Destination: địa chỉ Bank nhận tiền
                depositAddress.getAddress(),

                request.getAmount(),
                fee,
                expectedAmount
        );

        // ===== SAVE DEPOSIT ORDER =====
        depositOrderRepository.save(order);

        // ===== PUBLISH EVENT =====
        applicationEventPublisher.publishEvent(
                new DepositOrderCreatedEvent(
                        order.getId(),
                        userId,
                        order.getOrderNo(),
                        order.getCurrency(),
                        order.getNetwork(),
                        order.getAmount(),
                        order.getFee(),
                        order.getExpectedAmount(),
                        order.getDestinationAddress()
                )
        );

        return CreateDepositOrderResponse.from(order);
    }

    // One of the addresses an admin entered for this user; deposits are refused until one exists.
    // With a single address it is used by default. With two the user must say which one,
    // by currency and network (either alone is enough when it picks exactly one).
    private UserDepositAddress assignedAddress(Long userId, Stablecoin currency, CryptoNetwork network) {
        List<UserDepositAddress> own = userDepositAddressRepository.findAllByUserId(userId);
        if (own.isEmpty()) {
            throw new WalletException(MessageKeys.DEPOSIT_ADDRESS_NOT_ASSIGNED, HttpStatus.BAD_REQUEST);
        }

        if (currency == null && network == null) {
            if (own.size() == 1) {
                return own.get(0);
            }
            throw new WalletException(MessageKeys.DEPOSIT_ADDRESS_SELECTION_REQUIRED, HttpStatus.BAD_REQUEST);
        }

        List<UserDepositAddress> matches = own.stream()
                .filter(a -> currency == null || a.getCurrency() == currency)
                .filter(a -> network == null || a.getNetwork() == network)
                .toList();
        if (matches.isEmpty()) {
            throw new WalletException(MessageKeys.DEPOSIT_ADDRESS_SELECTION_INVALID, HttpStatus.BAD_REQUEST);
        }
        if (matches.size() > 1) {
            throw new WalletException(MessageKeys.DEPOSIT_ADDRESS_SELECTION_REQUIRED, HttpStatus.BAD_REQUEST);
        }
        return matches.get(0);
    }

    private String generateOrderNo() {
        return "DP"
                + System.currentTimeMillis()
                + ThreadLocalRandom.current().nextInt(1000, 9999);
    }

    private void checkDepositLimit(Long userId) {
        String key = RedisKeys.depositOrderLimit(userId);

        Long newCount = stringRedisTemplate.opsForValue().increment(key);

        if (newCount != null && newCount == 1) {
            stringRedisTemplate.expire(key, 1, TimeUnit.HOURS);
        }

        if (newCount != null && newCount > MAX_DEPOSIT_PER_HOUR) {
            long remain = stringRedisTemplate.getExpire(key, TimeUnit.SECONDS);

            throw new OtpException(
                    MessageKeys.DEPOSIT_ORDER_RATE_LIMIT,
                    remain > 0 ? (int) remain : null
            );
        }
    }

    /**
     * The files are checked and uploaded to R2 before the order is locked, so the order row is
     * never locked while waiting for the network. The order is then locked briefly, checked
     * again and the images saved. If that fails, the uploaded files are deleted.
     */
    @Override
    public void uploadDepositImages(
            String orderNo,
            List<MultipartFile> images,
            Long userId
    ) {

        validateImagesRequest(images);
        for (MultipartFile file : images) {
            validateImage(file);
        }

        TransactionTemplate tx = new TransactionTemplate(transactionManager);

        // Fail fast before uploading anything.
        tx.executeWithoutResult(status -> validateOrderForUpload(lockedOrder(orderNo, userId)));

        List<String> urls = new ArrayList<>();
        try {
            for (MultipartFile file : images) {
                urls.add(r2Service.upload(file, orderNo));
            }

            tx.executeWithoutResult(status -> {
                DepositOrder order = lockedOrder(orderNo, userId);
                // Checked again: the order may have been approved or given images meanwhile.
                validateOrderForUpload(order);

                List<DepositOrderImage> entities = new ArrayList<>();
                int displayOrder = 1;
                for (String url : urls) {
                    DepositOrderImage image = new DepositOrderImage();
                    image.setDepositOrderId(order.getId());
                    image.setImageUrl(url);
                    image.setDisplayOrder(displayOrder++);
                    entities.add(image);
                }
                depositOrderImageRepository.saveAll(entities);
            });
        } catch (RuntimeException e) {
            urls.forEach(r2Service::deleteQuietly);
            throw e;
        }
    }

    private DepositOrder lockedOrder(String orderNo, Long userId) {
        return depositOrderRepository
                .findByOrderNoAndUserId(orderNo, userId)
                .orElseThrow(() ->
                        new WalletException(
                                MessageKeys.DEPOSIT_ORDER_NOT_FOUND,
                                HttpStatus.NOT_FOUND
                        )
                );
    }

    private void validateImagesRequest(List<MultipartFile> images) {

        if (images == null || images.isEmpty()) {
            throw new WalletException(
                    MessageKeys.DEPOSIT_PROOF_REQUIRED,
                    HttpStatus.BAD_REQUEST
            );
        }

        if (images.size() > MAX_IMAGES) {
            throw new WalletException(
                    MessageKeys.DEPOSIT_PROOF_MAX_IMAGES,
                    HttpStatus.BAD_REQUEST
            );
        }
    }

    private void validateOrderForUpload(DepositOrder order) {

        if (order.getStatus() != DepositOrderStatus.PENDING) {
            throw new WalletException(
                    MessageKeys.DEPOSIT_ORDER_INVALID_STATUS,
                    HttpStatus.CONFLICT
            );
        }
        boolean exists = depositOrderImageRepository
                .existsByDepositOrderId(order.getId());
        if (exists) {
            throw new WalletException(
                    MessageKeys.DEPOSIT_PROOF_ALREADY_UPLOADED,
                    HttpStatus.CONFLICT
            );
        }
    }

    private void validateImage(MultipartFile file) {

        if (file == null || file.isEmpty()) {
            throw new WalletException(
                    MessageKeys.FILE_EMPTY,
                    HttpStatus.BAD_REQUEST
            );
        }

        if (file.getSize() > MAX_FILE_SIZE) {
            throw new WalletException(
                    MessageKeys.FILE_TOO_LARGE,
                    HttpStatus.PAYLOAD_TOO_LARGE
            );
        }

        String contentType = file.getContentType();
        if (contentType == null || !ALLOWED_TYPES.contains(contentType)) {
            throw new WalletException(
                    MessageKeys.FILE_INVALID_TYPE,
                    HttpStatus.UNSUPPORTED_MEDIA_TYPE
            );
        }

        // kiểm tra file có thực sự là ảnh
        try (InputStream is = file.getInputStream()) {
            BufferedImage image = ImageIO.read(is);
            if (image == null) {
                throw new WalletException(
                        MessageKeys.FILE_INVALID_IMAGE,
                        HttpStatus.BAD_REQUEST
                );
            }

        } catch (IOException e) {
            throw new WalletException(
                    MessageKeys.FILE_READ_ERROR,
                    HttpStatus.BAD_REQUEST
            );
        }
    }

    @Override
    public DepositOrderPageResponse getUserDepositOrders(
            Long userId,
            int page
    ) {

        Pageable pageable = PageRequest.of(
                page,
                DEFAULT_PAGE_SIZE,
                Sort.by(Sort.Direction.DESC, "id")
        );

        Page<DepositOrder> orders =
                depositOrderRepository.findByUserId(userId, pageable);

        List<DepositOrderListResponse> items = toItems(orders.getContent());

        return DepositOrderPageResponse.builder()
                .items(items)
                .page(page)
                .size(DEFAULT_PAGE_SIZE)
                .totalSize(orders.getTotalElements())
                .hasNext(orders.hasNext())
                .build();
    }

    public DepositOrderPageResponse getDepositOrders(
            Long userId,
            String orderNo,
            String address,
            DepositOrderStatus status,
            Instant fromTime,
            Instant toTime,
            int page
    ) {
        //normalize
        orderNo = normalize(orderNo);
        address = normalize(address);
        //validate time
        if (fromTime != null && toTime != null && fromTime.isAfter(toTime)) {
            throw new WalletException(
                    MessageKeys.INVALID_TIME_RANGE,
                    HttpStatus.BAD_REQUEST
            );
        }
        page = Math.max(page, 0);
        Pageable pageable = PageRequest.of(
                page,
                DEFAULT_PAGE_SIZE,
                Sort.by(Sort.Direction.DESC, "createdAt")
        );

        Page<DepositOrder> result = depositOrderRepository.search(
                userId,
                orderNo,
                address,
                status,
                fromTime,
                toTime,
                pageable
        );

        List<DepositOrderListResponse> items = toItems(result.getContent());

        return DepositOrderPageResponse.builder()
                .items(items)
                .page(page)
                .size(DEFAULT_PAGE_SIZE)
                .totalSize(result.getTotalElements())
                .hasNext(result.hasNext())
                .build();
    }

    // Tells the client which orders still have no payment proof.
    private List<DepositOrderListResponse> toItems(List<DepositOrder> orders) {
        List<Long> ids = orders.stream().map(DepositOrder::getId).toList();
        java.util.Set<Long> withProof = ids.isEmpty() ? java.util.Set.of() : depositOrderImageRepository
                .findByDepositOrderIds(ids).stream()
                .map(DepositOrderImage::getDepositOrderId)
                .collect(java.util.stream.Collectors.toSet());
        return orders.stream()
                .map(order -> DepositOrderListResponse.from(order, withProof.contains(order.getId())))
                .toList();
    }

    private String normalize(String val) {
        return (val == null || val.isBlank()) ? null : val.trim();
    }

    @Override
    public DepositDashboardResponse getDepositDashboard(Long userId) {
        DepositDashboardProjection p = depositOrderRepository.getDashboard(userId);
        return DepositDashboardResponse.builder()
                .totalAmount(
                        p != null && p.getTotalAmount() != null
                                ? p.getTotalAmount().stripTrailingZeros()
                                : BigDecimal.ZERO
                )
                .pendingCount(
                        p != null && p.getPendingCount() != null
                                ? p.getPendingCount()
                                : 0L
                )
                .successCount(
                        p != null && p.getSuccessCount() != null
                                ? p.getSuccessCount()
                                : 0L
                )
                .failedCount(
                        p != null && p.getFailedCount() != null
                                ? p.getFailedCount()
                                : 0L
                )
                .build();
    }

}
