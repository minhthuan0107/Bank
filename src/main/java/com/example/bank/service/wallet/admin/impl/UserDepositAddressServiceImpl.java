package com.example.bank.service.wallet.admin.impl;

import com.example.bank.common.constants.MessageKeys;
import com.example.bank.common.exception.user.UserException;
import com.example.bank.common.exception.wallet.WalletException;
import com.example.bank.dto.request.wallet.admin.SaveUserDepositAddressRequest;
import com.example.bank.dto.response.wallet.admin.UserDepositAddressPageResponse;
import com.example.bank.dto.response.wallet.admin.UserDepositAddressResponse;
import com.example.bank.dto.response.wallet.user.AssignedDepositAddressResponse;
import com.example.bank.entity.user.User;
import com.example.bank.entity.wallet.UserDepositAddress;
import com.example.bank.enums.wallet.CryptoNetwork;
import com.example.bank.enums.wallet.Stablecoin;
import com.example.bank.repository.user.UserRepository;
import com.example.bank.repository.wallet.UserDepositAddressRepository;
import com.example.bank.service.wallet.admin.UserDepositAddressService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class UserDepositAddressServiceImpl implements UserDepositAddressService {

    private static final int MAX_PAGE_SIZE = 100;

    private final UserRepository userRepository;
    private final UserDepositAddressRepository addressRepository;

    @Override
    @Transactional(readOnly = true)
    public UserDepositAddressPageResponse getUsers(String keyword, Boolean assigned, int page, int size) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        String search = keyword == null || keyword.isBlank() ? null : keyword.trim();

        Page<User> users = userRepository.searchUsersForDepositAddress(
                search,
                assigned,
                PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.DESC, "id"))
        );

        List<Long> ids = users.getContent().stream().map(User::getId).toList();
        Map<Long, UserDepositAddress> addresses = ids.isEmpty()
                ? Map.of()
                : addressRepository.findAllByUserIdIn(ids).stream()
                        .collect(Collectors.toMap(UserDepositAddress::getUserId, Function.identity()));

        return UserDepositAddressPageResponse.builder()
                .items(users.getContent().stream()
                        .map(user -> toResponse(user, addresses.get(user.getId())))
                        .toList())
                .page(safePage)
                .size(safeSize)
                .totalSize(users.getTotalElements())
                .hasNext(users.hasNext())
                .build();
    }

    @Override
    @Transactional
    public UserDepositAddressResponse saveAddress(Long userId, SaveUserDepositAddressRequest request) {
        User user = userRepository.findByIdWithRole(userId)
                .filter(found -> "USER".equals(found.getRole().getName()))
                .orElseThrow(() -> new UserException(MessageKeys.USER_NOT_FOUND, HttpStatus.NOT_FOUND));

        if (!isSupported(request.getCurrency(), request.getNetwork())) {
            throw new WalletException(MessageKeys.DEPOSIT_ADDRESS_INVALID_NETWORK, HttpStatus.BAD_REQUEST);
        }

        String address = request.getAddress().trim();
        if (address.isEmpty()) {
            throw new WalletException(MessageKeys.VALIDATION_DEPOSIT_ADDRESS_NOT_BLANK, HttpStatus.BAD_REQUEST);
        }

        // One address per user: the first save creates it, later saves replace it.
        // Deposit orders keep the address they were created with.
        UserDepositAddress entity = addressRepository.findByUserId(userId).orElseGet(() -> {
            UserDepositAddress created = new UserDepositAddress();
            created.setUserId(userId);
            return created;
        });
        entity.setCurrency(request.getCurrency());
        entity.setNetwork(request.getNetwork());
        entity.setAddress(address);

        return toResponse(user, addressRepository.saveAndFlush(entity));
    }

    static boolean isSupported(Stablecoin currency, CryptoNetwork network) {
        return (currency == Stablecoin.USDT && (network == CryptoNetwork.TRC20 || network == CryptoNetwork.BEP20))
                || (currency == Stablecoin.USDC && (network == CryptoNetwork.BASE || network == CryptoNetwork.BEP20));
    }

    private UserDepositAddressResponse toResponse(User user, UserDepositAddress address) {
        return UserDepositAddressResponse.builder()
                .userId(user.getId())
                .username(user.getUsername())
                .email(user.getEmail())
                .status(user.getStatus() == null ? null : user.getStatus().name())
                .depositAddress(AssignedDepositAddressResponse.from(address))
                .build();
    }
}
