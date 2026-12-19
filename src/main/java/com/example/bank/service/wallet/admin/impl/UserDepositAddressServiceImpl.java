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

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class UserDepositAddressServiceImpl implements UserDepositAddressService {

    private static final int MAX_PAGE_SIZE = 100;
    private static final int MAX_ADDRESSES_PER_USER = 2;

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
        Map<Long, List<UserDepositAddress>> addresses = ids.isEmpty()
                ? Map.of()
                : addressRepository.findAllByUserIdIn(ids).stream()
                        .collect(Collectors.groupingBy(UserDepositAddress::getUserId));

        return UserDepositAddressPageResponse.builder()
                .items(users.getContent().stream()
                        .map(user -> toResponse(user, addresses.getOrDefault(user.getId(), List.of())))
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

        List<SaveUserDepositAddressRequest.Item> items = request.getAddresses();
        if (items == null || items.isEmpty() || items.size() > MAX_ADDRESSES_PER_USER) {
            throw new WalletException(MessageKeys.VALIDATION_DEPOSIT_ADDRESS_COUNT, HttpStatus.BAD_REQUEST);
        }

        // Check everything before touching the database.
        Set<String> seen = new HashSet<>();
        for (SaveUserDepositAddressRequest.Item item : items) {
            if (item.getCurrency() == null || item.getNetwork() == null
                    || !isSupported(item.getCurrency(), item.getNetwork())) {
                throw new WalletException(MessageKeys.DEPOSIT_ADDRESS_INVALID_NETWORK, HttpStatus.BAD_REQUEST);
            }
            if (item.getAddress() == null || item.getAddress().trim().isEmpty()) {
                throw new WalletException(MessageKeys.VALIDATION_DEPOSIT_ADDRESS_NOT_BLANK, HttpStatus.BAD_REQUEST);
            }
            if (!seen.add(key(item.getCurrency(), item.getNetwork()))) {
                throw new WalletException(MessageKeys.DEPOSIT_ADDRESS_DUPLICATE, HttpStatus.BAD_REQUEST);
            }
        }

        // Serialises concurrent saves for this user so the limit of two always holds.
        userRepository.findByIdForUpdate(userId);

        // The request is the user's full set: rows it names are updated or created,
        // the others are removed. Deposit orders keep the address they were created with.
        Map<String, UserDepositAddress> existing = addressRepository.findAllByUserId(userId).stream()
                .collect(Collectors.toMap(a -> key(a.getCurrency(), a.getNetwork()), Function.identity()));

        List<UserDepositAddress> kept = new ArrayList<>();
        for (SaveUserDepositAddressRequest.Item item : items) {
            UserDepositAddress entity = existing.remove(key(item.getCurrency(), item.getNetwork()));
            if (entity == null) {
                entity = new UserDepositAddress();
                entity.setUserId(userId);
                entity.setCurrency(item.getCurrency());
                entity.setNetwork(item.getNetwork());
            }
            entity.setAddress(item.getAddress().trim());
            kept.add(entity);
        }

        addressRepository.deleteAll(existing.values());
        addressRepository.flush();
        List<UserDepositAddress> saved = addressRepository.saveAllAndFlush(kept);

        return toResponse(user, saved);
    }

    private static String key(Stablecoin currency, CryptoNetwork network) {
        return currency.name() + ":" + network.name();
    }

    static boolean isSupported(Stablecoin currency, CryptoNetwork network) {
        return (currency == Stablecoin.USDT && (network == CryptoNetwork.TRC20 || network == CryptoNetwork.BEP20))
                || (currency == Stablecoin.USDC && (network == CryptoNetwork.BASE || network == CryptoNetwork.BEP20));
    }

    private UserDepositAddressResponse toResponse(User user, List<UserDepositAddress> addresses) {
        return UserDepositAddressResponse.builder()
                .userId(user.getId())
                .username(user.getUsername())
                .email(user.getEmail())
                .status(user.getStatus() == null ? null : user.getStatus().name())
                .depositAddresses(addresses.stream()
                        .sorted(UserDepositAddress.DISPLAY_ORDER)
                        .map(AssignedDepositAddressResponse::from)
                        .toList())
                .build();
    }
}
