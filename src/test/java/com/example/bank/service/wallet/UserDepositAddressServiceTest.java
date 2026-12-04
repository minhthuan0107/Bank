package com.example.bank.service.wallet;

import com.example.bank.common.constants.MessageKeys;
import com.example.bank.common.exception.user.UserException;
import com.example.bank.common.exception.wallet.WalletException;
import com.example.bank.dto.request.wallet.admin.SaveUserDepositAddressRequest;
import com.example.bank.entity.user.Role;
import com.example.bank.entity.user.User;
import com.example.bank.entity.wallet.UserDepositAddress;
import com.example.bank.enums.wallet.CryptoNetwork;
import com.example.bank.enums.wallet.Stablecoin;
import com.example.bank.repository.user.UserRepository;
import com.example.bank.repository.wallet.UserDepositAddressRepository;
import com.example.bank.service.wallet.admin.impl.UserDepositAddressServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserDepositAddressServiceTest {
    @Mock UserRepository users;
    @Mock UserDepositAddressRepository addresses;
    @InjectMocks UserDepositAddressServiceImpl service;

    private User user(long id, String role) {
        User user = mock(User.class);
        Role r = mock(Role.class);
        lenient().when(r.getName()).thenReturn(role);
        lenient().when(user.getRole()).thenReturn(r);
        lenient().when(user.getId()).thenReturn(id);
        lenient().when(user.getUsername()).thenReturn("user" + id);
        return user;
    }

    private SaveUserDepositAddressRequest request(Stablecoin currency, CryptoNetwork network, String address) {
        SaveUserDepositAddressRequest request = new SaveUserDepositAddressRequest();
        request.setCurrency(currency);
        request.setNetwork(network);
        request.setAddress(address);
        return request;
    }

    @Test void firstSaveCreatesTheAddress() {
        User user = user(7, "USER");
        when(users.findByIdWithRole(7L)).thenReturn(Optional.of(user));
        when(addresses.findByUserId(7L)).thenReturn(Optional.empty());
        when(addresses.saveAndFlush(any())).thenAnswer(call -> call.getArgument(0));

        var response = service.saveAddress(7L, request(Stablecoin.USDT, CryptoNetwork.TRC20, "  T-address  "));

        assertEquals(7L, response.getUserId());
        assertEquals("T-address", response.getDepositAddress().getAddress());
        assertEquals(CryptoNetwork.TRC20, response.getDepositAddress().getNetwork());
    }

    @Test void laterSaveReplacesTheSameRow() {
        User user = user(7, "USER");
        UserDepositAddress existing = new UserDepositAddress();
        existing.setUserId(7L);
        existing.setCurrency(Stablecoin.USDT);
        existing.setNetwork(CryptoNetwork.TRC20);
        existing.setAddress("old");
        when(users.findByIdWithRole(7L)).thenReturn(Optional.of(user));
        when(addresses.findByUserId(7L)).thenReturn(Optional.of(existing));
        when(addresses.saveAndFlush(existing)).thenReturn(existing);

        service.saveAddress(7L, request(Stablecoin.USDC, CryptoNetwork.BASE, "new"));

        assertEquals("new", existing.getAddress());
        assertEquals(Stablecoin.USDC, existing.getCurrency());
        assertEquals(CryptoNetwork.BASE, existing.getNetwork());
    }

    @Test void unsupportedPairIsRejected() {
        User user = user(7, "USER");
        when(users.findByIdWithRole(7L)).thenReturn(Optional.of(user));

        WalletException error = assertThrows(WalletException.class,
                () -> service.saveAddress(7L, request(Stablecoin.USDT, CryptoNetwork.BASE, "x")));

        assertEquals(MessageKeys.DEPOSIT_ADDRESS_INVALID_NETWORK, error.getMessage());
        verify(addresses, never()).saveAndFlush(any());
    }

    @Test void adminsCannotGetAnAddress() {
        User admin = user(1, "ADMIN");
        when(users.findByIdWithRole(1L)).thenReturn(Optional.of(admin));

        assertThrows(UserException.class,
                () -> service.saveAddress(1L, request(Stablecoin.USDT, CryptoNetwork.TRC20, "x")));
    }

    @Test void listShowsTheAddressOrNull() {
        User withAddress = user(2, "USER");
        User without = user(3, "USER");
        UserDepositAddress address = new UserDepositAddress();
        address.setUserId(2L);
        address.setCurrency(Stablecoin.USDT);
        address.setNetwork(CryptoNetwork.BEP20);
        address.setAddress("0xabc");
        when(users.searchUsersForDepositAddress(eq("user"), eq(null), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(withAddress, without)));
        when(addresses.findAllByUserIdIn(List.of(2L, 3L))).thenReturn(List.of(address));

        var page = service.getUsers(" user ", null, 0, 500);

        assertEquals(100, page.getSize());
        assertEquals("0xabc", page.getItems().get(0).getDepositAddress().getAddress());
        assertNull(page.getItems().get(1).getDepositAddress());
    }
}
