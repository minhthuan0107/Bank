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
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.util.ArrayList;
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

    private SaveUserDepositAddressRequest.Item item(Stablecoin currency, CryptoNetwork network, String address) {
        SaveUserDepositAddressRequest.Item item = new SaveUserDepositAddressRequest.Item();
        item.setCurrency(currency);
        item.setNetwork(network);
        item.setAddress(address);
        return item;
    }

    private SaveUserDepositAddressRequest request(SaveUserDepositAddressRequest.Item... items) {
        SaveUserDepositAddressRequest request = new SaveUserDepositAddressRequest();
        request.setAddresses(List.of(items));
        return request;
    }

    private UserDepositAddress stored(long userId, Stablecoin currency, CryptoNetwork network, String address) {
        UserDepositAddress row = new UserDepositAddress();
        row.setUserId(userId);
        row.setCurrency(currency);
        row.setNetwork(network);
        row.setAddress(address);
        return row;
    }

    @Test void firstSaveCreatesASingleAddress() {
        User user = user(7, "USER");
        when(users.findByIdWithRole(7L)).thenReturn(Optional.of(user));
        when(addresses.findAllByUserId(7L)).thenReturn(List.of());
        when(addresses.saveAllAndFlush(any())).thenAnswer(call -> call.getArgument(0));

        var response = service.saveAddress(7L, request(item(Stablecoin.USDT, CryptoNetwork.TRC20, "  T-address  ")));

        assertEquals(7L, response.getUserId());
        assertEquals(1, response.getDepositAddresses().size());
        assertEquals("T-address", response.getDepositAddresses().get(0).getAddress());
        assertEquals(CryptoNetwork.TRC20, response.getDepositAddresses().get(0).getNetwork());
    }

    @Test void twoAddressesCanBeSavedAtOnce() {
        User user = user(7, "USER");
        when(users.findByIdWithRole(7L)).thenReturn(Optional.of(user));
        when(addresses.findAllByUserId(7L)).thenReturn(List.of());
        when(addresses.saveAllAndFlush(any())).thenAnswer(call -> call.getArgument(0));

        var response = service.saveAddress(7L, request(
                item(Stablecoin.USDC, CryptoNetwork.BASE, "base-address"),
                item(Stablecoin.USDT, CryptoNetwork.TRC20, "tron-address")));

        assertEquals(2, response.getDepositAddresses().size());
        // Shown in a stable order, whatever order the admin typed them in.
        assertEquals("tron-address", response.getDepositAddresses().get(0).getAddress());
        assertEquals("base-address", response.getDepositAddresses().get(1).getAddress());
    }

    @Test void saveReplacesTheSetKeepingMatchingRowsAndDroppingTheOthers() {
        User user = user(7, "USER");
        UserDepositAddress keep = stored(7L, Stablecoin.USDT, CryptoNetwork.TRC20, "old");
        UserDepositAddress drop = stored(7L, Stablecoin.USDC, CryptoNetwork.BEP20, "gone");
        when(users.findByIdWithRole(7L)).thenReturn(Optional.of(user));
        when(addresses.findAllByUserId(7L)).thenReturn(List.of(keep, drop));
        when(addresses.saveAllAndFlush(any())).thenAnswer(call -> call.getArgument(0));

        service.saveAddress(7L, request(
                item(Stablecoin.USDT, CryptoNetwork.TRC20, "new"),
                item(Stablecoin.USDT, CryptoNetwork.BEP20, "second")));

        assertEquals("new", keep.getAddress());
        ArgumentCaptor<Iterable<UserDepositAddress>> removed = ArgumentCaptor.forClass(Iterable.class);
        verify(addresses).deleteAll(removed.capture());
        assertEquals(List.of(drop), new ArrayList<>((java.util.Collection<UserDepositAddress>) removed.getValue()));
        ArgumentCaptor<List<UserDepositAddress>> saved = ArgumentCaptor.forClass(List.class);
        verify(addresses).saveAllAndFlush(saved.capture());
        assertEquals(2, saved.getValue().size());
        assertSame(keep, saved.getValue().get(0));
    }

    @Test void moreThanTwoAddressesAreRejected() {
        User user = user(7, "USER");
        when(users.findByIdWithRole(7L)).thenReturn(Optional.of(user));

        WalletException error = assertThrows(WalletException.class, () -> service.saveAddress(7L, request(
                item(Stablecoin.USDT, CryptoNetwork.TRC20, "a"),
                item(Stablecoin.USDT, CryptoNetwork.BEP20, "b"),
                item(Stablecoin.USDC, CryptoNetwork.BASE, "c"))));

        assertEquals(MessageKeys.VALIDATION_DEPOSIT_ADDRESS_COUNT, error.getMessage());
        verify(addresses, never()).saveAllAndFlush(any());
    }

    @Test void noAddressesAreRejected() {
        User user = user(7, "USER");
        when(users.findByIdWithRole(7L)).thenReturn(Optional.of(user));

        WalletException error = assertThrows(WalletException.class, () -> service.saveAddress(7L, request()));

        assertEquals(MessageKeys.VALIDATION_DEPOSIT_ADDRESS_COUNT, error.getMessage());
    }

    @Test void theSameCurrencyAndNetworkTwiceIsRejected() {
        User user = user(7, "USER");
        when(users.findByIdWithRole(7L)).thenReturn(Optional.of(user));

        WalletException error = assertThrows(WalletException.class, () -> service.saveAddress(7L, request(
                item(Stablecoin.USDT, CryptoNetwork.TRC20, "a"),
                item(Stablecoin.USDT, CryptoNetwork.TRC20, "b"))));

        assertEquals(MessageKeys.DEPOSIT_ADDRESS_DUPLICATE, error.getMessage());
        verify(addresses, never()).saveAllAndFlush(any());
    }

    @Test void unsupportedPairIsRejectedAndNothingIsChanged() {
        User user = user(7, "USER");
        when(users.findByIdWithRole(7L)).thenReturn(Optional.of(user));

        WalletException error = assertThrows(WalletException.class, () -> service.saveAddress(7L, request(
                item(Stablecoin.USDT, CryptoNetwork.TRC20, "fine"),
                item(Stablecoin.USDT, CryptoNetwork.BASE, "x"))));

        assertEquals(MessageKeys.DEPOSIT_ADDRESS_INVALID_NETWORK, error.getMessage());
        verify(addresses, never()).deleteAll(any());
        verify(addresses, never()).saveAllAndFlush(any());
    }

    @Test void adminsCannotGetAnAddress() {
        User admin = user(1, "ADMIN");
        when(users.findByIdWithRole(1L)).thenReturn(Optional.of(admin));

        assertThrows(UserException.class,
                () -> service.saveAddress(1L, request(item(Stablecoin.USDT, CryptoNetwork.TRC20, "x"))));
    }

    @Test void listShowsEachUsersAddressesOrAnEmptyList() {
        User withAddresses = user(2, "USER");
        User without = user(3, "USER");
        when(users.searchUsersForDepositAddress(eq("user"), eq(null), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(withAddresses, without)));
        when(addresses.findAllByUserIdIn(List.of(2L, 3L))).thenReturn(List.of(
                stored(2L, Stablecoin.USDC, CryptoNetwork.BEP20, "0xusdc"),
                stored(2L, Stablecoin.USDT, CryptoNetwork.BEP20, "0xusdt")));

        var page = service.getUsers(" user ", null, 0, 500);

        assertEquals(100, page.getSize());
        assertEquals(2, page.getItems().get(0).getDepositAddresses().size());
        assertEquals("0xusdt", page.getItems().get(0).getDepositAddresses().get(0).getAddress());
        assertTrue(page.getItems().get(1).getDepositAddresses().isEmpty());
    }
}
